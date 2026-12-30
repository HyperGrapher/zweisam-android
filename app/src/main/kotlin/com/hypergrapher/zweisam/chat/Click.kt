package com.hypergrapher.zweisam.chat

import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.hypergrapher.zweisam.R

/**
 * The click for a message that arrives while the app is open. It goes by the phone's notification volume, so a phone
 * on silent stays silent. Sounds for a closed app are notifications, A6.
 */
@Composable
fun rememberClick(): () -> Unit {
    val context = LocalContext.current.applicationContext
    val pool =
        remember {
            SoundPool
                .Builder()
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                ).build()
        }
    val sound = remember(pool) { pool.load(context, R.raw.arrived, 1) }
    DisposableEffect(pool) { onDispose { pool.release() } }
    return remember(pool) { { pool.play(sound, 1f, 1f, 1, 0, 1f) } }
}
