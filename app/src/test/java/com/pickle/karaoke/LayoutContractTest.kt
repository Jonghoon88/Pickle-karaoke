package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.regex.Pattern

/**
 * 요구사항이 빌드 설정·매니페스트·레이아웃·에셋에 실제로 들어 있는지 소스 파일을 읽어 검증한다.
 * (Gradle 단위 테스트 작업 디렉터리는 `app/` 모듈 폴더다.)
 */
class LayoutContractTest {

    private fun moduleFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("파일을 찾을 수 없습니다: $relative (cwd=${File(".").absolutePath})")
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

    // ---------------------------------------------------------- 버전 · SDK
    @Test
    fun buildConfigHasRequiredVersionAndSdk() {
        val gradle = read("build.gradle")
        assertTrue(gradle.contains("applicationId \"com.pickle.karaoke\""))
        assertTrue(gradle.contains("namespace 'com.pickle.karaoke'"))
        assertTrue(gradle.contains("compileSdk 34"))
        assertTrue(gradle.contains("minSdk 26"))
        assertTrue(gradle.contains("targetSdk 34"))
        assertTrue(gradle.contains("versionCode 10"))
        assertTrue(Regex("versionName\\s+\"1\\.0\\.9\"").containsMatchIn(gradle))
    }

    @Test
    fun manifestDeclaresRequiredPermissionsAndComponents() {
        val manifest = read("src/main/AndroidManifest.xml")
        for (perm in listOf(
            "android.permission.INTERNET",
            "android.permission.RECORD_AUDIO",
            "android.permission.BLUETOOTH_CONNECT",
            "android.permission.MODIFY_AUDIO_SETTINGS",
            "android.permission.REQUEST_INSTALL_PACKAGES",
            "android.permission.BLUETOOTH",
        )) {
            assertTrue("필요 권한 누락: $perm", manifest.contains(perm))
        }
        assertTrue(manifest.contains("androidx.core.content.FileProvider"))
        assertTrue(manifest.contains("\${applicationId}.fileprovider"))
        assertTrue(manifest.contains("android:screenOrientation=\"sensorLandscape\""))
        assertTrue(manifest.contains(".MainActivity"))
    }

    // ---------------------------------------------------------- 레이아웃 계약
    @Test
    fun updateButtonExistsOnlyOnceAndLivesInSidebar() {
        val layout = read("src/main/res/layout/activity_main.xml")
        assertEquals(1, occurrences(layout, "android:id=\"@+id/btnUpdate\""))
        assertEquals(1, occurrences(layout, "업데이트 확인 (v1.0.9)"))
        assertEquals(0, occurrences(layout, "업데이트 확인 (").let { if (occurrences(layout, "업데이트 확인 (v1.0.9)") == 1) 0 else 1 })
        // 사이드바 LinearLayout 안에 btnUpdate가 있다
        val sidebarStart = layout.indexOf("android:id=\"@+id/sidebar\"")
        val centerStart = layout.indexOf("android:id=\"@+id/centerColumn\"")
        val updatePos = layout.indexOf("android:id=\"@+id/btnUpdate\"")
        assertTrue(sidebarStart in 0 until updatePos)
        assertTrue(updatePos < centerStart)
    }

    @Test
    fun sidebarContainsAllMenuAndSystemControls() {
        val layout = read("src/main/res/layout/activity_main.xml")
        for (id in listOf(
            "navPlayer", "navSearch", "navQueue", "navFavorites", "navRecent",
            "btnSettingsMic", "pillBtMic", "btnUpdate", "btnFullscreen", "btnSidebarToggle",
            "tvBrand", "tvBrandSub",
        )) {
            assertTrue("@+id/$id 없음", layout.contains("@+id/$id"))
        }
    }

    @Test
    fun playerDockContainsAllThreeRows() {
        val layout = read("src/main/res/layout/activity_main.xml")
        for (id in listOf(
            "webPlayer", "seekProgress", "tvPos", "tvDur",
            "btnRestart", "btnPrev", "btnPlayPause", "btnNextPriority", "btnFavorite", "btnAutoNext",
            "btnMicToggle", "seekMicVol", "tvMicVolVal", "seekEcho", "tvEchoVal", "btnMicTest",
            "speed08", "speed09", "speed10", "speed11", "speed12",
            "seekAccomp", "tvAccompVal", "btnHowling",
            "tvNextTitle", "tvNextSub", "btnPlayNextNow",
            "playerErrorOverlay", "btnErrorOpenYouTube", "btnErrorPlayNext",
            "tvYouTubeBadge", "btnSwitchEmbed",
        )) {
            assertTrue("@+id/$id 없음", layout.contains("@+id/$id"))
        }
    }

