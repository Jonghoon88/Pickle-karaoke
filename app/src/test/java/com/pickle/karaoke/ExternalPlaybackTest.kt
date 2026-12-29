package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v1.0.5 공식 YouTube 앱 · 기본 브라우저 외부 열기 계약 테스트.
 * - 공식 YouTube 패키지(com.google.android.youtube)와 표준 ACTION_VIEW(https://www.youtube.com/watch?v=...)만 사용한다.
 * - 기본 재생 방식은 SharedPreferences에 저장되고, 저장값이 없으면 기존 동작(앱 내 플레이어)을 유지한다.
 * - 광고 차단·로그인 세션 이전·정책 우회 기능은 넣지 않는다.
 */
class ExternalPlaybackTest {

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

    // ---------------------------------------------------------- 순수 정책: 패키지 · 모드 · 라벨
    @Test
    fun officialYouTubePackageIsGoogleOfficialApp() {
        assertEquals("com.google.android.youtube", ExternalPlayback.OFFICIAL_YOUTUBE_PACKAGE)
    }

    @Test
    fun playbackModeHasThreeRequiredKoreanLabels() {
        assertEquals(3, ExternalPlayback.PlaybackMode.entries.size)
        assertEquals("앱 내 플레이어", ExternalPlayback.PlaybackMode.IN_APP.label)
        assertEquals("공식 YouTube 앱", ExternalPlayback.PlaybackMode.YOUTUBE_APP.label)
        assertEquals("기본 브라우저", ExternalPlayback.PlaybackMode.BROWSER.label)
    }

    @Test
    fun quickOpenButtonsUseShortKoreanLabels() {
        assertEquals("YouTube 앱", ExternalPlayback.QUICK_YOUTUBE_APP_TEXT)
        assertEquals("브라우저", ExternalPlayback.QUICK_BROWSER_TEXT)
    }

    @Test
    fun defaultModeIsInApp() {
        assertEquals(ExternalPlayback.PlaybackMode.IN_APP, ExternalPlayback.DEFAULT_MODE)
        assertEquals(ExternalPlayback.PlaybackMode.IN_APP, ExternalPlayback.parseMode(null))
        assertEquals(ExternalPlayback.PlaybackMode.IN_APP, ExternalPlayback.parseMode(""))
        assertEquals(ExternalPlayback.PlaybackMode.IN_APP, ExternalPlayback.parseMode("   "))
    }

    @Test
    fun modeSerializationRoundTrips() {
        for (mode in ExternalPlayback.PlaybackMode.entries) {
            val encoded = ExternalPlayback.encodeMode(mode)
            assertEquals(mode.name, encoded)
            assertEquals(mode, ExternalPlayback.parseMode(encoded))
        }
        assertEquals("IN_APP", ExternalPlayback.encodeMode(ExternalPlayback.PlaybackMode.IN_APP))
    }

    @Test
    fun unknownOrMalformedStoredModeFallsBackToInApp() {
        assertEquals(ExternalPlayback.PlaybackMode.IN_APP, ExternalPlayback.parseMode("UNKNOWN"))
        assertEquals(ExternalPlayback.PlaybackMode.IN_APP, ExternalPlayback.parseMode("browser"))
        assertEquals(ExternalPlayback.PlaybackMode.IN_APP, ExternalPlayback.parseMode("youtube_app"))
        assertEquals(ExternalPlayback.PlaybackMode.IN_APP, ExternalPlayback.parseMode("1"))
        assertEquals(ExternalPlayback.PlaybackMode.BROWSER, ExternalPlayback.parseMode("  BROWSER  "))
    }

    @Test
    fun onlyExternalModesOpenOutsideTheApp() {
        assertFalse(ExternalPlayback.shouldOpenExternal(ExternalPlayback.PlaybackMode.IN_APP))
        assertTrue(ExternalPlayback.shouldOpenExternal(ExternalPlayback.PlaybackMode.YOUTUBE_APP))
        assertTrue(ExternalPlayback.shouldOpenExternal(ExternalPlayback.PlaybackMode.BROWSER))
    }

    // ---------------------------------------------------------- watchUrl · videoId 검증
    @Test
    fun watchUrlBuildsOfficialWwwWatchUrl() {
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            ExternalPlayback.watchUrl("dQw4w9WgXcQ")
        )
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            ExternalPlayback.watchUrl("  dQw4w9WgXcQ  ")
        )
        assertTrue(ExternalPlayback.watchUrl("dQw4w9WgXcQ").startsWith(ExternalPlayback.WATCH_URL_PREFIX))
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", ExternalPlayback.WATCH_URL_PREFIX + "dQw4w9WgXcQ")
    }

    @Test
    fun watchUrlRejectsBlankAndInvalidVideoIds() {
        for (bad in listOf(
            "",
            "   ",
            "short",                 // 5자 (하한 미만)
            "a".repeat(21),          // 상한 초과
            "abc def",
            "abc\tdef",
            "abc?x=1",
            "abc&list=PL123",
            "abc#t=10",
            "abc/def",
            "abc%20def",
            "../evil",
            "evil&autoplay=1",
            "가나다라마바",
            "javascript:alert(1)",
        )) {
            assertNull("거부되어야 하는 영상 ID: [$bad]", ExternalPlayback.sanitizeVideoId(bad))
            assertEquals("잘못된 ID는 빈 URL", "", ExternalPlayback.watchUrl(bad))
            assertFalse(ExternalPlayback.isValidVideoId(bad))
        }
        assertNull(ExternalPlayback.sanitizeVideoId(null))
    }

    @Test
    fun sanitizeVideoIdAcceptsBase64UrlCharactersAndLengthBounds() {
        assertTrue(ExternalPlayback.isValidVideoId("dQw4w9WgXcQ"))
        assertTrue(ExternalPlayback.isValidVideoId("a_B-12x"))
        assertTrue(ExternalPlayback.isValidVideoId("abcdef"))                // 6자 하한
        assertTrue(ExternalPlayback.isValidVideoId("a".repeat(20)))         // 20자 상한
        assertEquals("a_B-12x", ExternalPlayback.sanitizeVideoId("  a_B-12x  "))
        assertEquals("https://www.youtube.com/watch?v=a_B-12x", ExternalPlayback.watchUrl("a_B-12x"))
        assertFalse(ExternalPlayback.isValidVideoId("abcde"))
        assertFalse(ExternalPlayback.isValidVideoId(null))
    }

    // ---------------------------------------------------------- 안내 문구 · 표시 텍스트
    @Test
    fun missingYouTubeAppFallsBackToBrowserWithRequiredToast() {
        assertEquals(
            "공식 YouTube 앱이 설치되어 있지 않아 기본 브라우저로 엽니다",
            ExternalPlayback.YOUTUBE_APP_FALLBACK_TOAST
        )
    }

    @Test
    fun webViewLoginNoticeExplainsGoogleBlockAndRecommendsExternalModes() {
        val notice = ExternalPlayback.WEBVIEW_LOGIN_NOTICE
        assertTrue(notice.contains("로그인할 수 없음"))
        assertTrue(notice.contains("WebView"))
        assertTrue(notice.contains("공식 YouTube 앱"))
        assertTrue(notice.contains("기본 브라우저"))
    }

    @Test
    fun badgeAndSidebarTextsReflectChosenMode() {
        assertEquals("▶ YouTube 앱", ExternalPlayback.badgeText(ExternalPlayback.PlaybackMode.YOUTUBE_APP))
        assertEquals("▶ 기본 브라우저", ExternalPlayback.badgeText(ExternalPlayback.PlaybackMode.BROWSER))
        assertTrue(ExternalPlayback.sidebarButtonText(ExternalPlayback.PlaybackMode.IN_APP).contains("재생 방식"))
        assertTrue(ExternalPlayback.sidebarButtonText(ExternalPlayback.PlaybackMode.YOUTUBE_APP).contains("YouTube 앱"))
        assertTrue(ExternalPlayback.sidebarButtonText(ExternalPlayback.PlaybackMode.BROWSER).contains("브라우저"))
    }

    @Test
    fun nowPlayingTagNamesExternalModeAndChannel() {
        val tag = ExternalPlayback.nowPlayingTag(ExternalPlayback.PlaybackMode.YOUTUBE_APP, "TJ노래방")
        assertTrue(tag.contains("공식 YouTube 앱"))
        assertTrue(tag.contains("TJ노래방"))
        val noChannel = ExternalPlayback.nowPlayingTag(ExternalPlayback.PlaybackMode.BROWSER, "")
        assertTrue(noChannel.contains("기본 브라우저"))
        assertFalse(noChannel.contains("·"))
    }

    @Test
    fun playButtonTextGuidesExternalReopen() {
        assertEquals("재생", ExternalPlayback.playButtonText(ExternalPlayback.PlaybackMode.YOUTUBE_APP, hasSong = false, inAppPlaying = false))
        assertEquals("일시정지", ExternalPlayback.playButtonText(ExternalPlayback.PlaybackMode.IN_APP, hasSong = true, inAppPlaying = true))
        assertEquals("재생", ExternalPlayback.playButtonText(ExternalPlayback.PlaybackMode.IN_APP, hasSong = true, inAppPlaying = false))
        assertEquals("외부에서 다시 열기", ExternalPlayback.playButtonText(ExternalPlayback.PlaybackMode.YOUTUBE_APP, hasSong = true, inAppPlaying = false))
        assertEquals("외부에서 다시 열기", ExternalPlayback.playButtonText(ExternalPlayback.PlaybackMode.BROWSER, hasSong = true, inAppPlaying = false))
    }

    // ---------------------------------------------------------- 저장(SharedPreferences) 계약
    @Test
    fun karaokeStorePersistsPlaybackModeThroughExternalPlaybackPolicy() {
        assertEquals("playback_mode", ExternalPlayback.PREFS_KEY_PLAYBACK_MODE)
        val store = read("src/main/java/com/pickle/karaoke/KaraokeStore.kt")
        assertTrue(store.contains("var playbackMode: ExternalPlayback.PlaybackMode"))
        assertTrue(store.contains("ExternalPlayback.PREFS_KEY_PLAYBACK_MODE"))
        assertTrue(store.contains("ExternalPlayback.parseMode"))
        assertTrue(store.contains("ExternalPlayback.encodeMode"))
    }

    @Test
    fun externalPlaybackOnlyNamesOfficialYoutubePackage() {
        val src = read("src/main/java/com/pickle/karaoke/ExternalPlayback.kt")
        val packages = Regex("\"com\\.[a-z0-9.]+\"").findAll(src).map { it.value }.toList()
        assertEquals(listOf("\"com.google.android.youtube\""), packages)
    }

    // ---------------------------------------------------------- 레이아웃 · 레이아웃 계약
    @Test
    fun playerTopBarHasQuickExternalOpenButtonsForCurrentSong() {
        val layout = read("src/main/res/layout/activity_main.xml")
        assertTrue(layout.contains("@+id/btnQuickYouTubeApp"))
        assertTrue(layout.contains("@+id/btnQuickBrowser"))
        val centerStart = layout.indexOf("@+id/centerColumn")
        val appBtn = layout.indexOf("@+id/btnQuickYouTubeApp")
        val browserBtn = layout.indexOf("@+id/btnQuickBrowser")
        val playerCard = layout.indexOf("@+id/playerCard")
        assertTrue("빠른 열기 버튼은 중앙 컬럼 안에 있어야 합니다", centerStart in 0 until appBtn)
        assertTrue("빠른 열기 버튼은 플레이어 카드 위(상단 바)에 있어야 합니다", appBtn < playerCard && browserBtn < playerCard)
        val appBlock = layout.substringAfter("android:id=\"@+id/btnQuickYouTubeApp\"").substringBefore("/>")
        val browserBlock = layout.substringAfter("android:id=\"@+id/btnQuickBrowser\"").substringBefore("/>")
        assertTrue(appBlock.contains("@string/quick_youtube_app"))
        assertTrue(browserBlock.contains("@string/quick_browser"))
        assertTrue(appBlock.contains("android:clickable=\"true\""))
        assertTrue(browserBlock.contains("android:clickable=\"true\""))
    }

    @Test
    fun sidebarPlaybackModeButtonReplacesOldLoginButton() {
        val layout = read("src/main/res/layout/activity_main.xml")
        assertEquals(1, occurrences(layout, "android:id=\"@+id/btnPlaybackMode\""))
        assertFalse(layout.contains("@+id/btnYouTubeLogin"))
        val sidebarStart = layout.indexOf("@+id/sidebar")
        val modePos = layout.indexOf("@+id/btnPlaybackMode")
        val centerStart = layout.indexOf("@+id/centerColumn")
        assertTrue(sidebarStart in 0 until modePos)
        assertTrue(modePos < centerStart)
        val block = layout.substringAfter("android:id=\"@+id/btnPlaybackMode\"").substringBefore("/>")
        assertTrue(block.contains("@string/btn_playback_mode"))
    }

    @Test
    fun playbackModeDialogLayoutOffersThreeModesNoticeAndQuickOpen() {
        val dialog = read("src/main/res/layout/dialog_playback_mode.xml")
        for (id in listOf(
            "tvPlaybackModeNotice",
            "rowModeInApp", "rowModeYouTubeApp", "rowModeBrowser",
            "tvRowModeInApp", "tvRowModeYouTubeApp", "tvRowModeBrowser",
            "btnDlgQuickYouTubeApp", "btnDlgQuickBrowser", "btnClosePlaybackMode",
        )) {
            assertTrue("@+id/$id 없음", dialog.contains("@+id/$id"))
        }
        assertTrue(dialog.contains("@string/playback_mode_title"))
        assertTrue(dialog.contains("@string/playback_mode_notice"))
        assertTrue(dialog.contains("@string/mode_in_app"))
        assertTrue(dialog.contains("@string/mode_youtube_app"))
        assertTrue(dialog.contains("@string/mode_browser"))
        assertTrue(dialog.contains("@string/quick_youtube_app"))
        assertTrue(dialog.contains("@string/quick_browser"))
    }

    @Test
    fun settingsDialogAlsoHasPlaybackModePicker() {
        val settings = read("src/main/res/layout/dialog_settings.xml")
        for (id in listOf("btnDlgModeInApp", "btnDlgModeYouTubeApp", "btnDlgModeBrowser", "tvDlgPlaybackModeNote")) {
            assertTrue("@+id/$id 없음", settings.contains("@+id/$id"))
        }
        assertTrue(settings.contains("@string/label_default_playback_mode"))
        assertTrue(settings.contains("@string/playback_mode_notice"))
    }

    @Test
    fun stringsXmlContainsAllExternalPlaybackLabels() {
        val strings = read("src/main/res/values/strings.xml")
        for (label in listOf(
            "재생 방식 · 외부 열기", "기본 재생 방식",
            "앱 내 플레이어", "공식 YouTube 앱", "기본 브라우저",
            "YouTube 앱", "브라우저",
            "재생 방식 · 외부 열기", "업데이트 확인 (v1.0.8)",
            "로그인할 수 없음",
        )) {
            assertTrue("문구 누락: $label", strings.contains(label))
        }
    }

    // ---------------------------------------------------------- 매니페스트 계약
    @Test
    fun manifestDeclaresQueriesForOfficialYoutubePackageAndHttpsBrowsableIntent() {
        val manifest = read("src/main/AndroidManifest.xml")
        assertTrue(manifest.contains("<queries>"))
        assertTrue(manifest.contains("</queries>"))
        assertTrue(manifest.contains("<package android:name=\"com.google.android.youtube\" />"))
        assertTrue(manifest.contains("android.intent.action.VIEW"))
        assertTrue(manifest.contains("android.intent.category.BROWSABLE"))
        assertTrue(manifest.contains("android:scheme=\"https\""))
        assertTrue(manifest.contains("android:scheme=\"http\""))
    }

    // ---------------------------------------------------------- MainActivity 동작 계약
    @Test
    fun mainActivityUsesOfficialYoutubePackageWithCleanBrowserFallback() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("private fun openExternally(song: Song, mode: ExternalPlayback.PlaybackMode)"))
        assertTrue(activity.contains("private fun launchBrowser(url: String)"))
        assertTrue(activity.contains("private fun resolveBrowserPackage(): String?"))
        assertTrue(activity.contains("setPackage(ExternalPlayback.OFFICIAL_YOUTUBE_PACKAGE)"))
        assertTrue(activity.contains("ActivityNotFoundException"))
        assertTrue(activity.contains("ExternalPlayback.YOUTUBE_APP_FALLBACK_TOAST"))
        assertTrue(activity.contains("ExternalPlayback.NO_EXTERNAL_APP_TOAST"))
        assertTrue(activity.contains("Intent.CATEGORY_BROWSABLE"))
        assertTrue(activity.contains("ExternalPlayback.BROWSER_PROBE_URL"))
        assertTrue(activity.contains("ExternalPlayback.watchUrl(song.videoId)"))
    }

    @Test
    fun openExternallyTriesOfficialAppThenFallsBackToBrowser() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val fn = activity.substringAfter("private fun openExternally(").substringBefore("private fun launchBrowser(")
        assertTrue(fn.contains("ExternalPlayback.watchUrl(song.videoId)"))
        assertTrue(fn.contains("if (url.isEmpty())"))
        assertTrue(fn.contains("ExternalPlayback.INVALID_VIDEO_TOAST"))
        assertTrue(fn.contains("Intent.ACTION_VIEW"))
        assertTrue(fn.contains("Intent.CATEGORY_BROWSABLE"))
        assertTrue(fn.contains("setPackage(ExternalPlayback.OFFICIAL_YOUTUBE_PACKAGE)"))
        assertTrue(fn.contains("catch (e: ActivityNotFoundException)"))
        assertTrue(fn.contains("ExternalPlayback.YOUTUBE_APP_FALLBACK_TOAST"))
        assertTrue("YouTube 앱 실패 시 기본 브라우저로 대체", fn.contains("launchBrowser(url)"))
    }

    @Test
    fun browserModeResolvesRealBrowserAndExcludesOfficialYoutubeApp() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val launch = activity.substringAfter("private fun launchBrowser(").substringBefore("private fun resolveBrowserPackage(")
        assertTrue(launch.contains("Intent.ACTION_VIEW"))
        assertTrue(launch.contains("Intent.CATEGORY_BROWSABLE"))
        assertTrue(launch.contains("resolveBrowserPackage()"))
        assertTrue(launch.contains("setPackage(browserPkg)"))
        assertTrue(launch.contains("ExternalPlayback.NO_EXTERNAL_APP_TOAST"))
        val resolve = activity.substringAfter("private fun resolveBrowserPackage(").substringBefore("private fun toggleCurrentFavorite()")
        assertTrue(resolve.contains("ExternalPlayback.BROWSER_PROBE_URL"))
        assertTrue(resolve.contains("ExternalPlayback.OFFICIAL_YOUTUBE_PACKAGE"))
        assertTrue(resolve.contains("queryIntentActivities"))
        assertTrue(resolve.contains("Intent.CATEGORY_BROWSABLE"))
        // 공식 YouTube 앱 패키지를 제외해 브라우저 모드가 YouTube 앱으로 넘어가지 않게 한다.
        assertTrue(resolve.contains("it.activityInfo?.packageName != ExternalPlayback.OFFICIAL_YOUTUBE_PACKAGE"))
    }

    @Test
    fun playSongRoutesToExternalModeAndStillRecordsRecentSong() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val fn = activity.substringAfter("private fun playSong(").substringBefore("private fun applyPlaybackSettings()")
        assertTrue(fn.contains("val mode = store.playbackMode"))
        assertTrue(fn.contains("ExternalPlayback.shouldOpenExternal(mode)"))
        assertTrue("외부 재생 곡도 최근 부른 곡에 기록", fn.contains("rememberPlayed(song)"))
        assertTrue(fn.contains("openExternally(song, mode)"))
        assertTrue(fn.contains("ExternalPlayback.nowPlayingTag(mode, song.channel)"))
        assertTrue("현재 곡 표시는 그대로 유지", fn.contains("updateNowPlayingUi()"))
        assertTrue(fn.contains("currentSong = song"))
    }

    @Test
    fun playPauseAndRestartReopenExternalSongInExternalMode() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val toggle = activity.substringAfter("private fun togglePlayPause()").substringBefore("private fun playNextFromQueue()")
        assertTrue(toggle.contains("ExternalPlayback.shouldOpenExternal(mode)"))
        assertTrue(toggle.contains("openExternally(song, mode)"))
        val restart = activity.substringAfter("btnRestart.setOnClickListener").substringBefore("btnPrev.setOnClickListener")
        assertTrue(restart.contains("ExternalPlayback.shouldOpenExternal(store.playbackMode)"))
        assertTrue(restart.contains("openExternally(it, store.playbackMode)"))
    }

    @Test
    fun quickOpenButtonsAndSettingsDialogWireToExternalPlayback() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("btnQuickYouTubeApp = findViewById(R.id.btnQuickYouTubeApp)"))
        assertTrue(activity.contains("btnQuickBrowser = findViewById(R.id.btnQuickBrowser)"))
        assertTrue(activity.contains("btnQuickYouTubeApp.setOnClickListener { openCurrentExternally(ExternalPlayback.PlaybackMode.YOUTUBE_APP) }"))
        assertTrue(activity.contains("btnQuickBrowser.setOnClickListener { openCurrentExternally(ExternalPlayback.PlaybackMode.BROWSER) }"))
        assertTrue(activity.contains("private fun openCurrentExternally(mode: ExternalPlayback.PlaybackMode)"))
        val current = activity.substringAfter("private fun openCurrentExternally(").substringBefore("private fun openExternally(")
        assertTrue("빠른 열기도 최근 부른 곡에 기록", current.contains("rememberPlayed(song)"))
        assertTrue(current.contains("openExternally(song, mode)"))
        for (id in listOf("btnDlgModeInApp", "btnDlgModeYouTubeApp", "btnDlgModeBrowser")) {
            assertTrue("설정 다이얼로그 모드 선택 연결 누락: $id", activity.contains("findViewById<TextView>(R.id.$id).setOnClickListener"))
        }
        assertTrue(activity.contains("private fun showPlaybackModeDialog()"))
        assertTrue(activity.contains("R.layout.dialog_playback_mode"))
        assertTrue(activity.contains("private fun setPlaybackMode(mode: ExternalPlayback.PlaybackMode)"))
        val setMode = activity.substringAfter("private fun setPlaybackMode(mode: ExternalPlayback.PlaybackMode)").substringBefore("private fun openBluetoothSettings()")
        assertTrue(setMode.contains("store.playbackMode = mode"))
        assertTrue(setMode.contains("refreshPlaybackModeUi()"))
        assertTrue(setMode.contains("updatePlaybackModeUi()"))
    }
}
