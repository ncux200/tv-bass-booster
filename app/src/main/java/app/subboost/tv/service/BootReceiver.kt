package app.subboost.tv.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.subboost.tv.SubBoostApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restores subwoofer amplification when the TV boots or app updates,
 * respecting Android 15 background FGS restrictions without crashing.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        val app = context.applicationContext as SubBoostApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.settingsRepository.getSnapshot()
                if (settings.autoStartOnBoot && settings.enabled) {
                    app.applySettings(settings)
                    SubwooferService.startSafely(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
