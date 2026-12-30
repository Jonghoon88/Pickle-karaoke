package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v1.0.10 마이크 켜짐 상태 양방향 동기화 · 메인/설정 슬라이더 실시간 연동 계약 테스트.
 * - 실행 여부(MicEchoEngine.isRunning)와 저장값(KaraokeStore.micVolume/echoStrength)이 단일 진실 소스.
 * - 메인 바 버튼·슬라이더·수치와 `설정 · 마이크` 다이얼로그의 상태·버튼·슬라이더·수치가
 *   syncMicUi() 하나로 함께 갱신된다.
 * - 메인 바 ↔ 설정 화면 슬라이더는 공용 변경 경로(onMicVolumeChanged/onEchoStrengthChanged)로 양방향 동기화.
 */
class MicSyncContractTest {

    private fun moduleFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() } ?: error("파일을 찾을 수 없습니다: $relative")
    }

    private fun read(relative: String): String = moduleFile(relative).readText(Charsets.UTF_8)

    // ------------------------------------------------------------ 순수 정책
    @Test
    fun snapshotDerivesToggleButtonStateAndLabelsFromSingleSource() {
        val off = MicUiState.snapshot(running = false, volumePercent = 62, echoPercent = 48)
        assertEquals("● 마이크 꺼짐", off.toggleText)
        assertFalse(off.toggleActive)
        assertEquals("마이크 테스트", off.testButtonText)
        assertEquals("마이크 테스트 시작", off.dialogTestButtonText)
        assertEquals("62%", off.volumeLabel)
        assertEquals("48%", off.echoLabel)
        assertEquals("마이크 엔진: 중지됨", off.dialogStateText("블루투스 SCO 마이크", 44100))

        val on = MicUiState.snapshot(running = true, volumePercent = 0, echoPercent = 59)
        assertEquals("● 마이크 켜짐", on.toggleText)
        assertTrue(on.toggleActive)
        assertEquals("테스트 중지", on.testButtonText)
        assertEquals("마이크 테스트 중지", on.dialogTestButtonText)
        assertEquals("0%", on.volumeLabel)
        assertEquals("59%", on.echoLabel)
        val state = on.dialogStateText("블루투스 SCO 마이크", 44100)
        assertTrue(state.contains("작동 중"))
        assertTrue(state.contains("마이크 0%"))
        assertTrue(state.contains("에코 59%"))
    }

    @Test
    fun percentValuesAreClampedAndSeekSyncOnlyWhenDifferent() {
        val snap = MicUiState.snapshot(running = true, volumePercent = 150, echoPercent = -3)
        assertEquals(100, snap.volumePercent)
        assertEquals(0, snap.echoPercent)
        assertFalse(snap.needsVolumeSeekSync(100))
        assertTrue(snap.needsVolumeSeekSync(62))
        assertFalse(snap.needsEchoSeekSync(0))
        assertTrue(snap.needsEchoSeekSync(48))

        assertEquals(59, MicUiState.resolveVolume(62, 59))
        assertEquals(62, MicUiState.resolveVolume(62, 62))
        assertEquals(100, MicUiState.resolveEcho(48, 130))
        assertEquals(0, MicUiState.resolveEcho(48, -10))
    }

    // ------------------------------------------------------------ 소스 계약: 단일 진실 소스
    @Test
    fun syncMicUiUpdatesMainBarAndDialogFromEngineAndStore() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val sync = activity.substringAfter("private fun syncMicUi()").substringBefore("private fun reconcileMicUi()")
        assertTrue(
            "실행 여부·볼륨·에코를 엔진과 저장소에서 한 번에 읽어야 합니다",
            sync.contains("val snap = MicUiState.snapshot(micEngine.isRunning, store.micVolume, store.echoStrength)")
        )
        // 메인 바 `마이크 켜짐/꺼짐` 버튼: 문구 + 초록 활성 불
        assertTrue(sync.contains("btnMicToggle.text = snap.toggleText"))
        assertTrue(sync.contains("if (snap.toggleActive) R.drawable.bg_btn_green else R.drawable.bg_btn_secondary"))
        assertTrue(sync.contains("btnMicTest.text = snap.testButtonText"))
        // 메인 바 슬라이더·수치
        assertTrue(sync.contains("if (snap.needsVolumeSeekSync(seekMicVol.progress)) seekMicVol.progress = snap.volumePercent"))
        assertTrue(sync.contains("if (snap.needsEchoSeekSync(seekEcho.progress)) seekEcho.progress = snap.echoPercent"))
        assertTrue(sync.contains("tvMicVolVal.text = snap.volumeLabel"))
        assertTrue(sync.contains("tvEchoVal.text = snap.echoLabel"))
        // 설정 · 마이크 다이얼로그 상태·버튼·슬라이더·수치
        assertTrue(sync.contains("dlgMicState?.text = snap.dialogStateText(micEngine.inputName, micEngine.sampleRate)"))
        assertTrue(sync.contains("dlgMicTest?.text = snap.dialogTestButtonText"))
        assertTrue(sync.contains("needsVolumeSeekSync(it.progress)) it.progress = snap.volumePercent"))
        assertTrue(sync.contains("needsEchoSeekSync(it.progress)) it.progress = snap.echoPercent"))
        assertTrue(sync.contains("dlgTvMicVolVal?.text = snap.volumeLabel"))
        assertTrue(sync.contains("dlgTvEchoVal?.text = snap.echoLabel"))
        // 마지막으로 그린 값 기록 → 폴링 안전망이 변화를 감지할 수 있다
        assertTrue(sync.contains("micUiRunning = snap.running"))
        assertTrue(sync.contains("micUiVolume = snap.volumePercent"))
        assertTrue(sync.contains("micUiEcho = snap.echoPercent"))
    }

    @Test
    fun everyMicStateChangePathCallsSyncMicUi() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val handler = activity.substringAfter("private fun handleMicEvent(").substringBefore("// ---------------------------------------------------------------- 폰으로 키 보내기")
        for (event in listOf("\"started\"", "\"stopped\"", "message.startsWith(\"error:\")")) {
            assertTrue("이벤트 처리 누락: $event", handler.contains(event))
        }
        assertEquals("세 이벤트 모두 syncMicUi로 맞춰야 합니다", 3, "syncMicUi()".toRegex().findAll(handler).count())

        val start = activity.substringAfter("private fun startMicEngine()").substringBefore("private fun toggleMic()")
        assertTrue(start.contains("syncMicUi()"))

        val launcher = activity.substringAfter("private val micPermissionLauncher").substringBefore("// ---------------------------------------------------------------- 생명주기")
        assertTrue("권한 거부 시에도 상태 동기화", launcher.contains("syncMicUi()"))

        val resume = activity.substringAfter("override fun onResume()").substringBefore("override fun onPause()")
        assertTrue("화면 복귀 시 동기화", resume.contains("syncMicUi()"))
        assertTrue("500ms 안전망 폴링 시작", resume.contains("mainHandler.post(micStatePoll)"))
        val pause = activity.substringAfter("override fun onPause()").substringBefore("override fun onStop()")
        assertTrue("폴링 정지", pause.contains("mainHandler.removeCallbacks(micStatePoll)"))

        val create = activity.substringAfter("override fun onCreate(").substringBefore("override fun onResume()")
        assertTrue(create.contains("updateAllUi()"))
        val all = activity.substringAfter("private fun updateAllUi()").substringBefore("private fun updateNavUi()")
        assertTrue("초기 화면도 syncMicUi로", all.contains("syncMicUi()"))
    }

    @Test
    fun pollingSafetyNetReconcilesDriftedMicState() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val reconcile = activity.substringAfter("private fun reconcileMicUi()").substringBefore("private val micStatePoll")
        assertTrue(reconcile.contains("micUiRunning != micEngine.isRunning"))
        assertTrue(reconcile.contains("micUiVolume != store.micVolume"))
        assertTrue(reconcile.contains("micUiEcho != store.echoStrength"))
        assertTrue(reconcile.contains("syncMicUi()"))
        val poll = activity.substringAfter("private val micStatePoll").substringBefore("private fun updateBtPill()")
        assertTrue(poll.contains("reconcileMicUi()"))
        assertTrue(poll.contains("postDelayed(this, 500L)"))
    }

    @Test
    fun togglePathsShareOneSetMicEnabledFunction() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val toggleMic = activity.substringAfter("private fun toggleMic()").substringBefore("private fun toggleMicTest()")
        assertTrue(toggleMic.contains("setMicEnabled(on = !micEngine.isRunning, viaTest = false)"))
        val toggleTest = activity.substringAfter("private fun toggleMicTest()").substringBefore("private fun setMicEnabled(")
        assertTrue(toggleTest.contains("setMicEnabled(on = !micEngine.isRunning, viaTest = true)"))
        val setMic = activity.substringAfter("private fun setMicEnabled(").substringBefore("private fun handleMicEvent(")
        assertTrue(setMic.contains("requestPermissionAndStartMic()"))
        assertTrue(setMic.contains("micEngine.stop()"))
        assertTrue(setMic.contains("syncMicUi()"))
    }

    @Test
    fun engineClearsRunningStateWhenCaptureLoopEndsUnexpectedly() {
        val engine = read("src/main/java/com/pickle/karaoke/MicEchoEngine.kt")
        val loop = engine.substringAfter("private fun captureLoop(").substringBefore("companion object")
        assertTrue("캡처 루프가 스스로 끝나면 isRunning을 내려야 합니다", loop.contains("finally {"))
        assertTrue(loop.contains("isRunning = false"))
        assertTrue(loop.contains("endedByItself = true"))
        assertTrue(loop.contains("onEngineEvent(\"error:\$failure\")"))
        assertTrue(loop.contains("onEngineEvent(\"stopped\")"))
        // 슬라이더 변경이 실행 중 엔진에 즉시 반영되도록 매 버퍼마다 최신 값을 읽는다.
        assertTrue(loop.contains("processor.gain = micGain.coerceIn(0f, MAX_MIC_GAIN)"))
        assertTrue(loop.contains("processor.echoWet = wet"))
        assertTrue(loop.contains("processor.feedback = feedbackForWet(wet)"))
    }

    // ------------------------------------------------------------ 소스 계약: 슬라이더 양방향 동기화
    @Test
    fun settingsDialogNowHasMicSlidersWiredToSharedHandlers() {
        val dialog = read("src/main/res/layout/dialog_settings.xml")
        for (id in listOf("seekDlgMicVol", "tvDlgMicVolVal", "seekDlgEcho", "tvDlgEchoVal")) {
            assertTrue("@+id/$id 없음", dialog.contains("@+id/$id"))
        }
        assertTrue(dialog.contains("마이크 볼륨"))
        assertTrue(dialog.contains("에코 강도"))
        val volBlock = dialog.substringAfter("android:id=\"@+id/seekDlgMicVol\"").substringBefore("/>")
        assertTrue(volBlock.contains("android:max=\"100\""))
        val echoBlock = dialog.substringAfter("android:id=\"@+id/seekDlgEcho\"").substringBefore("/>")
        assertTrue(echoBlock.contains("android:max=\"100\""))

        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("dlgSeekMicVol = dialog.findViewById(R.id.seekDlgMicVol)"))
        assertTrue(activity.contains("dlgTvMicVolVal = dialog.findViewById(R.id.tvDlgMicVolVal)"))
        assertTrue(activity.contains("dlgSeekEcho = dialog.findViewById(R.id.seekDlgEcho)"))
        assertTrue(activity.contains("dlgTvEchoVal = dialog.findViewById(R.id.tvDlgEchoVal)"))
        assertTrue(activity.contains("dlgSeekMicVol?.setOnSeekBarChangeListener(simpleSeek { progress -> onMicVolumeChanged(progress) })"))
        assertTrue(activity.contains("dlgSeekEcho?.setOnSeekBarChangeListener(simpleSeek { progress -> onEchoStrengthChanged(progress) })"))
        // 다이얼로그를 닫으면 참조를 정리한다.
        val dismiss = activity.substringAfter("dialog.setOnDismissListener {").substringBefore("settingsDialog = dialog")
        for (id in listOf("dlgSeekMicVol = null", "dlgTvMicVolVal = null", "dlgSeekEcho = null", "dlgTvEchoVal = null")) {
            assertTrue("닫힐 때 정리 누락: $id", dismiss.contains(id))
        }
    }

    @Test
    fun mainBarAndDialogSlidersShareOneLivePathIntoEngineAndStore() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val mainVol = activity.substringAfter("seekMicVol.setOnSeekBarChangeListener").substringBefore("seekEcho.setOnSeekBarChangeListener")
        val mainEcho = activity.substringAfter("seekEcho.setOnSeekBarChangeListener").substringBefore("speedChips.forEach")
        assertTrue(mainVol.contains("onMicVolumeChanged(progress)"))
        assertTrue(mainEcho.contains("onEchoStrengthChanged(progress)"))
        assertTrue("메인 바 리스너가 refreshSettingsDialog를 직접 부르는 분산 구조가 아니어야 합니다", !mainVol.contains("refreshSettingsDialog"))

        val vol = activity.substringAfter("private fun onMicVolumeChanged(").substringBefore("private fun onEchoStrengthChanged(")
        assertTrue(vol.contains("MicUiState.resolveVolume(store.micVolume, percent)"))
        assertTrue(vol.contains("store.micVolume = value"))
        assertTrue(vol.contains("applyMicParams()"))
        assertTrue(vol.contains("syncMicUi()"))

        val echo = activity.substringAfter("private fun onEchoStrengthChanged(").substringBefore("private fun hasPermission")
        assertTrue(echo.contains("MicUiState.resolveEcho(store.echoStrength, percent)"))
        assertTrue(echo.contains("store.echoStrength = value"))
        assertTrue(echo.contains("applyMicParams()"))
        assertTrue(echo.contains("syncMicUi()"))

        // 다이얼로그를 열 때 refreshSettingsDialog가 syncMicUi를 불러 슬라이더·수치를 현재 값으로 맞춘다.
        val refresh = activity.substringAfter("private fun refreshSettingsDialog()").substringBefore("private fun saveApiKeyFromDialog()")
        assertTrue(refresh.contains("syncMicUi()"))
    }

    @Test
    fun mainBarStillExposesMicControls() {
        val layout = read("src/main/res/layout/activity_main.xml")
        for (id in listOf("btnMicToggle", "seekMicVol", "tvMicVolVal", "seekEcho", "tvEchoVal", "btnMicTest")) {
            assertTrue("@+id/$id 없음", layout.contains("@+id/$id"))
        }
        val vol = layout.substringAfter("android:id=\"@+id/seekMicVol\"").substringBefore("/>")
        assertTrue(vol.contains("android:max=\"100\""))
        val echo = layout.substringAfter("android:id=\"@+id/seekEcho\"").substringBefore("/>")
        assertTrue(echo.contains("android:max=\"100\""))
    }
}
