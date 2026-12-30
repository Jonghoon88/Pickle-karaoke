package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v1.0.10 영상 화면 한 번 탭 → 일시정지 / 다시 탭 → 재생 토글 계약 테스트.
 * - player.html의 투명 탭 레이어(`#tap-layer`)가 YouTube iframe 위에서 단일 탭을 받아
 *   AndroidBridge.onPlayerTap()으로 알려 준다.
 * - MainActivity의 onVideoTapped()가 정책(VideoTap)으로 토글 여부를 판단하고
 *   togglePlayPause() + 중앙 시각 피드백(tvTapFeedback)을 실행한다.
 * - `화면 복원` 버튼 등 WebView 위의 Android 버튼은 탭 레이어와 겹치지 않는다.
 */
class TapToggleContractTest {

    private fun moduleFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() } ?: error("파일을 찾을 수 없습니다: $relative")
    }

    private fun read(relative: String): String = moduleFile(relative).readText(Charsets.UTF_8)

    // ------------------------------------------------------------ 순수 정책
    @Test
    fun tapTogglePolicyOnlyFiresForActiveEmbedPlayback() {
        assertTrue(VideoTap.shouldToggle(true, true, false, false, false, false))
        assertFalse("곡 없음", VideoTap.shouldToggle(false, true, false, false, false, false))
        assertFalse("플레이어 미준비", VideoTap.shouldToggle(true, false, false, false, false, false))
        assertFalse("웹 재생 모드", VideoTap.shouldToggle(true, true, true, false, false, false))
        assertFalse("로그인 모드", VideoTap.shouldToggle(true, true, false, true, false, false))
        assertFalse("오류 오버레이", VideoTap.shouldToggle(true, true, false, false, true, false))
        assertFalse("외부 재생 모드", VideoTap.shouldToggle(true, true, false, false, false, true))
    }

    @Test
    fun feedbackTextMatchesResultingState() {
        assertEquals(VideoTap.PAUSE_TEXT, VideoTap.feedbackText(pausedNow = true))
        assertEquals(VideoTap.RESUME_TEXT, VideoTap.feedbackText(pausedNow = false))
        assertEquals("⏸ 일시정지", VideoTap.PAUSE_TEXT)
        assertEquals("▶ 재생", VideoTap.RESUME_TEXT)
        assertTrue(VideoTap.FEEDBACK_MS in 300L..1500L)
    }

    // ------------------------------------------------------------ player.html 계약
    @Test
    fun playerHtmlHasTransparentTapLayerAboveIframeThatBridgesTap() {
        val html = read("src/main/assets/player.html")
        assertTrue(html.contains("<div id=\"tap-layer\"></div>"))
        assertTrue(html.contains("#tap-layer"))
        assertTrue("탭 레이어는 iframe 위에 있어야 합니다", html.contains("z-index: 20"))
        assertTrue(html.contains("position: absolute; inset: 0;"))
        assertTrue(html.contains("getElementById('tap-layer')"))
        assertTrue(html.contains("tapLayer.addEventListener('click'"))
        assertTrue(html.contains("bridge('onPlayerTap')"))
        // 탭 레이어는 YouTube iframe(#youtube-player) 뒤에 선언되어 DOM 순서상 위에 온다.
        val playerPos = html.indexOf("<div id=\"youtube-player\"></div>")
        val layerPos = html.indexOf("<div id=\"tap-layer\"></div>")
        assertTrue(playerPos in 0 until layerPos)
        // 기존 iframe API·브리지 계약은 그대로 유지한다.
        assertTrue(html.contains("https://www.youtube.com/iframe_api"))
        assertTrue(html.contains("YT.Player"))
    }

    // ------------------------------------------------------------ MainActivity 계약
    @Test
    fun javascriptBridgeForwardsPlayerTapToActivity() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val bridge = activity.substringAfter("private inner class PlayerBridge").substringBefore("private fun eval(js: String)")
        assertTrue(bridge.contains("@JavascriptInterface"))
        assertTrue(bridge.contains("fun onPlayerTap()"))
        assertTrue(bridge.contains("runOnUiThread { if (!webMode && !loginMode) onVideoTapped() }"))
    }

    @Test
    fun onVideoTappedTogglesPlayPauseAndShowsBriefFeedback() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val fn = activity.substringAfter("private fun onVideoTapped()").substringBefore("private fun showTapFeedback")
        assertTrue(fn.contains("VideoTap.shouldToggle("))
        assertTrue(fn.contains("hasSong = currentSong != null"))
        assertTrue(fn.contains("playerReady = playerReady"))
        assertTrue(fn.contains("webMode = webMode"))
        assertTrue(fn.contains("loginMode = loginMode"))
        assertTrue(fn.contains("errorVisible = playerErrorOverlay.visibility == View.VISIBLE"))
        assertTrue(fn.contains("externalMode = ExternalPlayback.shouldOpenExternal(store.playbackMode)"))
        assertTrue(fn.contains("val wasPlaying = isPlaying"))
        assertTrue(fn.contains("togglePlayPause()"))
        assertTrue(fn.contains("showTapFeedback(pausedNow = wasPlaying)"))

        val feedback = activity.substringAfter("private fun showTapFeedback(").substringBefore("private val hideTapFeedback")
        assertTrue(feedback.contains("VideoTap.feedbackText(pausedNow)"))
        assertTrue(feedback.contains("tvTapFeedback.visibility = View.VISIBLE"))
        assertTrue(feedback.contains("mainHandler.postDelayed(hideTapFeedback, VideoTap.FEEDBACK_MS)"))
        val hide = activity.substringAfter("private val hideTapFeedback = Runnable {").substringBefore("private fun playNextFromQueue()")
        assertTrue(hide.contains("tvTapFeedback.visibility = View.GONE"))
    }

    // ------------------------------------------------------------ 레이아웃 계약
    @Test
    fun tapFeedbackSitsInsidePlayerCardAboveWebViewAndDoesNotStealTouches() {
        val layout = read("src/main/res/layout/activity_main.xml")
        assertTrue(layout.contains("android:id=\"@+id/tvTapFeedback\""))
        val block = layout.substringAfter("android:id=\"@+id/tvTapFeedback\"").substringBefore("/>")
        assertTrue("터치를 가로채면 안 됩니다", block.contains("android:clickable=\"false\""))
        assertTrue(block.contains("android:focusable=\"false\""))
        assertTrue(block.contains("android:layout_gravity=\"center\""))
        assertTrue(block.contains("android:background=\"@drawable/bg_tap_feedback\""))
        assertTrue(block.contains("android:visibility=\"gone\""))
        val cardStart = layout.indexOf("android:id=\"@+id/playerCard\"")
        val webStart = layout.indexOf("android:id=\"@+id/webPlayer\"")
        val feedbackPos = layout.indexOf("android:id=\"@+id/tvTapFeedback\"")
        val dockPos = layout.indexOf("android:id=\"@+id/dock\"")
        assertTrue("플레이어 카드 안이어야 합니다", cardStart in 0 until feedbackPos)
        assertTrue("WebView 뒤에 선언되어 위에 그려져야 합니다", webStart in 0 until feedbackPos)
        assertTrue("플레이어 카드(도크 앞) 안이어야 합니다", feedbackPos in 0 until dockPos)

        val bg = read("src/main/res/drawable/bg_tap_feedback.xml")
        assertTrue(bg.contains("android:shape=\"rectangle\""))
        assertTrue(Regex("#[0-9A-Fa-f]{2}0D0F12").containsMatchIn(bg))
        assertTrue(bg.contains("corners"))
    }

    @Test
    fun floatingRestoreButtonRemainsAboveVideoAndRestoresLayout() {
        val layout = read("src/main/res/layout/activity_main.xml")
        val restoreBlock = layout.substringAfter("android:id=\"@+id/btnFloatingRestore\"").substringBefore("/>")
        assertTrue("화면 복원 버튼은 계속 탭 가능해야 합니다", restoreBlock.contains("android:clickable=\"true\""))
        val feedbackPos = layout.indexOf("android:id=\"@+id/tvTapFeedback\"")
        val restorePos = layout.indexOf("android:id=\"@+id/btnFloatingRestore\"")
        assertTrue("화면 복원 버튼이 피드백보다 위(나중 자식)에 있어 터치를 우선 받는다", restorePos > feedbackPos)
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("btnFloatingRestore.setOnClickListener { setTheaterMode(false) }"))
        // 같은 플레이어·같은 브리지를 쓰므로 화면 크게 보기에서도 탭 토글이 동일하게 동작한다.
        assertTrue(activity.contains("private fun setTheaterMode(expand: Boolean)"))
        assertTrue(activity.contains("private fun applyChromeLayout()"))
    }
}
