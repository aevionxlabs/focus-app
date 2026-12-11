package com.focus.app.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import kotlinx.coroutines.*
import kotlin.math.PI
import kotlin.math.sin

/**
 * Plays synthesized multi-tone built-in alarm melodies via AudioTrack on USAGE_ALARM,
 * with smooth per-alarm gradual volume ramping and AudioFocus lifecycle management.
 */
object AlarmTonePlayer {

    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var playJob: Job? = null
    private var previewJob: Job? = null

    @Volatile
    private var currentVolume: Float = 0.25f

    private var focusRequest: AudioFocusRequest? = null

    fun startAlarmPlayback(
        context: Context,
        sound: AlarmSoundOption,
        gradualVolumeEnabled: Boolean,
        startVolumePercent: Int,
        maxVolumePercent: Int,
        rampDurationSeconds: Int
    ) {
        stopPreview()
        stopAlarmPlayback(context)

        requestAlarmAudioFocus(context)

        val startVol = (startVolumePercent.coerceIn(5, 100) / 100f)
        val maxVol = (maxVolumePercent.coerceIn(startVolumePercent, 100) / 100f)
        currentVolume = if (gradualVolumeEnabled) startVol else maxVol

        playJob = scope.launch {
            val rampJob = if (gradualVolumeEnabled && rampDurationSeconds > 0 && maxVol > startVol) {
                launch {
                    val steps = rampDurationSeconds.coerceAtLeast(1) * 4 // 250ms steps
                    for (step in 1..steps) {
                        if (!isActive) break
                        delay(250L)
                        val fraction = step.toFloat() / steps.toFloat()
                        currentVolume = (startVol + (maxVol - startVol) * fraction).coerceIn(0.05f, 1f)
                    }
                    currentVolume = maxVol
                }
            } else {
                null
            }

            try {
                runToneLoop(sound, isPreview = false)
            } finally {
                rampJob?.cancel()
            }
        }
    }

    fun previewSound(
        context: Context,
        sound: AlarmSoundOption,
        volumePercent: Int = 65
    ) {
        if (playJob?.isActive == true) return
        stopPreview()
        currentVolume = (volumePercent.coerceIn(10, 100) / 100f)
        previewJob = scope.launch {
            withTimeoutOrNull(2600L) {
                runToneLoop(sound, isPreview = true)
            }
        }
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
    }

    fun stopAlarmPlayback(context: Context) {
        playJob?.cancel()
        playJob = null
        abandonAlarmAudioFocus(context)
    }

    private suspend fun CoroutineScope.runToneLoop(sound: AlarmSoundOption, isPreview: Boolean) {
        val cadenceSamples = ((SAMPLE_RATE * sound.cadenceMs) / 1000L).toInt().coerceAtLeast(1024)
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(cadenceSamples * 2)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        val pulseA = buildMelodyBuffer(sound.baseFreqHz, cadenceSamples, activeRatio = 0.72f)
        val pulseB = buildMelodyBuffer(sound.secondaryFreqHz, cadenceSamples, activeRatio = 0.72f)
        var toggle = false

        try {
            track.setVolume(currentVolume)
            track.play()
            while (isActive) {
                track.setVolume(currentVolume)
                val buf = if (toggle) pulseB else pulseA
                track.write(buf, 0, buf.size)
                toggle = !toggle
                if (!isPreview) {
                    delay(40L)
                }
            }
        } catch (_: Exception) {
        } finally {
            try {
                track.pause()
                track.flush()
                track.release()
            } catch (_: Exception) {}
        }
    }

    private fun buildMelodyBuffer(freqHz: Double, totalSamples: Int, activeRatio: Float): ShortArray {
        val pcm = ShortArray(totalSamples)
        val toneSamples = (totalSamples * activeRatio).toInt()
        val fadeSamples = (SAMPLE_RATE * 0.018).toInt().coerceAtLeast(1)

        for (i in 0 until toneSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val fundamental = sin(2.0 * PI * freqHz * t)
            val harmonic = 0.30 * sin(2.0 * PI * (freqHz * 1.5) * t)
            val env = when {
                i < fadeSamples -> i.toFloat() / fadeSamples
                i > toneSamples - fadeSamples -> (toneSamples - i).toFloat() / fadeSamples
                else -> 1f
            }.coerceIn(0f, 1f)
            val sample = ((fundamental + harmonic) * 0.68 * env * Short.MAX_VALUE).toInt()
            pcm[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return pcm
    }

    private fun requestAlarmAudioFocus(context: Context) {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(false)
                    .build()
                focusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            }
        } catch (_: Exception) {}
    }

    private fun abandonAlarmAudioFocus(context: Context) {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        } catch (_: Exception) {}
    }
}
