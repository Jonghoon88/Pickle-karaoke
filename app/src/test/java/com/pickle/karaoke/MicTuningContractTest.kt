package com.pickle.karaoke

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v1.0.7 실차 마이크 테스트 피드백 반영 계약:
 * - 마이크 볼륨은 제곱 커브(0% = 0f 무음, 50% ≈ 0.225, 100% = 0.9)로 낮은 구간을 미세 조절
 * - 에코 딜레이 200ms, wet 0..0.85, feedback = wet*0.70 (상한 0.65)
 * - Android 기본 AEC/NS/AGC는 추가하지 않고 VOICE_COMMUNICATION 유지
 * - 저장된 볼륨·에코 값이 엔진 시작 전에 적용된다.
 */
class MicTuningContractTest {

    private fun moduleFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() } ?: error("파일을 찾을 수 없습니다: $relative")
    }

    private fun read(relative: String): String = moduleFile(relative).readText(Charsets.UTF_8)

    @Test
    fun micVolumeUsesSquaredCurveWithLowerMaxGain() {
        val engine = read("src/main/java/com/pickle/karaoke/MicEchoEngine.kt")
        assertTrue(engine.contains("const val MAX_MIC_GAIN = 0.9f"))
        assertTrue(engine.contains("return unit * unit * MAX_MIC_GAIN"))
        assertFalse("예전 2배 선형 매핑이 남아 있으면 안 됩니다", engine.contains("percentToUnit(percent) * 2f"))
        // 0% = 0f, 50% ≈ 0.225, 100% = 0.9
        assertTrue(MicEchoEngine.micVolumeToGain(0) == 0f)
        assertTrue(MicEchoEngine.micVolumeToGain(50) in 0.20f..0.26f)
        assertTrue(MicEchoEngine.micVolumeToGain(100) in 0.85f..1.0f)
    }

    @Test
    fun echoTuningMatchesFeedback() {
        val engine = read("src/main/java/com/pickle/karaoke/MicEchoEngine.kt")
        assertTrue(engine.contains("const val ECHO_DELAY_MS = 200"))
        assertTrue(engine.contains("EchoProcessor(rate, delayMs = ECHO_DELAY_MS)"))
        assertTrue(engine.contains("const val MAX_ECHO_WET = 0.85f"))
        assertTrue(engine.contains("const val ECHO_FEEDBACK_RATIO = 0.70f"))
        assertTrue(engine.contains("const val MAX_ECHO_FEEDBACK = 0.65f"))
        assertTrue(engine.contains("processor.feedback = feedbackForWet(wet)"))
        assertTrue(engine.contains("(wet.coerceIn(0f, 1f) * ECHO_FEEDBACK_RATIO).coerceIn(0f, MAX_ECHO_FEEDBACK)"))

        val proc = read("src/main/java/com/pickle/karaoke/EchoProcessor.kt")
        assertTrue(proc.contains("delayMs: Int = 200"))
        assertFalse(proc.contains("delayMs: Int = 110"))
    }

    @Test
    fun noForcedAndroidAecNsAgcAndVoiceCommunicationKept() {
        val engine = read("src/main/java/com/pickle/karaoke/MicEchoEngine.kt")
        for (forbidden in listOf("AcousticEchoCanceler", "NoiseSuppressor", "AutomaticGainControl")) {
            assertFalse("Android 기본 처리 무리하게 추가 금지: $forbidden", engine.contains(forbidden))
        }
        assertTrue(engine.contains("MediaRecorder.AudioSource.VOICE_COMMUNICATION"))
        assertFalse(engine.contains("VOICE_RECOGNITION"))
    }

    @Test
    fun storedVolumeAndEchoAppliedOnStartAndSliderChanges() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val apply = activity.substringAfter("private fun applyMicParams()").substringBefore("private fun onMicVolumeChanged")
        assertTrue(apply.contains("micEngine.micGain = MicEchoEngine.micVolumeToGain(store.micVolume)"))
        assertTrue(apply.contains("micEngine.echoWet = MicEchoEngine.echoStrengthToWet(store.echoStrength)"))

        val start = activity.substringAfter("private fun startMicEngine()").substringBefore("private fun toggleMic()")
        val applyPos = start.indexOf("applyMicParams()")
        val startPos = start.indexOf("micEngine.start()")
        assertTrue("엔진 시작 전에 저장값 적용", applyPos >= 0 && startPos > applyPos)

        val load = activity.substringAfter("private fun loadStoredState()").substringBefore("private fun setupListeners()")
        assertTrue("초기 로드 시 적용", load.contains("applyMicParams()"))

        // v1.0.10: 메인 바·설정 슬라이더 모두 공용 변경 경로(onMicVolumeChanged/onEchoStrengthChanged)로 연결된다.
        val slider = activity.substringAfter("seekMicVol.setOnSeekBarChangeListener").substringBefore("seekEcho.setOnSeekBarChangeListener")
        assertTrue("메인 볼륨 슬라이더 즉시 반영", slider.contains("onMicVolumeChanged(progress)"))
        val echoSlider = activity.substringAfter("seekEcho.setOnSeekBarChangeListener").substringBefore("speedChips.forEach")
        assertTrue("메인 에코 슬라이더 즉시 반영", echoSlider.contains("onEchoStrengthChanged(progress)"))
        val volumeFn = activity.substringAfter("private fun onMicVolumeChanged(").substringBefore("private fun onEchoStrengthChanged(")
        assertTrue(volumeFn.contains("store.micVolume = value"))
        assertTrue(volumeFn.contains("applyMicParams()"))
        assertTrue(volumeFn.contains("syncMicUi()"))
        val echoFn = activity.substringAfter("private fun onEchoStrengthChanged(").substringBefore("private fun hasPermission")
        assertTrue(echoFn.contains("store.echoStrength = value"))
        assertTrue(echoFn.contains("applyMicParams()"))
        assertTrue(echoFn.contains("syncMicUi()"))
    }

    @Test
    fun engineInfoShows200MsEchoDelay() {
        val dialog = read("src/main/res/layout/dialog_settings.xml")
        assertTrue(dialog.contains("200ms 에코 딜레이"))
        assertFalse(dialog.contains("110ms 에코 딜레이"))
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("200ms 에코 딜레이"))
        assertFalse(activity.contains("110ms 에코 딜레이"))
    }
}
