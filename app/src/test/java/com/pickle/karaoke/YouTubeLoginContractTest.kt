package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v1.0.3 YouTube 로그인·쿠키 유지 계약 테스트.
 * - 사용자가 본인 Google 계정(YouTube Premium)으로 공식 로그인할 수 있게 한다.
 * - 광고 차단·프리미엄 우회·주행 제한 우회 코드는 넣지 않는다.
 */
class YouTubeLoginContractTest {

    private fun moduleFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("파일을 찾을 수 없습니다: $relative (cwd=${File("").absolutePath})")
    }

    private fun read(relative: String): String = moduleFile(relative).readText(Charsets.UTF_8)

    private fun occurrences(text: String, needle: String): Int {
        var count = 0
        var idx = text.indexOf(needle)
        while (idx >= 0) {
            count++
            idx = text.indexOf(needle, idx + needle.length)
        }
        return count
    }

    // ---------------------------------------------------------- 로그인 버튼 (레이아웃/문구)
    @Test
    fun youTubeLoginButtonExistsInSidebarAboveUpdateButton() {
        val layout = read("src/main/res/layout/activity_main.xml")
        assertEquals(1, occurrences(layout, "android:id=\"@+id/btnYouTubeLogin\""))
        val sidebarStart = layout.indexOf("android:id=\"@+id/sidebar\"")
        val centerStart = layout.indexOf("android:id=\"@+id/centerColumn\"")
        val loginPos = layout.indexOf("android:id=\"@+id/btnYouTubeLogin\"")
        val updatePos = layout.indexOf("android:id=\"@+id/btnUpdate\"")
        assertTrue("btnYouTubeLogin은 사이드바 안에 있어야 합니다", sidebarStart in 0 until loginPos)
        assertTrue("btnYouTubeLogin은 중앙 컬럼보다 앞(사이드바)에 있어야 합니다", loginPos < centerStart)
        assertTrue("btnYouTubeLogin은 btnUpdate 위에 있어야 합니다", loginPos < updatePos)
        val loginBlock = layout.substringAfter("android:id=\"@+id/btnYouTubeLogin\"").substringBefore("/>")
        assertTrue("사이드바 버튼과 같은 높이 디자인(40dp)", loginBlock.contains("android:layout_height=\"40dp\""))
        assertTrue(loginBlock.contains("android:clickable=\"true\""))
        assertTrue(loginBlock.contains("@string/btn_youtube_login"))
    }

    @Test
    fun stringsIncludeYouTubeLoginLabels() {
        val strings = read("src/main/res/values/strings.xml")
        assertTrue(strings.contains("YouTube 로그인"))
        assertTrue(strings.contains("Google 계정으로 로그인하세요"))
        assertTrue(strings.contains("업데이트 확인 (v1.0.4)"))
    }

    // ---------------------------------------------------------- 버튼 동작 (MainActivity)
    @Test
    fun mainActivityWiresYouTubeLoginButtonToSameWebPlayerInWebMode() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("btnYouTubeLogin = findViewById(R.id.btnYouTubeLogin)"))
        assertTrue(activity.contains("btnYouTubeLogin.setOnClickListener { openYouTubeLogin() }"))
        assertTrue("같은 webPlayer로 로그인 주소를 열어야 합니다", activity.contains("webPlayer.loadUrl(WebPlayback.LOGIN_URL)"))
        assertTrue("로그인 화면은 webMode = true로 열어야 합니다", activity.contains("private fun openYouTubeLogin()"))
        val fn = activity.substringAfter("private fun openYouTubeLogin()").substringBefore("private fun flushCookies()")
        assertTrue(fn.contains("webMode = true"))
        assertTrue(fn.contains("WebPlayback.WEB_MODE_USER_AGENT"))
        assertTrue(fn.contains("webPlayer.loadUrl(WebPlayback.LOGIN_URL)"))
        assertTrue("로그인 화면에서도 반주 플레이어 전환 버튼이 보여야 합니다", activity.contains("btnSwitchEmbed.visibility = View.VISIBLE"))
        assertTrue(activity.contains("loginMode"))
    }

    // ---------------------------------------------------------- 쿠키 영구 저장
    @Test
    fun webViewEnablesCookieManagerAndThirdPartyCookies() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("import android.webkit.CookieManager"))
        assertTrue(activity.contains("CookieManager.getInstance()"))
        assertTrue(activity.contains("setAcceptCookie(true)"))
        assertTrue("YouTube 로그인 쿠키를 쓰려면 서드파티 쿠키 허용이 필요합니다", activity.contains("setAcceptThirdPartyCookies(webPlayer, true)"))
    }

    @Test
    fun cookiesAreFlushedInOnPauseOnStopAndOnPageFinished() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue("flush() 호출이 있어야 합니다", activity.contains(".flush()"))
        val onPause = activity.substringAfter("override fun onPause()").substringBefore("override fun onStop()")
        assertTrue("onPause에서 쿠키를 flush해야 합니다", onPause.contains("flushCookies()"))
        val onStop = activity.substringAfter("override fun onStop()").substringBefore("override fun onDestroy()")
        assertTrue("onStop에서 쿠키를 flush해야 합니다", onStop.contains("flushCookies()"))
        val onPageFinished = activity.substringAfter("override fun onPageFinished(").substringBefore("private fun loadEmbedPlayer")
        assertTrue("onPageFinished에서 쿠키를 flush해야 합니다", onPageFinished.contains("flushCookies()"))
        val flushFn = activity.substringAfter("private fun flushCookies()").substringBefore("private fun refreshYouTubeLoginUi()")
        assertTrue(flushFn.contains("CookieManager.getInstance().flush()"))
    }

    // ---------------------------------------------------------- 로그인 정책 (WebPlayback)
    @Test
    fun loginUrlUsesOfficialGoogleServiceLoginForYouTube() {
        assertTrue(WebPlayback.LOGIN_URL.startsWith("https://accounts.google.com/ServiceLogin?"))
        assertTrue(WebPlayback.LOGIN_URL.contains("service=youtube"))
        assertTrue(WebPlayback.LOGIN_URL.contains("continue=https%3A%2F%2Fm.youtube.com"))
        assertTrue(WebPlayback.isAllowedWebPlaybackUrl("https", "accounts.google.com"))
    }

    @Test
    fun googleAuthAndKoreanGoogleHostsAreAllowedButOthersAreNot() {
        for (host in listOf(
            "accounts.google.com",
            "myaccount.google.com",
            "m.youtube.com",
            "accounts.youtube.com",
            "www.google.co.kr",
            "google.co.kr",
            "ssl.gstatic.com",
            "lh3.googleusercontent.com",
            "play.google.com",
        )) {
            assertTrue("허용되어야 하는 로그인 호스트: $host", WebPlayback.isAllowedWebPlaybackUrl("https", host))
        }
        for (host in listOf("example.com", "google.co.kr.evil.com", "notgoogle.co.kr", "evilgoogle.com")) {
            assertFalse("허용되면 안 되는 호스트: $host", WebPlayback.isAllowedWebPlaybackUrl("https", host))
        }
        assertFalse(WebPlayback.isAllowedWebPlaybackUrl("intent", "accounts.google.com"))
        assertFalse(WebPlayback.isAllowedWebPlaybackUrl("javascript", "accounts.google.com"))
    }

    @Test
    fun loginBadgeAndButtonTextsAreSimple() {
        assertEquals("● YouTube 로그인", WebPlayback.loginBadgeText())
        assertEquals("●  YouTube 로그인", WebPlayback.loginButtonText(loggedIn = false))
        assertEquals("●  YouTube 로그인됨 · 재로그인", WebPlayback.loginButtonText(loggedIn = true))
        assertTrue(WebPlayback.loginButtonText(loggedIn = true).contains("로그인됨"))
    }

    @Test
    fun loginCookieDetectionRecognisesGoogleAuthCookies() {
        assertFalse(WebPlayback.hasYouTubeLoginCookie(null))
        assertFalse(WebPlayback.hasYouTubeLoginCookie(""))
        assertFalse(WebPlayback.hasYouTubeLoginCookie("PREF=hl=ko; VISITOR_INFO1_LIVE=abc; YSC=xyz"))
        assertTrue(WebPlayback.hasYouTubeLoginCookie("PREF=hl=ko; SAPISID=abc123; HSID=def; SSID=ghi; APISID=jkl"))
        assertTrue(WebPlayback.hasYouTubeLoginCookie("LOGIN_INFO=Af0x123; YSC=xyz"))
        assertTrue(WebPlayback.hasYouTubeLoginCookie("SID=abc; SIDCC=def"))
        assertTrue(WebPlayback.hasYouTubeLoginCookie("__Secure-3PSID=abc; YSC=xyz"))
    }

    @Test
    fun noAdBlockOrPremiumBypassCodeInLoginFlow() {
        val web = read("src/main/java/com/pickle/karaoke/WebPlayback.kt").lowercase()
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt").lowercase()
        for (forbidden in listOf("adblock", "ad_block", "youtubeadblock", "bypass", "premium")) {
            assertFalse("광고 차단/프리미엄 우회 코드 금지: $forbidden", web.contains(forbidden))
            assertFalse("광고 차단/프리미엄 우회 코드 금지: $forbidden", activity.contains(forbidden))
        }
    }
}
