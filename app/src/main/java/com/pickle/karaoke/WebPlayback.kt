package com.pickle.karaoke

import java.util.Locale

/**
 * YouTube 임베드 재생 제한(오류 101/150) 시 앱 내 플레이어 WebView를
 * 일반 YouTube 모바일 웹 페이지(`https://m.youtube.com/watch?v=<videoId>`)로
 * 자동 전환하기 위한 순수 정책.
 *
 * - 광고 차단·유료(프리미엄) 우회 코드는 포함하지 않는다.
 * - YouTube 공식 모바일 웹 페이지를 그대로 여는 것만 한다.
 */
object WebPlayback {
    const val EMBED_BLOCKED_ERROR_101 = 101
    const val EMBED_BLOCKED_ERROR_150 = 150

    /** 임베드 제한 시 자동 전환하는 일반 YouTube 모바일 웹 주소. */
    const val WEB_WATCH_URL_PREFIX = "https://m.youtube.com/watch?v="

    /** 플레이어 상단 배지에 표시하는 짧은 모드 문구. */
    const val WEB_MODE_BADGE_TEXT = "유튜브 웹 재생"
    const val EMBED_MODE_BADGE_TEXT = "YouTube"

    /** WebView 기본 UA에는 `wv`가 들어가 YouTube 모바일 웹이 정상 재생 대신 차단 안내를 보여줄 수 있어, 일반 모바일 Chrome UA로 연다. */
    const val WEB_MODE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    /** 임베드 재생이 제한되는 YouTube IFrame 오류 코드(101 = 소유자 임베드 금지, 150 = 임베드 제한). */
    fun isEmbedRestrictionError(code: Int): Boolean =
        code == EMBED_BLOCKED_ERROR_101 || code == EMBED_BLOCKED_ERROR_150

    fun webWatchUrl(videoId: String): String = WEB_WATCH_URL_PREFIX + videoId.trim()

    fun modeBadgeText(webMode: Boolean): String =
        if (webMode) "● $WEB_MODE_BADGE_TEXT" else "▶ $EMBED_MODE_BADGE_TEXT"

    /**
     * 외부 앱 실행 인텐트(`intent://`, `vnd.youtube://`, `market://` 등)나 http(s)가 아닌 스킴은 막는다.
     * 웹 재생 모드에서 앱 밖으로 튀지 않고 WebView 안에 머물게 하기 위함이다.
     */
    fun isBlockedExternalIntent(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        if (lower.startsWith("intent:")) return true
        if (lower.startsWith("vnd.youtube:")) return true
        if (lower.startsWith("market:")) return true
        if (lower.startsWith("youtube:")) return true
        return !(lower.startsWith("https://") || lower.startsWith("http://"))
    }

    /** 웹 재생 모드에서 WebView 안 이동을 허용할 호스트: YouTube 재생·로그인·동영상 CDN 등 정상 재생에 필요한 곳. */
    fun isWebPlaybackHost(host: String): Boolean {
        val h = host.trim().lowercase(Locale.US).removeSuffix(".")
        if (h.isEmpty()) return false
        return h == "youtube.com" || h.endsWith(".youtube.com") ||
            h == "googlevideo.com" || h.endsWith(".googlevideo.com") ||
            h == "youtube-nocookie.com" || h.endsWith(".youtube-nocookie.com") ||
            h == "ytimg.com" || h.endsWith(".ytimg.com") ||
            h == "google.com" || h.endsWith(".google.com") ||
            h == "googleusercontent.com" || h.endsWith(".googleusercontent.com") ||
            h == "gstatic.com" || h.endsWith(".gstatic.com")
    }

    /** 웹 재생 모드에서 main frame 이동을 WebView에 맡길지 여부. */
    fun isAllowedWebPlaybackUrl(scheme: String, host: String): Boolean {
        val s = scheme.trim().lowercase(Locale.US)
        if (s != "https" && s != "http") return false
        return isWebPlaybackHost(host)
    }
}
