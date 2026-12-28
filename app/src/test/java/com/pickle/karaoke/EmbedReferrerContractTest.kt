package com.pickle.karaoke

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * YouTube IFrame Player API 오류 153(Video player configuration error) 회귀 방지.
 *
 * 오류 153은 임베드 페이지가 HTTP Referer / origin을 제공하지 못할 때 발생한다.
 * - `player.html`은 `<head>`에 strict-origin-when-cross-origin referrer 정책과
 *   `YT.Player` playerVars의 `origin` · `widget_referrer`를 선언해야 한다.
 * - `MainActivity`는 `player.html`을 `file://`가 아닌 https 기준 주소의
 *   `loadDataWithBaseURL`로 로드해야 WebView가 Referer 헤더를 보낸다.
 */
class EmbedReferrerContractTest {

    private fun moduleFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("파일을 찾을 수 없습니다: $relative (cwd=${File("").absolutePath})")
    }

    private fun read(relative: String): String = moduleFile(relative).readText(Charsets.UTF_8)

    @Test
    fun playerHtmlDeclaresReferrerPolicyAndYoutubeOrigin() {
        val html = read("src/main/assets/player.html")
        val head = html.substringBefore("</head>")
        assertTrue(
            "<head>에 referrer 메타 태그가 있어야 합니다",
            head.contains("<meta name=\"referrer\" content=\"strict-origin-when-cross-origin\">")
        )
        assertTrue("playerVars origin 누락", html.contains("'origin': 'https://com.pickle.karaoke'"))
        assertTrue(
            "playerVars widget_referrer 누락",
            html.contains("'widget_referrer': 'https://com.pickle.karaoke'")
        )
        // referrer를 아예 지우는 정책이면 오류 153이 재발한다.
        assertFalse(html.contains("content=\"no-referrer\""))
    }

    @Test
    fun mainActivityLoadsPlayerWithHttpsBaseUrlInsteadOfFileUrl() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(
            "loadDataWithBaseURL(\"https://com.pickle.karaoke\", ...) 로드가 필요합니다",
            activity.contains("loadDataWithBaseURL(\"https://com.pickle.karaoke\"")
        )
        assertTrue(
            "assets에서 player.html을 UTF-8로 읽어야 합니다",
            activity.contains("assets.open(\"player.html\")") && activity.contains("Charsets.UTF_8")
        )
        assertFalse(
            "file:///android_asset/player.html 로드가 남아 있으면 Referer가 비어 오류 153이 재발합니다",
            activity.contains("loadUrl(\"file:///android_asset/player.html\")")
        )
        assertTrue(
            "shouldOverrideUrlLoading이 https://com.pickle.karaoke 기준 주소 이동을 막지 않아야 합니다",
            activity.contains("url.host == \"com.pickle.karaoke\"")
        )
        assertTrue(
            "YouTube iframe(서브프레임)은 차단하지 않아야 합니다",
            activity.contains("!request.isForMainFrame")
        )
    }
}
