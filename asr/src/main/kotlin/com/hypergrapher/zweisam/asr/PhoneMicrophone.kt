package com.hypergrapher.zweisam.asr

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder

/** The real microphone: 16 kHz, mono, 16 bit. Other apps are quiet while it is open. */
class PhoneMicrophone(
    private val context: Context,
) : Microphone {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var record: AudioRecord? = null
    private var focus: AudioFocusRequest? = null

    override fun open(
        raw: Boolean,
        onTaken: () -> Unit,
    ) {
        release()
        if (focus == null) focus = askForFocus(onTaken)
        val source = if (raw) MediaRecorder.AudioSource.VOICE_RECOGNITION else MediaRecorder.AudioSource.MIC
        record = start(source) ?: throw MicrophoneException()
    }

    override fun read(into: ShortArray): Int = record?.read(into, 0, into.size) ?: -1

    override fun close() {
        release()
        focus?.let(audio::abandonAudioFocusRequest)
        focus = null
    }

    private fun release() {
        record?.release()
        record = null
    }

    /** Refused during a phone call. */
    private fun askForFocus(onTaken: () -> Unit): AudioFocusRequest {
        val request =
            AudioFocusRequest
                .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                ).setOnAudioFocusChangeListener { change ->
                    if (change < 0) onTaken()
                }.build()
        if (audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) throw MicrophoneException()
        return request
    }

    private fun start(source: Int): AudioRecord? {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val smallest =
            AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        val record =
            try {
                AudioRecord(
                    source,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    // Two seconds, so nothing is lost when the phone is busy.
                    maxOf(smallest, 2 * 2 * SAMPLE_RATE),
                )
            } catch (_: IllegalArgumentException) {
                return null
            }
        if (record.state == AudioRecord.STATE_INITIALIZED) {
            try {
                record.startRecording()
                if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) return record
            } catch (_: IllegalStateException) {
                // Another app has the microphone.
            }
        }
        record.release()
        return null
    }
}
