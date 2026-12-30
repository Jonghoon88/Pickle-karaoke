package com.pickle.karaoke

/**
 * v1.0.10 마이크 상태·슬라이더 단일 동기화 정책(순수 Kotlin — Android 의존성 없음).
 *
 * 단일 진실 소스(single source of truth)
 * - 실행 여부: [MicEchoEngine.isRunning] (엔진이 실제로 돌고 있는지)
 * - 볼륨·에코 설정값: [KaraokeStore.micVolume] · [KaraokeStore.echoStrength]
 *
 * 메인 하단 컨트롤 바의 `마이크 켜짐/꺼짐` 버튼(초록 불)·`마이크 테스트` 버튼·
 * `마이크 볼륨`/`에코 강도` 슬라이더와 수치, 그리고 `설정 · 마이크` 다이얼로그의
 * 상태 문구·테스트 버튼·슬라이더와 수치는 모두 이 스냅샷 하나에서만 파생시킨다.
 * 어느 화면에서 바꾸든 즉시 같은 캐노니컬 값으로 양쪽이 함께 맞춰진다.
 */
data class MicUiSnapshot(
    val running: Boolean,
    val volumePercent: Int,
    val echoPercent: Int,
) {
    /** 메인 컨트롤 바 `마이크 켜짐/꺼짐` 버튼 문구와 활성(초록) 불. */
    val toggleText: String get() = MicUiState.toggleLabel(running)
    val toggleActive: Boolean get() = running

    /** 메인 컨트롤 바 `마이크 테스트`/`테스트 중지` 버튼 문구. */
    val testButtonText: String get() = MicUiState.testButtonLabel(running)

    /** `설정 · 마이크` 다이얼로그 `마이크 테스트 시작/중지` 버튼 문구. */
    val dialogTestButtonText: String get() = MicUiState.dialogTestButtonLabel(running)

    val volumeLabel: String get() = MicUiState.percentLabel(volumePercent)
    val echoLabel: String get() = MicUiState.percentLabel(echoPercent)

    fun dialogStateText(inputName: String, sampleRate: Int): String =
        MicUiState.dialogStateText(running, inputName, sampleRate, volumePercent, echoPercent)

    /** 슬라이더 진행값을 캐노니컬 값으로 맞춰야 하는지(무한 콜백 없이 필요한 만큼만 갱신). */
    fun needsVolumeSeekSync(currentProgress: Int): Boolean = currentProgress != volumePercent
    fun needsEchoSeekSync(currentProgress: Int): Boolean = currentProgress != echoPercent
}

object MicUiState {
    const val TOGGLE_ON_TEXT = "● 마이크 켜짐"
    const val TOGGLE_OFF_TEXT = "● 마이크 꺼짐"
    const val TEST_IDLE_TEXT = "마이크 테스트"
    const val TEST_RUNNING_TEXT = "테스트 중지"
    const val DIALOG_TEST_IDLE_TEXT = "마이크 테스트 시작"
    const val DIALOG_TEST_RUNNING_TEXT = "마이크 테스트 중지"
    const val DIALOG_STATE_STOPPED_TEXT = "마이크 엔진: 중지됨"

    fun snapshot(running: Boolean, volumePercent: Int, echoPercent: Int): MicUiSnapshot =
        MicUiSnapshot(
            running = running,
            volumePercent = clampPercent(volumePercent),
            echoPercent = clampPercent(echoPercent),
        )

    fun clampPercent(percent: Int): Int = percent.coerceIn(0, 100)

    fun percentLabel(percent: Int): String = "${clampPercent(percent)}%"

    fun toggleLabel(running: Boolean): String =
        if (running) TOGGLE_ON_TEXT else TOGGLE_OFF_TEXT

    fun testButtonLabel(running: Boolean): String =
        if (running) TEST_RUNNING_TEXT else TEST_IDLE_TEXT

    fun dialogTestButtonLabel(running: Boolean): String =
        if (running) DIALOG_TEST_RUNNING_TEXT else DIALOG_TEST_IDLE_TEXT

    fun dialogStateText(
        running: Boolean,
        inputName: String,
        sampleRate: Int,
        volumePercent: Int,
        echoPercent: Int,
    ): String = if (running) {
        "마이크 엔진: 작동 중 · $inputName · ${sampleRate}Hz · 마이크 ${clampPercent(volumePercent)}% · 에코 ${clampPercent(echoPercent)}%"
    } else {
        DIALOG_STATE_STOPPED_TEXT
    }

    /**
     * 슬라이더 이동(0..100)을 저장 · 엔진에 넣을 캐노니컬 볼륨 값으로 확정한다.
     * 메인 바 슬라이더와 `설정 · 마이크` 슬라이더가 같은 함수를 쓴다.
     */
    fun resolveVolume(previous: Int, requested: Int): Int =
        if (requested == previous) previous else clampPercent(requested)

    fun resolveEcho(previous: Int, requested: Int): Int =
        if (requested == previous) previous else clampPercent(requested)
}