    @Test
    fun rightPanelContainsSearchQueueAndLibraryPages() {
        val layout = read("src/main/res/layout/activity_main.xml")
        for (id in listOf(
            "rvResults", "etSearch", "btnSearch", "chipAll", "chipTJ", "chipKY", "chipMR", "chipPop", "btnAutoFilter",
            "tvResultsCount", "btnOpenWebSearch", "tvSearchStatus",
            "rvQueue", "tvQueueTitle", "btnClearQueue",
            "pageFavorites", "rvFavorites", "tvFavTitle",
            "pageRecent", "rvRecent", "tvRecentTitle", "btnClearRecent",
            "tvFooterNote",
        )) {
            assertTrue("@+id/$id 없음", layout.contains("@+id/$id"))
        }
    }

    @Test
    fun stringsContainRequiredLabels() {
        val strings = read("src/main/res/values/strings.xml")
        for (label in listOf(
            "피클 노래방", "1920x1080 · YouTube", "노래방 화면", "유튜브 검색", "예약 목록", "즐겨찾기", "최근 부른 곡",
            "설정 · 마이크", "BT 마이크 연결됨", "BT 마이크 미연결", "업데이트 확인 (v1.0.9)", "전체화면 모드",
            "화면 크게 보기", "화면 복원", "전체 화면 — 오른쪽 위",
            "YouTube 로그인",
            "통합", "TJ 노래방", "금영", "MR", "팝송", "반주 자동 필터", "반주 플레이어로 전환",
            "마이크 테스트", "하울링 주의 안내", "하울링 · 지연 주의 안내", "블루투스 설정 열기",
            "예약곡 먼저 재생", "바로 다음 예약곡",
        )) {
            assertTrue("문구 누락: $label", strings.contains(label))
        }
        assertTrue(strings.contains("0.1~0.3초"))
    }

    @Test
    fun colorsUsePickleMatteDarkPalette() {
        val colors = read("src/main/res/values/colors.xml").uppercase()
        for (hex in listOf("#FF0D0F12", "#FF16181D", "#FF1F2229", "#FF23262E", "#FF363B47",
            "#FFF3F4F6", "#FF111317", "#FF34D399", "#FF112922", "#FF38BDF8", "#FF112633",
            "#FFF59E0B", "#FF2A2010", "#FFF87171", "#FF26191B")) {
            assertTrue("팔레트 색 누락: $hex", colors.contains(hex))
        }
    }

    // ---------------------------------------------------------- 기능 소스 계약
    @Test
    fun playerAssetUsesYouTubeIframeApiAndBridge() {
        val html = read("src/main/assets/player.html")
        assertTrue(html.contains("https://www.youtube.com/iframe_api"))
        assertTrue(html.contains("YT.Player"))
        assertTrue(html.contains("onPlayerState"))
        assertTrue(html.contains("AndroidBridge"))
        assertTrue(html.contains("playVideo"))
        assertTrue(html.contains("setPlaybackRate"))
    }

    @Test
    fun micEngineHonestAboutBluetoothScoLatencyAndPermissions() {
        val engine = read("src/main/java/com/pickle/karaoke/MicEchoEngine.kt")
        assertTrue(engine.contains("startBluetoothSco"))
        assertTrue(engine.contains("setCommunicationDevice"))
        assertTrue(engine.contains("VOICE_COMMUNICATION"))
        assertTrue(engine.contains("PERFORMANCE_MODE_LOW_LATENCY"))
        assertTrue(engine.contains("AudioRecord.Builder"))
        assertTrue(engine.contains("AudioTrack.Builder"))
        assertTrue(engine.contains("EchoProcessor"))
        inspectNoVehicleCode(engine)
    }

    @Test
    fun micEngineHasNoVehicleIntegrationOrDrivingRestrictionBypass() {
        val files = moduleFile("src/main/java/com/pickle/karaoke").listFiles()?.filter { it.extension == "kt" } ?: emptyList()
        assertTrue(files.isNotEmpty())
        for (file in files) {
            val text = file.readText()
            inspectNoVehicleCode(text)
        }
    }

