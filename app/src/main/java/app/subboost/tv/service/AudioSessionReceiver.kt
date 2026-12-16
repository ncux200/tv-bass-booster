package app.subboost.tv.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import app.subboost.tv.SubBoostApp

/**
 * Captures explicit audio effect control session broadcasts emitted by media players (Kodi, VLC, Plex, etc.).
 */
class AudioSessionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as SubBoostApp
        val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
        val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME)
        if (sessionId <= 0) return

        when (intent.action) {
            AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                app.sessionTracker.onBroadcastSessionOpened(sessionId, pkg)
                SubwooferService.startSafely(context, SubwooferService.ACTION_OPEN_SESSION, intent)
            }
            AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                app.sessionTracker.onBroadcastSessionClosed(sessionId)
            }
        }
    }
}
