package app.subboost.tv.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap

/**
 * Discovers background audio playback across apps on Android TV / Google TV using:
 * 1) AudioEffect control session broadcasts (handled by SubwooferService + AudioSessionReceiver)
 * 2) AudioManager.AudioPlaybackCallback (live background stream monitoring)
 * 3) Optional DUMP permission hook (ADB-granted) for attaching directly to private player sessions
 */
class AudioSessionTracker(
    private val context: Context,
    private val dspEngine: SubwooferDspEngine,
    private val scope: CoroutineScope
) {

    data class ActiveStreamInfo(
        val clientUid: Int,
        val packageName: String,
        val usageLabel: String,
        val isPlaying: Boolean
    )

    data class DiagnosticsSnapshot(
        val dumpPermissionGranted: Boolean = false,
        val attachStates: List<SubwooferDspEngine.SessionAttachState> = emptyList(),
        val activeStreams: List<ActiveStreamInfo> = emptyList(),
        val audioPathReport: AudioOutputInspector.AudioPathReport = AudioOutputInspector.AudioPathReport(
            outputs = emptyList(),
            hasExternalDigitalArcOrOptical = false,
            hardwareSampleRateHz = null
        )
    )

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val packageManager = context.packageManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val trackedBroadcastSessions = ConcurrentHashMap<Int, String?>()

    private val _diagnostics = MutableStateFlow(DiagnosticsSnapshot())
    val diagnostics: StateFlow<DiagnosticsSnapshot> = _diagnostics.asStateFlow()

    private var started = false
    private var dumpJob: Job? = null

    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            handlePlaybackConfigs(configs.orEmpty())
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshDiagnostics()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshDiagnostics()
        }
    }

    fun start() {
        if (started) return
        started = true

        audioManager?.let { am ->
            runCatching { am.registerAudioPlaybackCallback(playbackCallback, mainHandler) }
            runCatching { am.registerAudioDeviceCallback(deviceCallback, mainHandler) }
            runCatching { handlePlaybackConfigs(am.activePlaybackConfigurations) }
        }
        refreshDiagnostics()
    }

    fun stop() {
        if (!started) return
        started = false
        dumpJob?.cancel()
        audioManager?.let { am ->
            runCatching { am.unregisterAudioPlaybackCallback(playbackCallback) }
            runCatching { am.unregisterAudioDeviceCallback(deviceCallback) }
        }
    }

    fun onBroadcastSessionOpened(sessionId: Int, packageName: String?) {
        if (sessionId <= 0) return
        trackedBroadcastSessions[sessionId] = packageName
        dspEngine.attachSession(sessionId, packageName)
        refreshDiagnostics()
    }

    fun onBroadcastSessionClosed(sessionId: Int) {
        if (sessionId <= 0) return
        trackedBroadcastSessions.remove(sessionId)
        dspEngine.detachSession(sessionId)
        refreshDiagnostics()
    }

    fun refreshNow() {
        dspEngine.reattachAll()
        audioManager?.let { am ->
            runCatching { handlePlaybackConfigs(am.activePlaybackConfigurations) }
        }
        if (hasDumpPermission()) {
            triggerDumpSessionScan()
        }
        refreshDiagnostics()
    }

    fun hasDumpPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.DUMP) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun handlePlaybackConfigs(configs: List<AudioPlaybackConfiguration>) {
        val relevantStreams = mutableListOf<ActiveStreamInfo>()

        for (config in configs) {
            val attrs = config.audioAttributes
            if (!isSubwooferRelevantUsage(attrs.usage)) continue

            val uid = resolveClientUid(config)
            val pkg = resolvePackageForUid(uid)
            val state = resolvePlayerState(config)
            val isPlaying = state == PLAYER_STATE_STARTED

            relevantStreams += ActiveStreamInfo(
                clientUid = uid,
                packageName = pkg,
                usageLabel = usageLabel(attrs.usage),
                isPlaying = isPlaying
            )

            // If reflection/hidden API exposes session ID directly on this OS build, attach immediately
            val directSessionId = tryReadSessionIdReflective(config)
            if (directSessionId != null && directSessionId > 0 && isPlaying) {
                dspEngine.attachSession(directSessionId, pkg)
            }
        }

        if (relevantStreams.any { it.isPlaying } && hasDumpPermission()) {
            triggerDumpSessionScan()
        }

        refreshDiagnostics(overrideStreams = relevantStreams)
    }

    private fun triggerDumpSessionScan() {
        dumpJob?.cancel()
        dumpJob = scope.launch(Dispatchers.IO) {
            // Brief settle window so newly opened AudioTracks appear in dumpsys audio
            delay(180)
            val discovered = readActiveAudioSessionsFromAudioServiceDump()
            for ((sessionId, pkg) in discovered) {
                dspEngine.attachSession(sessionId, pkg)
            }
            refreshDiagnostics()
        }
    }

    @SuppressLint("PrivateApi")
    private fun readActiveAudioSessionsFromAudioServiceDump(): Map<Int, String?> {
        val discovered = linkedMapOf<Int, String?>()
        if (!hasDumpPermission()) return discovered

        runCatching {
            val smClass = Class.forName("android.os.ServiceManager")
            val getService = smClass.getMethod("getService", String::class.java)
            val binder = getService.invoke(null, Context.AUDIO_SERVICE) as? IBinder ?: return@runCatching

            val pipe = ParcelFileDescriptor.createPipe()
            val readFd = pipe[0]
            val writeFd = pipe[1]

            // Dump asynchronously on writer fd while reading from reader fd to prevent pipe buffer deadlock
            val writerThread = Thread {
                runCatching {
                    binder.dump(writeFd.fileDescriptor, emptyArray())
                }
                runCatching { writeFd.close() }
            }
            writerThread.start()

            BufferedReader(InputStreamReader(ParcelFileDescriptor.AutoCloseInputStream(readFd))).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val text = line ?: continue
                    if (!text.contains("sessionId:", ignoreCase = true) &&
                        !text.contains("session:", ignoreCase = true)
                    ) {
                        continue
                    }
                    // Parse active started playback entries from AudioService dump
                    if (text.contains("state:idle", ignoreCase = true) ||
                        text.contains("state:released", ignoreCase = true)
                    ) {
                        continue
                    }
                    val match = SESSION_ID_REGEX.find(text) ?: continue
                    val sessionId = match.groupValues[1].toIntOrNull() ?: continue
                    if (sessionId <= 0) continue

                    val pkgMatch = PACKAGE_REGEX.find(text)
                    val pkg = pkgMatch?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                    discovered[sessionId] = pkg
                }
            }
            writerThread.join(1000)
        }.onFailure {
            Log.d(TAG, "AudioService binder dump skipped: ${it.message}")
        }

        return discovered
    }

    private fun tryReadSessionIdReflective(config: AudioPlaybackConfiguration): Int? {
        return runCatching {
            val method = AudioPlaybackConfiguration::class.java.getMethod("getSessionId")
            (method.invoke(config) as? Int)?.takeIf { it > 0 }
        }.getOrNull()
    }

    private fun resolveClientUid(config: AudioPlaybackConfiguration): Int {
        return runCatching {
            val method = AudioPlaybackConfiguration::class.java.getMethod("getClientUid")
            method.invoke(config) as? Int ?: -1
        }.getOrDefault(-1)
    }

    private fun resolvePlayerState(config: AudioPlaybackConfiguration): Int {
        return runCatching {
            val method = AudioPlaybackConfiguration::class.java.getMethod("getPlayerState")
            method.invoke(config) as? Int ?: -1
        }.getOrDefault(-1)
    }

    private fun resolvePackageForUid(uid: Int): String {
        if (uid <= 0) return "Background Media"
        return runCatching {
            packageManager.getNameForUid(uid) ?: "UID $uid"
        }.getOrDefault("UID $uid")
    }

    private fun refreshDiagnostics(overrideStreams: List<ActiveStreamInfo>? = null) {
        val current = _diagnostics.value
        val streams = overrideStreams ?: audioManager?.let { am ->
            runCatching {
                am.activePlaybackConfigurations.mapNotNull { config ->
                    val usage = config.audioAttributes.usage
                    if (!isSubwooferRelevantUsage(usage)) return@mapNotNull null
                    val uid = resolveClientUid(config)
                    val state = resolvePlayerState(config)
                    ActiveStreamInfo(
                        clientUid = uid,
                        packageName = resolvePackageForUid(uid),
                        usageLabel = usageLabel(usage),
                        isPlaying = state == PLAYER_STATE_STARTED
                    )
                }
            }.getOrNull()
        } ?: current.activeStreams

        _diagnostics.value = DiagnosticsSnapshot(
            dumpPermissionGranted = hasDumpPermission(),
            attachStates = dspEngine.snapshotStates(),
            activeStreams = streams.distinctBy { "${it.clientUid}:${it.usageLabel}" },
            audioPathReport = AudioOutputInspector.inspect(context)
        )
    }

    private fun isSubwooferRelevantUsage(usage: Int): Boolean {
        return when (usage) {
            AudioAttributes.USAGE_MEDIA,
            AudioAttributes.USAGE_GAME,
            AudioAttributes.USAGE_UNKNOWN,
            AudioAttributes.USAGE_ASSISTANT -> true
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                usage == AudioAttributes.USAGE_MEDIA
            } else {
                false
            }
        }
    }

    private fun usageLabel(usage: Int): String = when (usage) {
        AudioAttributes.USAGE_MEDIA -> "Media / Video"
        AudioAttributes.USAGE_GAME -> "Game"
        AudioAttributes.USAGE_ASSISTANT -> "Assistant"
        else -> "Audio"
    }

    companion object {
        private const val TAG = "AudioSessionTracker"
        private const val PLAYER_STATE_STARTED = 2
        private val SESSION_ID_REGEX = Regex("""(?:sessionId|session)\s*[:=]\s*(\d+)""", RegexOption.IGNORE_CASE)
        private val PACKAGE_REGEX = Regex("""(?:pkg|package)\s*[:=]\s*([a-zA-Z0-9_.]+)""", RegexOption.IGNORE_CASE)
    }
}
