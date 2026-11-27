package it.bitpolito.mootopay.ui.common

import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager

/** Plays the device's notification sound using its notification audio settings. */
fun playPaymentChime(context: Context) {
    runCatching {
        val uri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_NOTIFICATION)
            ?: return
        RingtoneManager.getRingtone(context.applicationContext, uri)?.apply {
            audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            play()
        }
    }
}
