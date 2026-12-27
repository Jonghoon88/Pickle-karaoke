package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class EchoProcessorTest {

    private fun processor(delaySamples: Int = 4, gain: Float = 1f, wet: Float = 0.5f, feedback: Float = 0.5f): EchoProcessor {
        // sampleRate 1000 → 1ms = 1 sample
        return EchoProcessor(sampleRate = 1000, delayMs = delaySamples).apply {
            this.gain = gain
            this.echoWet = wet
            this.feedback = feedback
        }
    }

    @Test
    fun silenceStaysSilent() {
        val p = processor()
        val out = FloatArray(64) { p.processSample(0f) }
        assertTrue(out.all { it == 0f })
    }

    @Test
    fun dryPassThroughWhenWetZero() {
        val p = processor(gain = 0.5f, wet = 0f, feedback = 0f)
        val out = FloatArray(8) { i -> p.processSample(if (i == 0) 1f else 0f) }
        assertEquals(0.5f, out[0], 1e-6f)
        for (i in 1 until 8) assertEquals(0f, out[i], 1e-6f)
    }

    @Test
    fun echoAppearsAfterDelaySamples() {
        val p = processor(delaySamples = 4, gain = 1f, wet = 0.5f, feedback = 0f)
        val out = FloatArray(10) { i -> p.processSample(if (i == 0) 1f else 0f) }
        assertEquals(1f, out[0], 1e-6f)
        for (i in 1..3) assertEquals(0f, out[i], 1e-6f)
        assertEquals(0.5f, out[4], 1e-6f)
        for (i in 5..9) assertEquals(0f, out[i], 1e-6f)
    }

    @Test
    fun feedbackRepeatsEchoWithDecay() {
        val p = processor(delaySamples = 4, gain = 1f, wet = 0.5f, feedback = 0.5f)
        val out = FloatArray(13) { i -> p.processSample(if (i == 0) 1f else 0f) }
        assertEquals(1f, out[0], 1e-6f)
        assertEquals(0.5f, out[4], 1e-6f)
        assertEquals(0.25f, out[8], 1e-6f)
        assertEquals(0.125f, out[12], 1e-6f)
    }

    @Test
    fun outputIsAlwaysClippedInsideUnitRange() {
        val p = processor(delaySamples = 2, gain = 2f, wet = 1f, feedback = 0.85f)
        var maxAbs = 0f
        repeat(5000) { i ->
            val x = if (i % 2 == 0) 1f else -1f
            val y = p.processSample(x)
            assertTrue(y in -1f..1f)
            maxAbs = maxOf(maxAbs, abs(y))
        }
        assertEquals(1f, maxAbs, 1e-6f)
    }

    @Test
    fun gainAboveRangeIsClampedAndFeedbackBounded() {
        val p = processor(delaySamples = 2, gain = 100f, wet = 5f, feedback = 5f)
        var last = 0f
        repeat(2000) {
            last = p.processSample(0.5f)
            assertTrue(last.isFinite())
            assertTrue(last in -1f..1f)
        }
        // 되먹임이 0.85로 제한되고, 입력이 계속 들어와도 출력은 1을 넘지 않는다
        assertTrue(abs(last) <= 1f)
    }

    @Test
    fun nanAndInfiniteInputsAreTreatedAsZero() {
        val p = processor()
        val a = p.processSample(Float.NaN)
        val b = p.processSample(Float.POSITIVE_INFINITY)
        assertEquals(0f, a, 0f)
        assertTrue(b.isFinite())
    }

    @Test
    fun processInPlaceHandlesOffsetAndLength() {
        val p = processor(delaySamples = 4, gain = 1f, wet = 0f)
        val buf = floatArrayOf(9f, 0.25f, -0.5f, 7f)
        p.process(buf, offset = 1, length = 2)
        assertEquals(9f, buf[0], 0f)       // 범위 밖은 그대로
        assertEquals(0.25f, buf[1], 1e-6f)
        assertEquals(-0.5f, buf[2], 1e-6f)
        assertEquals(7f, buf[3], 0f)
    }

    @Test
    fun processShortsConvertsPcmAndPreventsClipping() {
        val p = processor(delaySamples = 2, gain = 1f, wet = 0f)
        val pcm = shortArrayOf(32767, -32768, 16384, -16384)
        p.processShorts(pcm)
        for (s in pcm) {
            assertTrue(s in Short.MIN_VALUE..Short.MAX_VALUE)
        }
        assertEquals(32766, pcm[0].toInt()) // 32767/32768 * 32767 = 32766.0
        assertEquals(-32767, pcm[1].toInt()) // -32768 → -1.0 * 32767
        assertEquals(16384, pcm[2].toInt())
    }

    @Test
    fun processShortsClipsOverdrivenSignal() {
        val p = processor(delaySamples = 2, gain = 2f, wet = 1f, feedback = 0.8f)
        val pcm = ShortArray(500) { 32767 }
        p.processShorts(pcm)
        assertTrue(pcm.any { it.toInt() == 32767 })
        assertTrue(pcm.all { it >= Short.MIN_VALUE && it <= Short.MAX_VALUE })
    }

    @Test
    fun resetClearsDelayBuffer() {
        val p = processor(delaySamples = 4, gain = 1f, wet = 0.5f, feedback = 0.5f)
        p.processSample(1f)
        p.reset()
        val out = FloatArray(8) { p.processSample(0f) }
        assertTrue(out.all { it == 0f })
    }

    @Test
    fun delayMsSetterRebuildsBuffer() {
        val p = EchoProcessor(sampleRate = 1000, delayMs = 10)
        assertEquals(10, p.delaySamples)
        p.processSample(1f) // 버퍼에 값이 들어간 상태
        p.delayMs = 5
        assertEquals(5, p.delaySamples)
        // 버퍼가 새로 만들어져 이전 값이 남아 있지 않다
        val out = FloatArray(5) { p.processSample(0f) }
        assertTrue(out.all { it == 0f })
        p.delayMs = 99999
        assertEquals(2000, p.delaySamples) // 상한 2000ms
        p.delayMs = 0
        assertEquals(1, p.delaySamples)    // 하한 1ms
    }

    @Test
    fun defaultProcessorIs110MsAt44100() {
        val p = EchoProcessor()
        assertEquals(44100 * 110 / 1000, p.delaySamples)
        assertNotEquals(0, p.delaySamples)
    }

    @Test
    fun clipAndConversionHelpers() {
        assertEquals(1f, EchoProcessor.clip(5f), 0f)
        assertEquals(-1f, EchoProcessor.clip(-5f), 0f)
        assertEquals(0f, EchoProcessor.clip(Float.NaN), 0f)
        assertEquals(0.5f, EchoProcessor.shortToFloat(16384), 1e-4f)
        assertEquals(32767, EchoProcessor.floatToShort(2f).toInt())
        assertEquals(-32767, EchoProcessor.floatToShort(-2f).toInt())
        assertEquals(0.5f, EchoProcessor.percentToUnit(50), 1e-6f)
        assertEquals(0f, EchoProcessor.percentToUnit(-10), 0f)
        assertEquals(1f, EchoProcessor.percentToUnit(250), 0f)
    }

    @Test
    fun micSliderMappingsAreBounded() {
        assertEquals(0f, MicEchoEngine.micVolumeToGain(0), 1e-6f)
        assertEquals(2f, MicEchoEngine.micVolumeToGain(100), 1e-6f)
        assertEquals(0f, MicEchoEngine.echoStrengthToWet(0), 1e-6f)
        assertEquals(0.75f, MicEchoEngine.echoStrengthToWet(100), 1e-6f)
        assertEquals(1.24f, MicEchoEngine.micVolumeToGain(62), 1e-3f)
    }
}
