package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v1.0.4 YouTube 로그인 화면·키보드 입력 수정 계약 테스트.
 * - 터치 키보드가 올라와도 로그인 페이지가 잘리지 않도록 로그인 모드에서 주변 크롬을 숨긴다.
 * - 로그인 모드를 나가면 이전 상태(사이드바 접힘·화면 크게 보기)를 그대로 복원한다.
 * - WebView가 터치로 포커스를 받고 `requestFocus`로 키보드 입력을 받을 수 있게 한다.
 */
class LoginLayoutTest {

    private fun moduleFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("파일을 찾을 수 없습니다: $relative (cwd=${File("").absolutePath})")
    }

    private fun read(relative: String): String = moduleFile(relative).readText(Charsets.UTF_8)

    // ---------------------------------------------------------- 순수 레이아웃 정책
    @Test
    fun loginModeHidesSidebarAndRightPanel() {
        assertFalse(LoginLayout.sidebarVisible(loginMode = true, expandedPlayer = false))
        assertFalse(LoginLayout.rightPanelVisible(loginMode = true, expandedPlayer = false))
        // 로그인이 아니면 화면 크게 보기 여부를 그대로 따른다.
        assertTrue(LoginLayout.sidebarVisible(loginMode = false, expandedPlayer = false))
        assertTrue(LoginLayout.rightPanelVisible(loginMode = false, expandedPlayer = false))
        assertFalse(LoginLayout.sidebarVisible(loginMode = false, expandedPlayer = true))
        assertFalse(LoginLayout.rightPanelVisible(loginMode = false, expandedPlayer = true))
    }

    @Test
    fun loginModeHidesBottomControlsAndNonEssentialChrome() {
        assertFalse(LoginLayout.dockVisible(loginMode = true))
        assertFalse(LoginLayout.nextBarVisible(loginMode = true))
        assertFalse(LoginLayout.progressVisible(loginMode = true))
        assertFalse(LoginLayout.expandButtonVisible(loginMode = true))
        assertFalse(LoginLayout.songTagBadgeVisible(loginMode = true))

        // 로그인 모드를 나가면 모두 다시 보인다(이전 상태 복원).
        assertTrue(LoginLayout.dockVisible(loginMode = false))
        assertTrue(LoginLayout.nextBarVisible(loginMode = false))
        assertTrue(LoginLayout.progressVisible(loginMode = false))
        assertTrue(LoginLayout.expandButtonVisible(loginMode = false))
        assertTrue(LoginLayout.songTagBadgeVisible(loginMode = false))
    }

    @Test
    fun loginModeTightensPaddingsAndRestoresDefaults() {
        assertTrue(LoginLayout.centerHorizontalPaddingDp(true) < LoginLayout.centerHorizontalPaddingDp(false))
        assertTrue(LoginLayout.centerVerticalPaddingDp(true) < LoginLayout.centerVerticalPaddingDp(false))
        assertTrue(LoginLayout.playerCardTopMarginDp(true) < LoginLayout.playerCardTopMarginDp(false))
        assertTrue(LoginLayout.webPlayerMarginDp(true) < LoginLayout.webPlayerMarginDp(false))

        assertEquals(14, LoginLayout.centerHorizontalPaddingDp(false))
        assertEquals(12, LoginLayout.centerVerticalPaddingDp(false))
        assertEquals(10, LoginLayout.playerCardTopMarginDp(false))
        assertEquals(4, LoginLayout.webPlayerMarginDp(false))
        assertEquals(4, LoginLayout.centerHorizontalPaddingDp(true))
        assertEquals(4, LoginLayout.centerVerticalPaddingDp(true))
        assertEquals(4, LoginLayout.playerCardTopMarginDp(true))
        assertEquals(0, LoginLayout.webPlayerMarginDp(true))
    }

    // ---------------------------------------------------------- 레이아웃 XML 계약
    @Test
    fun webViewIsFocusableAndFocusableInTouchModeInLayout() {
        val layout = read("src/main/res/layout/activity_main.xml")
        val webBlock = layout.substringAfter("android:id=\"@+id/webPlayer\"").substringBefore("/>")
        assertTrue("webPlayer에 focusable=true가 필요합니다", webBlock.contains("android:focusable=\"true\""))
        assertTrue(
            "webPlayer에 focusableInTouchMode=true가 필요합니다",
            webBlock.contains("android:focusableInTouchMode=\"true\"")
        )
        assertTrue("진행 바 컨테이너에 id가 필요합니다", layout.contains("android:id=\"@+id/playerProgress\""))
    }

    @Test
    fun manifestKeepsAdjustResizeForSoftKeyboard() {
        val manifest = read("src/main/AndroidManifest.xml")
        assertTrue(manifest.contains("android:windowSoftInputMode=\"adjustResize\""))
    }

    // ---------------------------------------------------------- MainActivity 계약
    @Test
    fun setupWebViewRequestsFocusOnTouchAndReturnsFalse() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val setup = activity.substringAfter("private fun setupWebView()").substringBefore("private fun loadEmbedPlayer()")
        assertTrue(setup.contains("webPlayer.isFocusable = true"))
        assertTrue(setup.contains("webPlayer.isFocusableInTouchMode = true"))
        assertTrue(setup.contains("webPlayer.setOnTouchListener"))
        assertTrue(setup.contains("MotionEvent.ACTION_DOWN"))
        assertTrue(setup.contains("MotionEvent.ACTION_UP"))
        assertTrue(setup.contains("if (!v.hasFocus()) v.requestFocus()"))
        // false 반환으로 WebView가 터치 이벤트를 정상 수신해야 한다.
        val touchBlock = setup.substringAfter("webPlayer.setOnTouchListener").substringBefore("webPlayer.webChromeClient")
        assertTrue(touchBlock.trimEnd().endsWith("false\n        }"))
    }

    @Test
    fun openYouTubeLoginMovesFocusIntoWebView() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val fn = activity.substringAfter("private fun openYouTubeLogin()").substringBefore("private fun flushCookies()")
        assertTrue(fn.contains("webPlayer.loadUrl(WebPlayback.LOGIN_URL)"))
        assertTrue("로그인 화면을 열 때 WebView로 포커스를 옮겨야 합니다", fn.contains("webPlayer.requestFocus(View.FOCUS_DOWN)"))
    }

    @Test
    fun mainActivityAppliesAndRestoresLoginLayout() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("private fun applyChromeLayout()"))
        assertTrue(
            "로그인 모드 전환 시 레이아웃을 적용해야 합니다",
            activity.contains("applyChromeLayout()\n    }")
        )
        val fn = activity.substringAfter("private fun applyChromeLayout()").substringBefore("private fun showPage(")
        for (token in listOf(
            "TheaterLayout.sidebarVisible(login, expanded)",
            "TheaterLayout.rightPanelVisible(login, expanded)",
            "TheaterLayout.topHeaderVisible(login, expanded)",
            "TheaterLayout.dockVisible(login, expanded)",
            "TheaterLayout.nextBarVisible(login, expanded)",
            "TheaterLayout.progressVisible(login, expanded)",
            "TheaterLayout.expandButtonVisible(login, expanded)",
            "TheaterLayout.floatingRestoreVisible(login, expanded)",
            "TheaterLayout.centerHorizontalPaddingDp(login, expanded)",
            "TheaterLayout.centerVerticalPaddingDp(login, expanded)",
            "TheaterLayout.playerCardTopMarginDp(login, expanded)",
            "TheaterLayout.webPlayerMarginDp(login, expanded)",
        )) {
            assertTrue("applyChromeLayout에 누락: $token", fn.contains(token))
        }
        val expanded = activity.substringAfter("private fun applyExpandedPlayer()").substringBefore("private fun applyChromeLayout()")
        assertTrue(expanded.contains("applyChromeLayout()"))
    }

    @Test
    fun loginModeStillKeepsSwitchEmbedButtonAndLoginBadge() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("btnSwitchEmbed.visibility = View.VISIBLE"))
        assertTrue(activity.contains("WebPlayback.loginBadgeText()"))
        // 로그인 모드에서도 WebView 로그인 쿠키 영구 저장은 그대로 유지한다.
        assertTrue(activity.contains("setAcceptThirdPartyCookies(webPlayer, true)"))
        assertTrue(activity.contains("CookieManager.getInstance().flush()"))
    }
}
