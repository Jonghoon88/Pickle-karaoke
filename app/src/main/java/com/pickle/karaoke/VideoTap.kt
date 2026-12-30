package com.pickle.karaoke

/**
 * v1.0.10 영상 화면 한 번 탭 → 일시정지 / 다시 한 번 탭 → 재생 토글 정책(순수 Kotlin).
 *
 * player.html의 투명 탭 레이어가 YouTube iframe 위에서 단일 탭을 받아
 * `AndroidBridge.onPlayerTap()`으로 알려 오면 MainActivity가 이 정책으로 토글 여부와
 * 중앙 시각 피드백 문구를 정한다.
 */
object VideoTap {
    /** 토글 직후 중앙 반투명 피드백을 보여 주는 시간(ms). */
    const val FEEDBACK_MS = 600L
    const val RESUME_TEXT = "▶ 재생"
    const val PAUSE_TEXT = "⏸ 일시정지"

    /** 탭 직후 상태: 방금 재생 중이었다면 일시정지됐으므로 일시정지 아이콘, 아니면 재생 아이콘. */
    fun feedbackText(pausedNow: Boolean): String = if (pausedNow) PAUSE_TEXT else RESUME_TEXT

    /**
     * 지금 탭을 재생/일시정지 토글로 처리해도 되는지.
     * 곡이 없거나 플레이어가 아직 준비되지 않았거나, 웹 재생·로그인·오류 오버레이·외부 재생 모드면 무시한다.
     */
    fun shouldToggle(
        hasSong: Boolean,
        playerReady: Boolean,
        webMode: Boolean,
        loginMode: Boolean,
        errorVisible: Boolean,
        externalMode: Boolean,
    ): Boolean = hasSong && playerReady && !webMode && !loginMode && !errorVisible && !externalMode
}
