package com.pickle.karaoke

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 소프트웨어 순환 버퍼 에코/딜레이 DSP (순수 Kotlin — Android 의존성 없음).
 *
 * 처리 흐름(샘플 1개 기준)
 * ```
 * dry = x * gain
 * delayed = buffer[pos]                 // delayMs 만큼 전에 기록된 값
 * out = clip(dry + delayed * echoWet)   // 지금 내보낼 소리
 * buffer[pos] = clip(dry + delayed * feedback)  // 다음 순환에 다시 들어갈 값
 * pos = (pos + 1) % delaySamples
 * ```
 * 모든 출력과 버퍼 기록은 `clip()`으로 -1..1 범위로 제한해 폭주(하울링성 증폭)와 클리핑을 막는다.
 * [feedback]을 0.85 이하로 묶어 순환 이득이 1을 넘지 않게 한다.
 * 기본 딜레이는 노래방 에코 체감 구간인 200ms다.
 */
class EchoProcessor(
    val sampleRate: Int = 44100,
    delayMs: Int = 200,
) {
    private var delayBuffer: FloatArray = FloatArray(delaySamplesFor(sampleRate, delayMs))
    private var writePos: Int = 0

    /** 마이크 입력 이득(0..2 배). */
    var gain: Float = 1.0f

    /** 에코(지연 소리) 섞임 비율(0..1). 0이면 에코 없음. */
    var echoWet: Float = 0.4f

    /** 순환 되먹임(0..0.85). 클수록 에코가 여러 번 반복된다. */
    var feedback: Float = 0.28f

    var delayMs: Int = delayMs.coerceAtLeast(1)
        set(value) {
            val ms = value.coerceIn(1, 2000)
            if (ms != field) {
                field = ms
                delayBuffer = FloatArray(delaySamplesFor(sampleRate, ms))
                writePos = 0
            }
        }

    val delaySamples: Int get() = delayBuffer.size

    private fun delaySamplesFor(rate: Int, ms: Int): Int =
        max(1, (rate.toLong() * ms / 1000L).toInt())

    fun reset() {
        delayBuffer.fill(0f)
        writePos = 0
    }

    /** 샘플 1개를 처리해 돌려준다. */
    fun processSample(input: Float): Float {
        val x = if (input.isFinite()) input else 0f
        val g = gain.coerceIn(0f, 2f)
        val wet = echoWet.coerceIn(0f, 1f)
        val fb = feedback.coerceIn(0f, 0.85f)

        val dry = x * g
        val delayed = delayBuffer[writePos]
        val out = clip(dry + delayed * wet)
        delayBuffer[writePos] = clip(dry + delayed * fb)
        writePos = (writePos + 1) % delayBuffer.size
        return out
    }

    /** [samples] 배열을 제자리에서 처리한다. */
    fun process(samples: FloatArray, offset: Int = 0, length: Int = samples.size - offset) {
        val end = (offset + length).coerceAtMost(samples.size)
        for (i in offset until end) {
            samples[i] = processSample(samples[i])
        }
    }

    /** 16-bit PCM(ShortArray)을 제자리에서 처리한다. */
    fun processShorts(pcm: ShortArray, offset: Int = 0, length: Int = pcm.size - offset) {
        val end = (offset + length).coerceAtMost(pcm.size)
        for (i in offset until end) {
            val out = processSample(shortToFloat(pcm[i]))
            pcm[i] = floatToShort(out)
        }
    }

    companion object {
        /** -1..1 밖의 값은 경계로 잘라 클리핑을 막는다. NaN은 0. */
        fun clip(value: Float): Float = if (value.isFinite()) value.coerceIn(-1f, 1f) else 0f

        fun shortToFloat(value: Short): Float = value / 32768f

        fun floatToShort(value: Float): Short =
            (clip(value) * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()

        /** 슬라이더 0..100(%) → 0..1 비율 */
        fun percentToUnit(percent: Int): Float = (percent.coerceIn(0, 100)) / 100f
    }
}
