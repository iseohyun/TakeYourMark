package com.example.takeyourmark

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * 출발 신호음(부저 · 호루라기)을 그 자리에서 만들어 재생한다.
 * 부저 길이를 설정에서 바꿀 수 있도록 음원 파일 대신 PCM을 직접 합성한다.
 */
class SignalSounds {
    private val sampleRate = 44_100
    private var currentTrack: AudioTrack? = null

    /** 출발 부저(혼): 기존 음원과 같은 약 915Hz 톤 */
    fun playHorn(durationMs: Int) {
        play(synthHorn(durationMs))
    }

    /** 호루라기 짧게 3번 (탈의 신호) */
    fun playShortWhistles() {
        val beep = synthWhistle(SHORT_WHISTLE_MS)
        val gap = ShortArray(samples(SHORT_WHISTLE_GAP_MS))
        play(beep + gap + beep + gap + beep)
    }

    /** 호루라기 길게 1번 (출발대에 올라가는 신호) */
    fun playLongWhistle() {
        play(synthWhistle(LONG_WHISTLE_MS))
    }

    fun release() {
        currentTrack?.let { track ->
            runCatching { track.stop() }
            track.release()
        }
        currentTrack = null
    }

    private fun play(pcm: ShortArray) {
        release()
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        track.write(pcm, 0, pcm.size)
        track.play()
        currentTrack = track
    }

    private fun samples(ms: Int) = sampleRate * ms / 1000

    /** 짧은 페이드 인 · 아웃으로 시작과 끝의 '딱' 소리를 없앤다 */
    private fun envelope(i: Int, n: Int, attack: Int, release: Int): Double {
        val a = if (i < attack) i.toDouble() / attack else 1.0
        val r = if (i > n - release) (n - i).toDouble() / release else 1.0
        return min(a, r)
    }

    private fun synthHorn(durationMs: Int): ShortArray {
        val n = samples(durationMs)
        val attack = samples(8)
        val release = samples(15)
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val v = sin(2 * PI * HORN_HZ * t) +
                0.35 * sin(2 * PI * HORN_HZ * 2 * t) +
                0.15 * sin(2 * PI * HORN_HZ * 3 * t)
            (v / 1.5 * 0.8 * envelope(i, n, attack, release) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    /** 콩 호루라기처럼 약 3kHz에 빠르게 떨리는(trill) 소리 */
    private fun synthWhistle(durationMs: Int): ShortArray {
        val n = samples(durationMs)
        val attack = samples(12)
        val release = samples(30)
        var phase = 0.0
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val trill = sin(2 * PI * WHISTLE_TRILL_HZ * t)
            phase += 2 * PI * (WHISTLE_HZ + 120 * trill) / sampleRate
            val v = (0.8 + 0.2 * trill) * sin(phase)
            (v * 0.7 * envelope(i, n, attack, release) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    companion object {
        const val HORN_HZ = 915.0
        const val WHISTLE_HZ = 3000.0
        const val WHISTLE_TRILL_HZ = 28.0
        const val SHORT_WHISTLE_MS = 180
        const val SHORT_WHISTLE_GAP_MS = 150
        const val LONG_WHISTLE_MS = 1500

        /** 짧게 3번 전체 길이 */
        const val SHORT_WHISTLES_TOTAL_MS = SHORT_WHISTLE_MS * 3 + SHORT_WHISTLE_GAP_MS * 2

        /** 규정에 부저 길이 조항이 없어 국제 경기 체감 길이로 정한 기본값 */
        const val DEFAULT_HORN_MS = 500
    }
}
