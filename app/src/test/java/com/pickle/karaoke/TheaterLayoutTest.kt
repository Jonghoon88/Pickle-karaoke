package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v1.0.9 `화면 크게 보기`(전체 영상 확장) 계약 테스트.
 * - 확장(`expanded = true`)이면 사이드바·오른쪽 패널·상단 헤더·진행 바·하단 컨트롤 도크·
 *   `바로 다음 예약곡` 바·플레이어 배지가 모두 숨고, 영상 위 오른쪽 위의 떠 있는
 *   `화면 복원` 버튼만 보인다.
 * - 확장(`expanded = false`)이면 모든 일반 크롬이 그대로 복원된다.
 * - 확장 중에는 여백이 0이 되어 16:9 영상이 화면 가장자리까지 꽉 찬다.
 */
class TheaterLayoutTest {

    private fun moduleFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("파일을 찾을 수 없습니다: $relative (cwd=${File("").absolutePath})")
    }

    private fun read(relative: String): String = moduleFile(relative).readText(Charsets.UTF_8)

    // ---------------------------------------------------------- 순수 레이아웃 정책
    @Test
    fun expandedHidesAllSurroundingChromeAndShowsOnlyFloatingRestore() {
        assertFalse(TheaterLayout.sidebarVisible(loginMode = false, expandedPlayer = true))
        assertFalse(TheaterLayout.rightPanelVisible(loginMode = false, expandedPlayer = true))
        assertFalse(TheaterLayout.topHeaderVisible(loginMode = false, expandedPlayer = true))
        assertFalse(TheaterLayout.dockVisible(loginMode = false, expandedPlayer = true))
        assertFalse(TheaterLayout.nextBarVisible(loginMode = false, expandedPlayer = true))
        assertFalse(TheaterLayout.progressVisible(loginMode = false, expandedPlayer = true))
        assertFalse(TheaterLayout.expandButtonVisible(loginMode = false, expandedPlayer = true))
        assertFalse(TheaterLayout.youtubeBadgeVisible(loginMode = false, expandedPlayer = true))
        assertFalse(TheaterLayout.songTagBadgeVisible(loginMode = false, expandedPlayer = true))
        assertFalse(TheaterLayout.switchEmbedVisible(loginMode = false, expandedPlayer = true))
        // 떠 있는 `화면 복원` 버튼만 보인다.
        assertTrue(TheaterLayout.floatingRestoreVisible(loginMode = false, expandedPlayer = true))
    }

    @Test
    fun restoredLayoutShowsAllNormalChromeAndHidesFloatingRestore() {
        assertTrue(TheaterLayout.sidebarVisible(loginMode = false, expandedPlayer = false))
        assertTrue(TheaterLayout.rightPanelVisible(loginMode = false, expandedPlayer = false))
        assertTrue(TheaterLayout.topHeaderVisible(loginMode = false, expandedPlayer = false))
        assertTrue(TheaterLayout.dockVisible(loginMode = false, expandedPlayer = false))
        assertTrue(TheaterLayout.nextBarVisible(loginMode = false, expandedPlayer = false))
        assertTrue(TheaterLayout.progressVisible(loginMode = false, expandedPlayer = false))
        assertTrue(TheaterLayout.expandButtonVisible(loginMode = false, expandedPlayer = false))
        assertTrue(TheaterLayout.youtubeBadgeVisible(loginMode = false, expandedPlayer = false))
        assertTrue(TheaterLayout.songTagBadgeVisible(loginMode = false, expandedPlayer = false))
        assertTrue(TheaterLayout.switchEmbedVisible(loginMode = false, expandedPlayer = false))
        assertFalse(TheaterLayout.floatingRestoreVisible(loginMode = false, expandedPlayer = false))
    }

    @Test
    fun defaultParameterIsNotExpanded() {
        // expandedPlayer를 생략한 이전 호출은 확장 아님으로 동작한다(하위 호환).
        assertTrue(TheaterLayout.dockVisible(loginMode = false))
        assertTrue(TheaterLayout.topHeaderVisible(loginMode = false))
        assertFalse(TheaterLayout.dockVisible(loginMode = true))
        assertFalse(TheaterLayout.floatingRestoreVisible(loginMode = false, expandedPlayer = false))
    }

    @Test
    fun loginModeTakesPrecedenceOverExpanded() {
        // 로그인 중에는 확장 상태여도 크롬은 숨기고, 떠 있는 복원 버튼은 보이지 않는다.
        for (expanded in listOf(false, true)) {
            assertFalse(TheaterLayout.floatingRestoreVisible(loginMode = true, expandedPlayer = expanded))
            assertFalse(TheaterLayout.sidebarVisible(loginMode = true, expandedPlayer = expanded))
            assertFalse(TheaterLayout.rightPanelVisible(loginMode = true, expandedPlayer = expanded))
            assertFalse(TheaterLayout.topHeaderVisible(loginMode = true, expandedPlayer = expanded))
            assertFalse(TheaterLayout.dockVisible(loginMode = true, expandedPlayer = expanded))
            assertFalse(TheaterLayout.nextBarVisible(loginMode = true, expandedPlayer = expanded))
            assertFalse(TheaterLayout.progressVisible(loginMode = true, expandedPlayer = expanded))
            assertFalse(TheaterLayout.expandButtonVisible(loginMode = true, expandedPlayer = expanded))
            assertFalse(TheaterLayout.songTagBadgeVisible(loginMode = true, expandedPlayer = expanded))
        }
    }

    @Test
    fun expandedZeroesPaddingsAndRestoresDefaults() {
        assertEquals(0, TheaterLayout.centerHorizontalPaddingDp(false, true))
        assertEquals(0, TheaterLayout.centerVerticalPaddingDp(false, true))
        assertEquals(0, TheaterLayout.playerCardTopMarginDp(false, true))
        assertEquals(0, TheaterLayout.webPlayerMarginDp(false, true))

        // 확장을 나가면 기본 여백으로 정확히 복원된다.
        assertEquals(14, TheaterLayout.centerHorizontalPaddingDp(false, false))
        assertEquals(12, TheaterLayout.centerVerticalPaddingDp(false, false))
        assertEquals(10, TheaterLayout.playerCardTopMarginDp(false, false))
        assertEquals(4, TheaterLayout.webPlayerMarginDp(false, false))

        // 로그인 모드 여백은 그대로다.
        assertEquals(4, TheaterLayout.centerHorizontalPaddingDp(true, false))
        assertEquals(4, TheaterLayout.centerVerticalPaddingDp(true, false))
        assertEquals(4, TheaterLayout.playerCardTopMarginDp(true, false))
        assertEquals(0, TheaterLayout.webPlayerMarginDp(true, false))
    }

    @Test
    fun floatingRestoreButtonTouchTargetIsAtLeast44Dp() {
        assertTrue(TheaterLayout.RESTORE_FLOATING_HEIGHT_DP >= 44)
    }

    // ---------------------------------------------------------- 레이아웃 XML 계약
    @Test
    fun layoutHasTopHeaderAndFloatingRestoreInsidePlayerCard() {
        val layout = read("src/main/res/layout/activity_main.xml")
        assertTrue("상단 헤더 id 누락", layout.contains("android:id=\"@+id/topHeader\""))
        assertTrue("떠 있는 화면 복원 버튼 id 누락", layout.contains("android:id=\"@+id/btnFloatingRestore\""))
        assertTrue(
            "topHeader는 플레이어 카드보다 위(헤더 행)에 있어야 합니다",
            layout.indexOf("@+id/topHeader") in 0 until layout.indexOf("@+id/playerCard")
        )
        val restoreBlock = layout.substringAfter("android:id=\"@+id/btnFloatingRestore\"").substringBefore("/>")
        assertTrue("복원 버튼은 영상 오른쪽 위에 떠야 합니다", restoreBlock.contains("android:layout_gravity=\"top|end\""))
        assertTrue(restoreBlock.contains("android:text=\"@string/restore_player\""))
        assertTrue(restoreBlock.contains("android:background=\"@drawable/bg_floating_restore\""))
        assertTrue(restoreBlock.contains("android:textColor=\"@color/white\""))
        assertTrue(restoreBlock.contains("android:clickable=\"true\""))
        assertTrue(restoreBlock.contains("android:visibility=\"gone\""))
        // 터치 목표 44dp 이상.
        val heightMatch = Regex("android:layout_height=\"(\\d+)dp\"").find(restoreBlock)
        assertTrue("복원 버튼 높이가 dp로 필요합니다", heightMatch != null)
        assertTrue(
            "복원 버튼 터치 목표가 44dp 이상이어야 합니다",
            (heightMatch?.groupValues?.get(1)?.toInt() ?: 0) >= 44
        )
        // 플레이어 카드(FrameLayout) 안, 하단 도크보다 위에 있다(카드의 마지막 자식).
        val cardStart = layout.indexOf("android:id=\"@+id/playerCard\"")
        val restorePos = layout.indexOf("android:id=\"@+id/btnFloatingRestore\"")
        val dockStart = layout.indexOf("android:id=\"@+id/dock\"")
        assertTrue(restorePos in 0 until dockStart)
        assertTrue(cardStart in 0 until restorePos)
    }

    @Test
    fun floatingRestoreDrawableIsTranslucentDarkPillWithWhiteBorder() {
        val bg = read("src/main/res/drawable/bg_floating_restore.xml")
        assertTrue("반투명 어두운 알약 배경이어야 합니다", bg.contains("#D916181D"))
        assertTrue("흰 테두리가 있어야 합니다", bg.contains("#CCFFFFFF"))
        assertTrue("둥근 알약이어야 합니다", bg.contains("android:radius=\"24dp\""))
        assertTrue("배경은 투명도를 가진 색이어야 합니다(알파 < FF)", Regex("#[0-9A-Fa-f]{2}16181D").let {
            val m = it.find(bg) ?: return@let false
            m.value.substring(1, 3).toInt(16) < 0xFF
        })
    }

    @Test
    fun expandedPlayerBackgroundIsEdgeToEdgeBlack() {
        val bg = read("src/main/res/drawable/bg_player_expanded.xml")
        assertTrue(bg.contains("@color/black"))
        assertFalse("확장 배경에는 모서리 둥글기가 없어야 합니다", bg.contains("corners"))
    }

    // ---------------------------------------------------------- MainActivity 계약
    @Test
    fun expandToggleUsesTheaterModeAndFloatingButtonRestores() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("btnExpandPlayer.setOnClickListener { setTheaterMode(!expandedPlayer) }"))
        assertTrue(activity.contains("btnFloatingRestore.setOnClickListener { setTheaterMode(false) }"))
        assertTrue(activity.contains("private fun setTheaterMode(expand: Boolean)"))
        assertTrue(activity.contains("private fun applyChromeLayout()"))
        val chrome = activity.substringAfter("private fun applyChromeLayout()").substringBefore("private fun showPage(")
        for (token in listOf(
            "topHeader.visibility = if (TheaterLayout.topHeaderVisible(login, expanded))",
            "dock.visibility = if (TheaterLayout.dockVisible(login, expanded))",
            "nextBar.visibility = if (TheaterLayout.nextBarVisible(login, expanded))",
            "playerProgress.visibility = if (TheaterLayout.progressVisible(login, expanded))",
            "btnFloatingRestore.visibility =",
            "TheaterLayout.floatingRestoreVisible(login, expanded)",
            "R.drawable.bg_player_expanded",
            "root.fitsSystemWindows",
            "btnExpandPlayer.text = getString(if (expanded) R.string.restore_player else R.string.expand_player)",
        )) {
            assertTrue("applyChromeLayout에 누락: $token", chrome.contains(token))
        }
    }

    @Test
    fun theaterModeEntersImmersiveFullscreenAndRestoresPreviousState() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val setTheater = activity.substringAfter("private fun setTheaterMode(expand: Boolean)").substringBefore("private fun applyExpandedPlayer()")
        assertTrue("확장 전 몰입 상태를 기억해야 합니다", setTheater.contains("immersiveBeforeExpand = immersive"))
        assertTrue("확장 진입 시 몰입형 전체화면으로 들어가야 합니다", setTheater.contains("applyImmersiveBars(true)"))
        assertTrue("확장 해제 시 이전 몰입 상태로 되돌려야 합니다", setTheater.contains("applyImmersiveBars(immersiveBeforeExpand)"))
        val setImmersive = activity.substringAfter("private fun applyImmersiveBars(on: Boolean)").substringBefore("private fun toggleImmersive()")
        assertTrue(setImmersive.contains("WindowCompat.setDecorFitsSystemWindows(window, false)"))
        assertTrue(setImmersive.contains("controller.hide(WindowInsetsCompat.Type.systemBars())"))
        assertTrue(setImmersive.contains("WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE"))
        // 포커스를 되찾으면 시스템 바를 다시 숨겨 전체 화면을 유지한다.
        val focus = activity.substringAfter("override fun onWindowFocusChanged(hasFocus: Boolean)").substringBefore("override fun onBackPressed()")
        assertTrue(focus.contains("expandedPlayer && immersive"))
        assertTrue(focus.contains("controller.hide(WindowInsetsCompat.Type.systemBars())"))
    }

    @Test
    fun backButtonAndLoginExitExpandModeGracefully() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val back = activity.substringAfter("override fun onBackPressed()").substringBefore("@Suppress(\"DEPRECATION\")")
        assertTrue(back.contains("if (expandedPlayer)"))
        assertTrue(back.contains("setTheaterMode(false)"))
        val login = activity.substringAfter("private fun openYouTubeLogin()").substringBefore("loginMode = true")
        assertTrue("로그인으로 전환할 때 확장 상태를 빠져나와야 합니다", login.contains("if (expandedPlayer) setTheaterMode(false)"))
    }

    // ---------------------------------------------------------- v1.0.13 진행 바 분리 · 컴팩트 도크
    @Test
    fun progressBarIsSeparateSlimRowBelowPlayerCardNotOverlay() {
        val layout = read("src/main/res/layout/activity_main.xml")
        val cardStart = layout.indexOf("android:id=\"@+id/playerCard\"")
        val cardEnd = layout.indexOf("</FrameLayout>", cardStart)
        val progressPos = layout.indexOf("android:id=\"@+id/playerProgress\"")
        val dockPos = layout.indexOf("android:id=\"@+id/dock\"")
        assertTrue("playerCard를 찾을 수 없습니다", cardStart >= 0 && cardEnd > cardStart)
        assertTrue(dockPos > cardEnd)
        assertFalse(
            "진행 바가 플레이어 카드(영상 위 오버레이) 안에 있으면 가사를 가립니다",
            layout.substring(cardStart, cardEnd).contains("@+id/playerProgress")
        )
        assertTrue("진행 바는 플레이어 카드 바로 바깥(닫는 태그 뒤)에 있어야 합니다", progressPos > cardEnd)
        assertTrue("진행 바는 도크보다 위에 있어야 합니다", progressPos in (cardEnd + 1) until dockPos)
        val progressOpenTag = layout.substring(progressPos).substringBefore(">")
        assertFalse(
            "오버레이용 layout_gravity=bottom이 남아 있으면 안 됩니다",
            progressOpenTag.contains("layout_gravity=\"bottom\"")
        )
        assertTrue("진행 바 줄은 전용 배경을 씁니다", progressOpenTag.contains("@drawable/bg_progress_row"))
        val heightMatch = Regex("android:layout_height=\"(\\d+)dp\"").find(progressOpenTag)
        assertTrue("진행 바 줄 높이가 dp로 필요합니다", heightMatch != null)
        val h = heightMatch!!.groupValues[1].toInt()
        assertTrue("진행 바 줄은 28~34dp 슬림이어야 합니다 (현재 ${h}dp)", h in 28..34)
        val row = layout.substring(progressPos, dockPos)
        assertTrue("진행 바 줄 안에 tvPos가 있어야 합니다", row.contains("@+id/tvPos"))
        assertTrue("진행 바 줄 안에 seekProgress가 있어야 합니다", row.contains("@+id/seekProgress"))
        assertTrue("진행 바 줄 안에 tvDur가 있어야 합니다", row.contains("@+id/tvDur"))
        // 영상 위 오버레이가 사라졌으므로 플레이어 카드의 마지막 자식은 떠 있는 화면 복원 버튼이다.
        val cardBlock = layout.substring(cardStart, cardEnd)
        assertTrue(cardBlock.lastIndexOf("@+id/btnFloatingRestore") > cardBlock.lastIndexOf("@+id/playerErrorOverlay"))
    }

    @Test
    fun dockAndNextBarAreCompactedToFitBydLandscapeHeight() {
        val layout = read("src/main/res/layout/activity_main.xml")
        val dockStart = layout.indexOf("android:id=\"@+id/dock\"")
        val nextStart = layout.indexOf("android:id=\"@+id/nextBar\"")
        val rightPanelStart = layout.indexOf("android:id=\"@+id/rightPanel\"")
        assertTrue(dockStart in 0 until nextStart)
        assertTrue(nextStart in 0 until rightPanelStart)
        val dockBlock = layout.substring(dockStart, nextStart)
        val dockOpenTag = dockBlock.substringBefore(">")
        assertTrue("도크 상단 여백은 6dp로 축소합니다", dockOpenTag.contains("android:layout_marginTop=\"6dp\""))
        assertTrue(
            "도크 상하 패딩은 5dp로 축소합니다",
            dockOpenTag.contains("android:paddingTop=\"5dp\"") && dockOpenTag.contains("android:paddingBottom=\"5dp\"")
        )
        assertFalse("도크 전체 8dp 패딩이 남아 있으면 안 됩니다", dockOpenTag.contains("android:padding=\"8dp\""))
        for (id in listOf("btnRestart", "btnPrev", "btnPlayPause", "btnNextPriority", "btnFavorite", "btnAutoNext")) {
            val block = dockBlock.substringAfter("android:id=\"@+id/$id\"").substringBefore("/>")
            assertTrue("$id 높이 36dp", block.contains("android:layout_height=\"36dp\""))
        }
        for (id in listOf("btnMicToggle", "btnMicTest")) {
            val block = dockBlock.substringAfter("android:id=\"@+id/$id\"").substringBefore("/>")
            assertTrue("$id 높이 34dp", block.contains("android:layout_height=\"34dp\""))
        }
        for (id in listOf("speed08", "speed09", "speed10", "speed11", "speed12")) {
            val block = dockBlock.substringAfter("android:id=\"@+id/$id\"").substringBefore("/>")
            assertTrue("$id 칩 높이 26dp", block.contains("android:layout_height=\"26dp\""))
        }
        val howling = dockBlock.substringAfter("android:id=\"@+id/btnHowling\"").substringBefore("/>")
        assertTrue("btnHowling 높이 26dp", howling.contains("android:layout_height=\"26dp\""))
        val nextBlock = layout.substring(nextStart, rightPanelStart)
        val nextOpenTag = nextBlock.substringBefore(">")
        assertTrue("nextBar 상단 여백은 6dp", nextOpenTag.contains("android:layout_marginTop=\"6dp\""))
        assertTrue(
            "nextBar 상하 패딩은 5dp",
            nextOpenTag.contains("android:paddingTop=\"5dp\"") && nextOpenTag.contains("android:paddingBottom=\"5dp\"")
        )
        val nextBtn = nextBlock.substringAfter("android:id=\"@+id/btnPlayNextNow\"").substringBefore("/>")
        assertTrue("바로 다음 예약곡 버튼 높이 36dp", nextBtn.contains("android:layout_height=\"36dp\""))
        // 세로 예산(진행 바 4+28 + 도크 6+10+36+38+30 + nextBar 6+10+내용≈40 = 약 208dp)이
        // v1.0.12의 고정 크롬(도크 8+16+40+44+38 + nextBar 8+16+내용≈42 ≈ 212dp)보다 작아야 한다.
        val progressHeight = 28
        val progressMargin = 4
        val dockHeight = 6 + 5 + 5 + 36 + (4 + 34) + (4 + 26)
        val nextBarHeight = 6 + 5 + 5 + 40
        val newFixedBudget = progressMargin + progressHeight + dockHeight + nextBarHeight
        val oldFixedBudget = (8 + 8 + 8 + 40 + 6 + 38 + 6 + 32) + (8 + 8 + 8 + 42)
        assertTrue(
            "새 고정 크롬 예산(${newFixedBudget}dp)이 이전(${oldFixedBudget}dp)보다 작아야 합니다",
            newFixedBudget < oldFixedBudget
        )
    }

    @Test
    fun stringsDefineRestoreButtonAndTheaterHint() {
        val strings = read("src/main/res/values/strings.xml")
        assertTrue(strings.contains("<string name=\"restore_player\">화면 복원</string>"))
        assertTrue(strings.contains("<string name=\"expand_player\">화면 크게 보기</string>"))
        assertTrue(strings.contains("<string name=\"theater_hint\">"))
        assertTrue(strings.contains("화면 복원"))
    }
}
