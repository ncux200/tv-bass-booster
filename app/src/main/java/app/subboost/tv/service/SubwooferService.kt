package app.subboost.tv.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.subboost.tv.R
import app.subboost.tv.SubBoostApp
import app.subboost.tv.audio.SubwooferSettings
import app.subboost.tv.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Persistent foreground service keeping the subwoofer DSP engine active across all background TV apps.
 */
class SubwooferService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val sessionBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val app = application as SubBoostApp
            val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
            val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME)
            when (intent.action) {
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                    app.sessionTracker.onBroadcastSessionOpened(sessionId, pkg)
                }
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                    app.sessionTracker.onBroadcastSessionClosed(sessionId)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        val initialSettings = (application as SubBoostApp).currentSettings.value
        promoteToForeground(initialSettings)

        val filter = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        ContextCompat.registerReceiver(
            this,
            sessionBroadcastReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )

        val app = application as SubBoostApp
        app.sessionTracker.start()

        serviceScope.launch {
            app.currentSettings.collectLatest { settings ->
                updateNotification(settings)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as SubBoostApp
        when (intent?.action) {
            ACTION_OPEN_SESSION -> {
                val sid = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
                val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME)
                app.sessionTracker.onBroadcastSessionOpened(sid, pkg)
            }
            ACTION_CLOSE_SESSION -> {
                val sid = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
                app.sessionTracker.onBroadcastSessionClosed(sid)
            }
            ACTION_REFRESH -> {
                app.sessionTracker.refreshNow()
            }
            ACTION_STOP_SERVICE -> {
                app.dspEngine.releaseAll()
                stopSelf()
                return START_NOT_STICKY
            }
        }
        promoteToForeground(app.currentSettings.value)
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(sessionBroadcastReceiver) }
        (application as SubBoostApp).sessionTracker.stop()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun promoteToForeground(settings: SubwooferSettings) {
        val notification = buildNotification(settings)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(settings: SubwooferSettings) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(settings))
    }

    private fun buildNotification(settings: SubwooferSettings): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val body = if (settings.enabled) {
            getString(R.string.service_notification_text, settings.gainDb, settings.crossoverHz)
        } else {
            getString(R.string.service_notification_bypass)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_subwoofer_notification)
            .setContentTitle(getString(R.string.service_notification_title))
            .setContentText(body)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.service_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "subboost_engine"
        private const val NOTIFICATION_ID = 7001

        const val ACTION_OPEN_SESSION = "app.subboost.tv.action.OPEN_SESSION"
        const val ACTION_CLOSE_SESSION = "app.subboost.tv.action.CLOSE_SESSION"
        const val ACTION_REFRESH = "app.subboost.tv.action.REFRESH"
        const val ACTION_STOP_SERVICE = "app.subboost.tv.action.STOP_SERVICE"

        fun startSafely(context: Context, action: String? = null, extrasIntent: Intent? = null) {
            val serviceIntent = Intent(context, SubwooferService::class.java).apply {
                this.action = action
                extrasIntent?.extras?.let { putExtras(it) }
            }
            runCatching {
                ContextCompat.startForegroundService(context, serviceIntent)
            }
        }
    }
}
