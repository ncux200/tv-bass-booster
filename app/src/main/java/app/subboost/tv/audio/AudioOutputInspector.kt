package app.subboost.tv.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

/**
 * Inspects active audio hardware outputs (HDMI ARC/eARC, Optical, AUX/Line-Out, Bluetooth, USB, TV Speakers)
 * to surface accurate routing diagnostics and Passthrough vs PCM advice on TVs.
 */
object AudioOutputInspector {

    enum class OutputKind {
        HDMI_ARC_EARC,
        HDMI,
        OPTICAL_SPDIF,
        LINE_OUT_AUX,
        BLUETOOTH,
        USB_AUDIO,
        TV_SPEAKER,
        OTHER
    }

    data class OutputDeviceSummary(
        val id: Int,
        val productName: String,
        val kind: OutputKind,
        val typeLabel: String,
        val supportsSurroundChannels: Boolean
    )

    data class AudioPathReport(
        val outputs: List<OutputDeviceSummary>,
        val hasExternalDigitalArcOrOptical: Boolean,
        val hardwareSampleRateHz: Int?
    )

    fun inspect(context: Context): AudioPathReport {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return AudioPathReport(emptyList(), hasExternalDigitalArcOrOptical = false, hardwareSampleRateHz = null)

        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val summaries = devices.mapNotNull { info ->
            val kind = classifyDevice(info.type) ?: return@mapNotNull null
            val product = info.productName?.toString()?.trim().orEmpty()
            val label = labelForType(info.type)
            val maxChannels = info.channelCounts.maxOrNull() ?: 2
            OutputDeviceSummary(
                id = info.id,
                productName = product.ifEmpty { label },
                kind = kind,
                typeLabel = label,
                supportsSurroundChannels = maxChannels > 2
            )
        }.distinctBy { "${it.kind}:${it.productName}" }

        val hasDigitalExternal = summaries.any {
            it.kind == OutputKind.HDMI_ARC_EARC ||
                it.kind == OutputKind.HDMI ||
                it.kind == OutputKind.OPTICAL_SPDIF
        }

        val sampleRate = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()

        return AudioPathReport(
            outputs = summaries,
            hasExternalDigitalArcOrOptical = hasDigitalExternal,
            hardwareSampleRateHz = sampleRate
        )
    }

    private fun classifyDevice(type: Int): OutputKind? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_HDMI_EARC) {
            return OutputKind.HDMI_ARC_EARC
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
        ) {
            return OutputKind.BLUETOOTH
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && type == AudioDeviceInfo.TYPE_BLE_BROADCAST) {
            return OutputKind.BLUETOOTH
        }

        return when (type) {
            AudioDeviceInfo.TYPE_HDMI_ARC -> OutputKind.HDMI_ARC_EARC
            AudioDeviceInfo.TYPE_HDMI -> OutputKind.HDMI
            AudioDeviceInfo.TYPE_LINE_DIGITAL -> OutputKind.OPTICAL_SPDIF
            AudioDeviceInfo.TYPE_LINE_ANALOG,
            AudioDeviceInfo.TYPE_AUX_LINE,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> OutputKind.LINE_OUT_AUX
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> OutputKind.BLUETOOTH
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_ACCESSORY,
            AudioDeviceInfo.TYPE_USB_HEADSET -> OutputKind.USB_AUDIO
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE -> OutputKind.TV_SPEAKER
            AudioDeviceInfo.TYPE_TELEPHONY -> null
            else -> OutputKind.OTHER
        }
    }

    private fun labelForType(type: Int): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_HDMI_EARC) {
            return "HDMI eARC"
        }
        return when (type) {
            AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI ARC"
            AudioDeviceInfo.TYPE_HDMI -> "HDMI"
            AudioDeviceInfo.TYPE_LINE_DIGITAL -> "Optical / S/PDIF"
            AudioDeviceInfo.TYPE_LINE_ANALOG -> "Line Out (RCA / 3.5mm)"
            AudioDeviceInfo.TYPE_AUX_LINE -> "AUX Out"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> "3.5mm Headphone / Sub Out"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth Audio"
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_ACCESSORY,
            AudioDeviceInfo.TYPE_USB_HEADSET -> "USB DAC / Audio"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "TV Speakers"
            else -> "Audio Output"
        }
    }
}
