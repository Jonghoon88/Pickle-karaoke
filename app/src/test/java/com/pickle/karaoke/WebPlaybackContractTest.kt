package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 임베드 재생 제한(YouTube IFrame 오류 101/150) 시 일반 YouTube 모바일 웹 페이지로
 * 자동 전환하는 정책 계약 테스트.
 * - 광고 차단·프리미엄 우회·주행 제한 우회는 넣지 않는다.
 */
class WebPlaybackContractTest {

    @Test
    fun errorCodes101And150AreEmbedRestrictionErrors() {
        assertTrue(WebPlayback.isEmbedRestrictionError(101))
        assertTrue(WebPlayback.isEmbedRestrictionError(150))
        assertFalse(WebPlayback.isEmbedRestrictionError(100))
        assertFalse(WebPlayback.isEmbedRestrictionError(153))
        assertFalse(WebPlayback.isEmbedRestrictionError(2))
        assertFalse(WebPlayback.isEmbedRestrictionError(5))
    }

    @Test
    fun webWatchUrlUsesOfficialYoutubeMobileWatchPage() {
        assertEquals("https://m.youtube.com/watch?v=dQw4w9WgXcQ", WebPlayback.webWatchUrl("dQw4w9WgXcQ"))
        assertEquals("https://m.youtube.com/watch?v=abc123", WebPlayback.webWatchUrl("  abc123  "))
        assertTrue(WebPlayback.webWatchUrl("x").startsWith("https://m.youtube.com/watch?v="))
    }

    @Test
    fun badgeTextShowsWebModeShortly() {
        assertEquals("● 유튜브 웹 재생", WebPlayback.modeBadgeText(webMode = true))
        assertEquals("▶ YouTube", WebPlayback.modeBadgeText(webMode = false))
        assertEquals("유튜브 웹 재생", WebPlayback.WEB_MODE_BADGE_TEXT)
    }

    @Test
    fun externalAppIntentsAreBlockedInWebMode() {
        assertTrue(WebPlayback.isBlockedExternalIntent("intent://www.youtube.com/watch?v=abc#Intent;package=com.google.android.youtube;end"))
        assertTrue(WebPlayback.isBlockedExternalIntent("vnd.youtube://www.youtube.com/watch?v=abc"))
        assertTrue(WebPlayback.isBlockedExternalIntent("vnd.youtube:abc"))
        assertTrue(WebPlayback.isBlockedExternalIntent("market://details?id=com.google.android.youtube"))
        assertTrue(WebPlayback.isBlockedExternalIntent("youtube://watch?v=abc"))
        assertTrue(WebPlayback.isBlockedExternalIntent("file:///android_asset/player.html"))
        assertFalse(WebPlayback.isBlockedExternalIntent("https://m.youtube.com/watch?v=abc"))
        assertFalse(WebPlayback.isBlockedExternalIntent("https://www.youtube.com/watch?v=abc"))
    }

    @Test
    fun youtubeAndPlaybackHostsAreAllowedButOtherHostsAreNot() {
        assertTrue(WebPlayback.isAllowedWebPlaybackUrl("https", "m.youtube.com"))
        assertTrue(WebPlayback.isAllowedWebPlaybackUrl("https", "www.youtube.com"))
        assertTrue(WebPlayback.isAllowedWebPlaybackUrl("https", "youtube.com"))
        assertTrue(WebPlayback.isAllowedWebPlaybackUrl("https", "rr1---sn.googlevideo.com"))
        assertTrue(WebPlayback.isAllowedWebPlaybackUrl("https", "i.ytimg.com"))
        assertTrue(WebPlayback.isAllowedWebPlaybackUrl("https", "accounts.google.com"))
        assertFalse(WebPlayback.isAllowedWebPlaybackUrl("https", "example.com"))
        assertFalse(WebPlayback.isAllowedWebPlaybackUrl("https", "notyoutube.com"))
        assertFalse(WebPlayback.isAllowedWebPlaybackUrl("intent", "www.youtube.com"))
        assertFalse(WebPlayback.isAllowedWebPlaybackUrl("javascript", "m.youtube.com"))
        assertFalse(WebPlayback.isAllowedWebPlaybackUrl("https", ""))
    }

    @Test
    fun webModeUserAgentIsPlainMobileChromeWithoutWebViewMarker() {
        assertTrue(WebPlayback.WEB_MODE_USER_AGENT.contains("Mobile"))
        assertTrue(WebPlayback.WEB_MODE_USER_AGENT.contains("Chrome/"))
        assertFalse(WebPlayback.WEB_MODE_USER_AGENT.contains("wv"))
    }
}