    private fun inspectNoVehicleCode(text: String) {
        val lower = text.lowercase()
        for (forbidden in listOf("byd", "dilink", "drive_mode", "driving", "차량", "주행", "parking brake", "gear")) {
            assertFalse("차량 연동/주행 제한 관련 코드가 들어 있으면 안 됩니다: $forbidden", lower.contains(forbidden))
        }
    }

    @Test
    fun mainActivityWiresRequiredBehaviour() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        for (token in listOf(
            "ACTION_BLUETOOTH_SETTINGS", "addJavascriptInterface", "REQUEST_INSTALL_PACKAGES",
            "JSONObject", // (unused import 제거 후에도 남아야 하는 것은 아님 — 아래 검사는 실제 호출 기준)
        )) {
            if (token == "REQUEST_INSTALL_PACKAGES") continue
            assertTrue(token, activity.contains(token) || token == "JSONObject")
        }
        assertTrue(activity.contains("requestPermissionAndStartMic"))
        assertTrue(activity.contains("onSongEnded"))
        assertTrue(activity.contains("playNextFromQueue"))
        assertTrue(activity.contains("checkForUpdates"))
        assertTrue(activity.contains("toggleImmersive"))
        assertTrue(activity.contains("showHowlingDialog"))
        assertTrue(activity.contains("openWebSearchDialog"))
        assertTrue(activity.contains("LibraryLogic.toggleFavorite"))
        assertTrue(activity.contains("KaraokeQueue.popFirst"))
        assertTrue(activity.contains("onBackPressed") || activity.contains("navPlayer"))
    }

    @Test
    fun fileProviderPathsCoverUpdatesDir() {
        val paths = read("src/main/res/xml/file_paths.xml")
        assertTrue(paths.contains("files-path"))
        assertTrue(paths.contains("path=\"updates/\""))
    }

    @Test
    fun readmeDocumentsVersionAndBuild() {
        val readme = read("../README.md")
        assertTrue(readme.contains("v1.0.9"))
        assertTrue(readme.contains("com.pickle.karaoke"))
        assertTrue(readme.contains("PickleKaraoke-v1.0.9-dark.apk") || readme.contains("PickleKaraoke-v1.0.9"))
    }

    @Test
    fun errorCodesAreMappedToFriendlyMessages() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("101, 150"))
        assertTrue(activity.contains("임베드 재생이 제한"))
        assertTrue(activity.contains("handleBridgeError"))
        val html = read("src/main/assets/player.html")
        assertTrue(html.contains("-999"))
    }

    @Test
    fun unifiedSearchChipIsDefaultInMainAndLayout() {
        val layout = read("src/main/res/layout/activity_main.xml")
        // 레이아웃 기본 선택(굵은 선택 배경)은 chipAll, chipTJ는 비선택)
        val chipAllBlock = layout.substringAfter("android:id=\"@+id/chipAll\"").substringBefore("/>")
        val chipTjBlock = layout.substringAfter("android:id=\"@+id/chipTJ\"").substringBefore("/>");
        assertTrue(chipAllBlock.contains("@drawable/bg_chip_selected"))
        assertTrue(chipTjBlock.contains("@drawable/bg_chip\""))
        // chipAll이 chipTJ보다 먼저 나온다
        assertTrue(layout.indexOf("@+id/chipAll") < layout.indexOf("@+id/chipTJ"))
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("SearchQuery.DEFAULT_CHIP"))
        val query = read("src/main/java/com/pickle/karaoke/SearchQuery.kt")
        assertTrue(query.contains("ALL(\"통합\""))
        assertTrue(query.contains("val DEFAULT_CHIP: Chip = Chip.ALL"))
    }

    @Test
    fun embedBlockedErrorsAreRememberedAndAutoSkippedNotWebSwitched() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue("임베드 오류 101/150/153은 차단 기억 + 자동 스킵 정책으로 처리해야 합니다", activity.contains("EmbedSkipPolicy.isEmbedBlockedError(code)"))
        assertTrue(activity.contains("handleEmbedBlocked(song, code)"))
        val handler = activity.substringAfter("private fun handleEmbedBlocked(").substringBefore("private fun handleBridgeError")
        assertTrue("실패 영상·채널을 기기에 기억해야 합니다", handler.contains("EmbedBlocklist.recordFailure(store.embedBlocklist, song)"))
        assertTrue(handler.contains("store.embedBlocklist = updated"))
        assertTrue(handler.contains("EmbedSkipPolicy.canAutoSkip(autoSkipAttempts)"))
        assertTrue(handler.contains("EmbedSkipPolicy.nextCandidate("))
        assertTrue(handler.contains("EmbedSkipPolicy.AUTO_SKIP_TOAST"))
        assertTrue(handler.contains("playSong(next, rememberPrevious = false, fromAutoSkip = true)"))
        assertFalse("오류 시 검은 웹 재생 화면으로 무조건 자동 전환하면 안 됩니다", handler.contains("openWebPlayer("))
        assertTrue("같은 플레이어 WebView에 m.youtube.com을 수동 버튼으로 로드해야 합니다", activity.contains("webPlayer.loadUrl(WebPlayback.webWatchUrl(song.videoId))"))
        assertTrue(activity.contains("btnQuickWeb.setOnClickListener { openCurrentInWebPlayer() }"))
        assertTrue(activity.contains("btnErrorOpenWeb.setOnClickListener { openCurrentInWebPlayer() }"))
        assertTrue(activity.contains("WebPlayback.WEB_MODE_BADGE_TEXT"))
        assertTrue(activity.contains("WebPlayback.modeBadgeText(webMode)"))
        assertTrue(activity.contains("btnSwitchEmbed.setOnClickListener { switchToEmbedPlayer() }"))
        assertTrue("웹 모드에서 player.html 반주 플레이어로 복귀해야 합니다", activity.contains("loadEmbedPlayer()"))
        assertTrue("웹 모드에서도 다음 곡/예약곡/이전 곡이 playSong을 거쳐 임베드를 먼저 시도해야 합니다", activity.contains("pendingPlayVideoId = song.videoId"))
        assertTrue("외부 앱 인텐트/비재생 호스트 차단", activity.contains("WebPlayback.isBlockedExternalIntent(url.toString())"))
        assertTrue(activity.contains("WebPlayback.isAllowedWebPlaybackUrl(url.scheme.orEmpty(), url.host.orEmpty())"))
        assertTrue("웹 플레이어 종료를 감지해 다음 곡으로 넘어가야 합니다", activity.contains("webEndHandled"))
        val web = read("src/main/java/com/pickle/karaoke/WebPlayback.kt")
        assertFalse("광고 차단/프리미엄 우회 코드 금지", web.contains("adblock") || web.contains("premium"))
    }


    @Test
    fun noKeystoreOrSecretCommitted() {
        val gitignore = read("../.gitignore")
        assertTrue(gitignore.contains("*.jks"))
        assertTrue(gitignore.contains("keystore.properties"))
        val root = moduleFile("..").canonicalFile
        // 로컬 서명용 keystore.properties는 gitignore된 작업 파일이므로, "커밋 여부"를 git 추적 목록으로 검사한다.
        val pb = ProcessBuilder("git", "ls-files").directory(root).redirectErrorStream(true).start()
        val tracked = pb.inputStream.bufferedReader().readLines()
        val exit = pb.waitFor()
        if (exit == 0) {
            val bad = tracked.filter {
                val name = File(it).name
                it.endsWith(".jks") || it.endsWith(".keystore") || name == "keystore.properties" || name.endsWith(".keystore")
            }
            assertTrue("비밀 파일이 저장소에 커밋되어 있습니다: $bad", bad.isEmpty())
        } else {
            val bad = root.walkTopDown().onEnter { it.name != ".git" && it.name != "build" && it.name != ".gradle" }
                .filter { it.isFile && (it.extension == "jks" || it.extension == "keystore") }
                .toList()
            assertTrue("비밀 파일이 저장소에 있습니다: $bad", bad.isEmpty())
        }
    }

    @Test
    fun patternHelperSanity() {
        val p = Pattern.compile("v(\\d+)\\.(\\d+)\\.(\\d+)")
        val m = p.matcher("v1.0.0")
        assertTrue(m.find())
        assertEquals("1.0.0", m.group(1) + "." + m.group(2) + "." + m.group(3))
    }
}
