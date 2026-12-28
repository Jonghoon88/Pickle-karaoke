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

    /**
     * `YouTube 로그인` 버튼으로 여는 Google 공식 로그인 주소.
     * 로그인 완료 후 YouTube 모바일 홈(`https://m.youtube.com`)으로 돌아온다.
     * 광고 차단·프리미엄 우회 없이 사용자 본인 Google 계정으로 공식 로그인만 진행한다.
     */
    const val LOGIN_URL =
        "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com"

    /** 플레이어 상단 배지에 표시하는 짧은 모드 문구. */
    const val WEB_MODE_BADGE_TEXT = "유튜브 웹 재생"
    const val EMBED_MODE_BADGE_TEXT = "YouTube"
    const val LOGIN_BADGE_TEXT = "YouTube 로그인"

    /** 사이드바 `YouTube 로그인` 버튼 문구. */
    const val LOGIN_BUTTON_TEXT = "YouTube 로그인"
    const val LOGIN_BUTTON_LOGGED_IN_TEXT = "YouTube 로그인됨 · 재로그인"

    /** WebView 기본 UA에는 `wv`가 들어가 YouTube 모바일 웹이 정상 재생 대신 차단 안내를 보여줄 수 있어, 일반 모바일 Chrome UA로 연다. */
    const val WEB_MODE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    /** 임베드 재생이 제한되는 YouTube IFrame 오류 코드(101 = 소유자 임베드 금지, 150 = 임베드 제한). */
    fun isEmbedRestrictionError(code: Int): Boolean =
        code == EMBED_BLOCKED_ERROR_101 || code == EMBED_BLOCKED_ERROR_150

    fun webWatchUrl(videoId: String): String = WEB_WATCH_URL_PREFIX + videoId.trim()

    fun modeBadgeText(webMode: Boolean): String =
        if (webMode) "● $WEB_MODE_BADGE_TEXT" else "▶ $EMBED_MODE_BADGE_TEXT"

    /** 로그인 화면일 때 플레이어 상단 배지 문구. */
    fun loginBadgeText(): String = "● $LOGIN_BADGE_TEXT"

    /** 사이드바 `YouTube 로그인` 버튼 문구. 로그인 쿠키가 확인되면 `로그인됨`을 함께 표시한다. */
    fun loginButtonText(loggedIn: Boolean): String =
        if (loggedIn) "●  $LOGIN_BUTTON_LOGGED_IN_TEXT" else "●  $LOGIN_BUTTON_TEXT"

    /**
     * `CookieManager.getCookie(...)` 결과에 YouTube 로그인 쿠키가 있는지 판별한다.
     * Google 계정 로그인 후 YouTube 도메인에 생기는 인증 쿠키(SAPISID / LOGIN_INFO / SID)를 기준으로 한다.
     */
    fun hasYouTubeLoginCookie(cookieHeader: String?): Boolean {
        if (cookieHeader.isNullOrBlank()) return false
        val names = cookieHeader.split(';').map { it.trim().substringBefore('=').trim() }
        return names.any {
            it == "SAPISID" || it == "LOGIN_INFO" || it == "SID" || it == "__Secure-3PSID" || it == "HSID"
        }
    }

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
            h == "google.co.kr" || h.endsWith(".google.co.kr") ||
            h == "googleusercontent.com" || h.endsWith(".googleusercontent.com") ||
            h == "gstatic.com" || h.endsWith(".gstatic.com") ||
            h == "googleapis.com" || h.endsWith(".googleapis.com") ||
            h == "ggpht.com" || h.endsWith(".ggpht.com")
    }

    /** 웹 재생 모드에서 main frame 이동을 WebView에 맡길지 여부. */
    fun isAllowedWebPlaybackUrl(scheme: String, host: String): Boolean {
        val s = scheme.trim().lowercase(Locale.US)
        if (s != "https" && s != "http") return false
        return isWebPlaybackHost(host)
    }
}
