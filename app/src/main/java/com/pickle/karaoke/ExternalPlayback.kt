package com.pickle.karaoke

/**
 * 공식 YouTube 앱·기본 브라우저로 곡을 앱 밖에서 재생하기 위한 순수 정책/모델.
 *
 * - 공식 Google YouTube 앱 패키지(`com.google.android.youtube`)에만 명시적으로 인텐트를 보내고,
 *   설치되어 있지 않으면 표준 `ACTION_VIEW` + `CATEGORY_BROWSABLE`(`https://www.youtube.com/watch?v=...`)로
 *   기본 브라우저에서 연다.
 * - 앱 안 WebView 로그인 세션을 밖으로 옮기거나, 광고를 차단하거나, YouTube 정책을 우회하는 기능은 없다.
 *   로그인 상태는 공식 YouTube 앱·브라우저 자체의 계정으로 유지된다.
 */
object ExternalPlayback {
    /** 공식 Google YouTube 앱 패키지. */
    const val OFFICIAL_YOUTUBE_PACKAGE = "com.google.android.youtube"

    /** 표준 YouTube 시청 URL 접두사. */
    const val WATCH_URL_PREFIX = "https://www.youtube.com/watch?v="

    /** 기본 브라우저 앱을 식별하기 위한 일반 https 주소(공식 YouTube 앱은 이 주소를 처리하지 않는다). */
    const val BROWSER_PROBE_URL = "https://example.com"

    /** SharedPreferences 저장 키. */
    const val PREFS_KEY_PLAYBACK_MODE = "playback_mode"

    /** 영상 ID 길이 허용 범위(일반 YouTube ID는 11자, 일부 변형을 넉넉히 허용). */
    const val MIN_VIDEO_ID_LENGTH = 6
    const val MAX_VIDEO_ID_LENGTH = 20

    /** 외부 열기 실패·안내 토스트 문구. */
    const val YOUTUBE_APP_FALLBACK_TOAST = "공식 YouTube 앱이 설치되어 있지 않아 기본 브라우저로 엽니다"
    const val NO_EXTERNAL_APP_TOAST = "열 수 있는 브라우저나 YouTube 앱이 없습니다"
    const val INVALID_VIDEO_TOAST = "재생할 수 없는 영상 주소입니다"
    const val NO_SONG_TOAST = "먼저 곡을 선택하세요"

    /** 플레이어 상단 빠른 열기 버튼 문구. */
    const val QUICK_YOUTUBE_APP_TEXT = "YouTube 앱"
    const val QUICK_BROWSER_TEXT = "브라우저"

    /** 설정 다이얼로그·재생 방식 다이얼로그에 표시하는 Google WebView 로그인 제한 안내. */
    const val WEBVIEW_LOGIN_NOTICE =
        "Google은 앱 안 WebView에서의 YouTube 로그인을 차단합니다(\"로그인할 수 없음\"). " +
            "로그인 상태로 광고 없이 보려면 공식 YouTube 앱 또는 기본 브라우저를 고르세요. " +
            "앱 밖에서 재생해도 예약·즐겨찾기·최근 부른 곡은 이 앱에 그대로 기록됩니다."

    /**
     * 기본 재생 방식.
     * - [IN_APP]: 기존처럼 앱 안 플레이어(YouTube 임베드, 막히면 모바일 웹)에서 재생
     * - [YOUTUBE_APP]: 공식 YouTube 앱으로 열기(없으면 기본 브라우저로 대체)
     * - [BROWSER]: 기본 브라우저로 열기
     */
    enum class PlaybackMode(val label: String, val shortLabel: String) {
        IN_APP("앱 내 플레이어", "앱 내"),
        YOUTUBE_APP("공식 YouTube 앱", "YouTube 앱"),
        BROWSER("기본 브라우저", "브라우저"),
    }

    /** 저장된 값이 없을 때의 기본 모드 — 기존 동작(앱 내 플레이어)을 그대로 유지한다. */
    val DEFAULT_MODE: PlaybackMode = PlaybackMode.IN_APP

    /** SharedPreferences에 저장할 문자열. */
    fun encodeMode(mode: PlaybackMode): String = mode.name

    /** 저장된 문자열을 [PlaybackMode]로 복원한다. 비었거나 알 수 없는 값이면 [DEFAULT_MODE]. */
    fun parseMode(raw: String?): PlaybackMode {
        val value = raw?.trim().orEmpty()
        return PlaybackMode.entries.firstOrNull { it.name == value } ?: DEFAULT_MODE
    }

    /** 기본 재생 방식이 앱 밖(공식 YouTube 앱·기본 브라우저)인지 여부. */
    fun shouldOpenExternal(mode: PlaybackMode): Boolean = mode != PlaybackMode.IN_APP

    /**
     * 영상 ID 검증·정리. 앞뒤 공백을 제거하고 `[A-Za-z0-9_-]` 6~20자만 허용한다.
     * 빈 값, 공백·구분자·경로·쿼리 문자가 섞인 값은 null.
     */
    fun sanitizeVideoId(raw: String?): String? {
        val id = raw?.trim().orEmpty()
        if (id.length !in MIN_VIDEO_ID_LENGTH..MAX_VIDEO_ID_LENGTH) return null
        val safe = id.all {
            it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-'
        }
        return if (safe) id else null
    }

    fun isValidVideoId(videoId: String?): Boolean = sanitizeVideoId(videoId) != null

    /**
     * 표준 YouTube 시청 주소 `https://www.youtube.com/watch?v=<videoId>`.
     * 유효하지 않은 영상 ID면 빈 문자열을 돌려준다(호출부에서 인텐트를 열지 않는다).
     */
    fun watchUrl(videoId: String): String {
        val id = sanitizeVideoId(videoId) ?: return ""
        return WATCH_URL_PREFIX + id
    }

    /** 플레이어 상단 모드 배지 문구. */
    fun badgeText(mode: PlaybackMode): String = when (mode) {
        PlaybackMode.IN_APP -> "▶ YouTube"
        PlaybackMode.YOUTUBE_APP -> "▶ YouTube 앱"
        PlaybackMode.BROWSER -> "▶ 기본 브라우저"
    }

    /** 사이드바 `재생 방식 · 외부 열기` 버튼 문구(현재 기본 모드 표시). */
    fun sidebarButtonText(mode: PlaybackMode): String = "●  재생 방식 · ${mode.shortLabel}"

    /** 외부 재생으로 곡을 열었을 때 '지금 재생 중' 영역 문구. */
    fun nowPlayingTag(mode: PlaybackMode, channel: String): String =
        "● ${mode.label}에서 재생 중" + if (channel.isNotBlank()) " · $channel" else ""

    /** 외부 재생 모드에서 재생/일시정지 버튼 문구. */
    fun playButtonText(mode: PlaybackMode, hasSong: Boolean, inAppPlaying: Boolean): String = when {
        !hasSong -> "재생"
        shouldOpenExternal(mode) -> "외부에서 다시 열기"
        inAppPlaying -> "일시정지"
        else -> "재생"
    }
}
