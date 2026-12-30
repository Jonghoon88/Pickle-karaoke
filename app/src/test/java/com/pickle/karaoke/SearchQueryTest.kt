package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryTest {

    private fun song(id: String, title: String, channel: String = "") =
        Song(videoId = id, title = title, channel = channel)

    @Test
    fun buildQueryAppendsChipKeyword() {
        assertEquals("응급실 TJ 노래방", SearchQuery.buildQuery("응급실", SearchQuery.Chip.TJ, autoFilter = false))
        assertEquals("응급실 금영 노래방", SearchQuery.buildQuery("응급실", SearchQuery.Chip.KY, autoFilter = false))
        assertEquals("응급실 MR 반주", SearchQuery.buildQuery("응급실", SearchQuery.Chip.MR, autoFilter = false))
        assertEquals("yesterday karaoke", SearchQuery.buildQuery("yesterday", SearchQuery.Chip.POP, autoFilter = false))
    }

    @Test
    fun buildQueryWithoutChipAndFilterOffKeepsRawTrimmed() {
        assertEquals("응급실", SearchQuery.buildQuery("  응급실  ", null, autoFilter = false))
    }

    @Test
    fun buildQueryAutoFilterAddsKaraokeWhenNoSignal() {
        assertEquals("응급실 노래방", SearchQuery.buildQuery("응급실", null, autoFilter = true))
    }

    @Test
    fun buildQueryAutoFilterDoesNotDuplicateKaraokeSignal() {
        // TJ 칩의 'TJ 노래방'에 이미 노래방 신호가 있으니 더 붙이지 않는다
        assertEquals("응급실 TJ 노래방", SearchQuery.buildQuery("응급실", SearchQuery.Chip.TJ, autoFilter = true))
        assertEquals("응급실 MR 반주", SearchQuery.buildQuery("응급실", SearchQuery.Chip.MR, autoFilter = true))
        assertEquals("내가 노래방 갈게", SearchQuery.buildQuery("내가 노래방 갈게", null, autoFilter = true))
    }

    @Test
    fun unifiedChipIsDefaultAndAddsOnlyKaraokeKeyword() {
        // 기본 선택은 통합(ALL)이다
        assertEquals(SearchQuery.Chip.ALL, SearchQuery.DEFAULT_CHIP)
        assertEquals("통합", SearchQuery.DEFAULT_CHIP.label)
        assertTrue(SearchQuery.DEFAULT_CHIP.suffix.isEmpty())
        // 통합 모드에서는 TJ/금영 브랜드 접미사를 붙이지 않고 "<검색어> 노래방"만 만든다
        assertEquals("응급실 노래방", SearchQuery.buildQuery("응급실", SearchQuery.DEFAULT_CHIP, autoFilter = true))
        assertEquals("응급실", SearchQuery.buildQuery("응급실", SearchQuery.DEFAULT_CHIP, autoFilter = false))
        // 이미 노래방/반주 신호가 있으면 검색어 그대로
        assertEquals("응급실 노래방", SearchQuery.buildQuery("응급실 노래방", SearchQuery.Chip.ALL, autoFilter = true))
        assertEquals("임영웅 MR", SearchQuery.buildQuery("임영웅 MR", SearchQuery.Chip.ALL, autoFilter = true))
        assertEquals("아이유 금영", SearchQuery.buildQuery("아이유 금영", SearchQuery.Chip.ALL, autoFilter = true))
        assertEquals("yesterday karaoke", SearchQuery.buildQuery("yesterday karaoke", SearchQuery.Chip.ALL, autoFilter = true))
        assertEquals("그 노래 반주", SearchQuery.buildQuery("그 노래 반주", SearchQuery.Chip.ALL, autoFilter = true))
        // 통합 결과에는 TJ·금영·MR·가사 영상이 함께 남는다
        assertFalse(SearchQuery.buildQuery("응급실", SearchQuery.Chip.ALL, autoFilter = true).lowercase().contains("tj"))
        assertFalse(SearchQuery.buildQuery("응급실", SearchQuery.Chip.ALL, autoFilter = true).contains("금영"))
    }

    @Test
    fun buildQueryBlankRawReturnsEmpty() {
        assertEquals("", SearchQuery.buildQuery("   ", SearchQuery.Chip.TJ, autoFilter = true))
        assertEquals("", SearchQuery.buildQuery("", null, autoFilter = true))
    }

    @Test
    fun hasKaraokeSignalDetectsVariousKeywords() {
        assertTrue(SearchQuery.hasKaraokeSignal("응급실 TJ 노래방"))
        assertTrue(SearchQuery.hasKaraokeSignal("금영노래방 46218"))
        assertTrue(SearchQuery.hasKaraokeSignal("IU - Good day (Karaoke ver.)"))
        assertTrue(SearchQuery.hasKaraokeSignal("가수 - 곡 MR"))
        assertTrue(SearchQuery.hasKaraokeSignal("Off Vocal Instrumental"))
        assertFalse(SearchQuery.hasKaraokeSignal("아이유 라이브 콘서트"))
    }

    @Test
    fun hasNoiseSignalDetectsFancamAndDancePractice() {
        assertTrue(SearchQuery.hasNoiseSignal("직캠 4K"))
        assertTrue(SearchQuery.hasNoiseSignal("Dance Practice Mirror"))
        assertTrue(SearchQuery.hasNoiseSignal("컴백 티저"))
        assertTrue(SearchQuery.hasNoiseSignal("Official Music Video"))
        assertFalse(SearchQuery.hasNoiseSignal("응급실 노래방"))
    }

    @Test
    fun filterResultsOffKeepsEverything() {
        val list = listOf(song("1", "직캠"), song("2", "응급실 TJ 노래방"))
        assertEquals(list, SearchQuery.filterResults(list, autoFilter = false))
    }

    @Test
    fun filterResultsOnKeepsKaraokeAndRemovesNoise() {
        val list = listOf(
            song("1", "응급실 - izi (TJ 노래방)"),
            song("2", "응급실 직캠 4K"),
            song("3", "응급실 Dance Practice"),
            song("4", "응급실 - 금영노래방 46218"),
            song("5", "응급실 (MR 반주)"),
            song("6", "응급실 라이브"),
        )
        val filtered = SearchQuery.filterResults(list, autoFilter = true)
        // 엄격 화이트리스트: 노래방 신호가 없는 "응급실 라이브"(6)는 제외된다
        assertEquals(listOf("1", "4", "5"), filtered.map { it.videoId })
    }

    @Test
    fun noiseWordIsBlockedEvenWithBrandUnlessOfficialChannel() {
        // v1.0.11: 비반주 노이즈(직캠 등)는 TJ 브랜드가 있어도 공식 채널이 아니면 차단한다.
        val nonOfficial = listOf(song("1", "직캠처럼 보이는 TJ 노래방 영상", "개인채널"))
        assertEquals(emptyList<String>(), SearchQuery.filterResults(nonOfficial, autoFilter = true).map { it.videoId })
        // 공식 TJ 채널 영상은 노이즈 단어가 있어도 예외로 유지한다.
        val official = listOf(song("2", "직캠처럼 보이는 내눈물모아", "TJ노래방 공식 유튜브채널"))
        assertEquals(listOf("2"), SearchQuery.filterResults(official, autoFilter = true).map { it.videoId })
        // 이니셜만 있는 개인 채널(`DJ KY`)은 공식 채널로 보지 않는다.
        assertFalse(SearchQuery.isOfficialChannel("DJ KY"))
        assertTrue(SearchQuery.isOfficialChannel("KY Karaoke"))
        assertTrue(SearchQuery.isOfficialChannel("TJ노래방 공식 유튜브채널"))
        val personalKy = listOf(song("3", "김상민 - You 노래방 커버", "DJ KY"))
        assertEquals(emptyList<String>(), SearchQuery.filterResults(personalKy, autoFilter = true).map { it.videoId })
    }

    @Test
    fun strictFilterDropsLyricsPlainVocalCoverLiveAndNoiseVideos() {
        val list = listOf(
            song("lyrics", "서지원 - 내 눈물 모아 [가사/Lyrics]", "웅키"),
            song("lyrics2", "서지원 - 내 눈물 모아 (가사/lyrics)", "웅키"),
            song("plain", "서지원 - 내 눈물 모아"),
            song("audio", "서지원 - 내 눈물 모아 (Official Audio)"),
            song("cover", "내눈물모아 커버"),
            song("live", "서지원 내눈물모아 라이브"),
            song("cover2", "내눈물모아 Cover"),
            song("bulleo", "내눈물모아 불러보았습니다"),
            song("short", "내눈물모아 #shorts"),
            song("playlist", "내눈물모아 1시간 플레이리스트"),
            song("eunsung", "[은성반주기] 내눈물모아 - 서지원 /악보/MR/가사", "은성반주기"),
        )
        val filtered = SearchQuery.filterResults(list, autoFilter = true)
        assertEquals(listOf("eunsung"), filtered.map { it.videoId })
    }

    @Test
    fun strictWhitelistKeepsCoreAccompanimentSignalsAndShadowsPlainKaraokeOnly() {
        val list = listOf(
            song("tj", "내눈물모아 - 서지원 (TJ 노래방)"),
            song("ky", "내눈물모아 - 서지원 (금영노래방 46218)"),
            song("kybrand", "내눈물모아 - 서지원 (KY 82103)"),
            song("mr", "내눈물모아 - 서지원 (MR)"),
            song("karaoke", "내눈물모아 - 서지원 (Karaoke ver.)"),
            song("inst", "내눈물모아 - 서지원 (Instrumental)"),
            song("offvocal", "내눈물모아 - 서지원 (Off Vocal)"),
            song("banju", "내눈물모아 - 서지원 (반주)"),
            song("banjugi", "[은성반주기] 내눈물모아 - 서지원 /악보/MR/가사"),
            song("channelBanjugi", "내눈물모아 - 서지원", "은성반주기"),
            song("room", "내눈물모아 - 서지원 노래방"),
            song("garaoke", "내눈물모아 가라오케"),
            song("singalong", "내눈물모아 싱어롱"),
            song("practice", "내눈물모아 노래연습"),
            song("instAbbr", "내눈물모아 (inst)"),
        )
        val filtered = SearchQuery.filterResults(list, autoFilter = true)
        val expectedCore = setOf(
            "tj", "ky", "kybrand", "mr", "karaoke", "inst", "offvocal",
            "banju", "banjugi", "channelBanjugi", "instAbbr",
        )
        assertEquals(expectedCore, filtered.map { it.videoId }.toSet())
        // Tier 1/2가 있으면 단순 `노래방`·가라오케·싱어롱(Tier 3)만 남은 애매한 영상은 제외된다.
        assertFalse(filtered.any { it.videoId in setOf("room", "garaoke", "singalong", "practice") })
        // `연습`은 새 비반주 노이즈로 차단된다.
        assertTrue(SearchQuery.hasNoiseSignal("내눈물모아 노래연습"))
    }

    @Test
    fun priorityRankingOrderIsBrandThenAccompanimentThenOtherKaraokeStable() {
        val list = listOf(
            song("other1", "내눈물모아 노래방"),
            song("mr1", "내눈물모아 MR 반주"),
            song("tj1", "내눈물모아 - 서지원 (TJ 52341)"),
            song("other2", "내눈물모아 가라오케"),
            song("eunsung", "[은성반주기] 내눈물모아 - 서지원 /악보/MR/가사"),
            song("ky1", "내눈물모아 - 서지원 (금영 46218)"),
            song("karaoke", "내눈물모아 Karaoke"),
            song("tj2", "내눈물모아 - 서지원 TJ노래방 11111"),
        )
        val filtered = SearchQuery.filterResults(list, autoFilter = true)
        // Tier 1/2가 있으므로 단순 노래방·가라오케(Tier 3: other1, other2)는 제외된다.
        assertEquals(
            listOf("tj1", "ky1", "tj2", "mr1", "eunsung", "karaoke"),
            filtered.map { it.videoId }
        )
    }

    @Test
    fun instAndKySignalsUseWordBoundarySoInstagramInsteadLuckyDoNotMatch() {
        assertFalse(SearchQuery.hasKaraokeSignal("Instagram에서 본 영상"))
        assertFalse(SearchQuery.hasKaraokeSignal("내눈물모아 Instagram"))
        assertFalse(SearchQuery.hasKaraokeSignal("instead of this"))
        assertFalse(SearchQuery.hasKaraokeSignal("Lucky Day"))
        assertFalse(SearchQuery.hasKaraokeSignal("Whisky"))
        assertTrue(SearchQuery.hasKaraokeSignal("내눈물모아 (inst)"))
        assertTrue(SearchQuery.hasKaraokeSignal("내눈물모아 Inst."))
        assertTrue(SearchQuery.hasKaraokeSignal("내눈물모아 KY 82103"))
        val list = listOf(
            song("ig", "내눈물모아 Instagram", "웅키"),
            song("inst", "내눈물모아 (inst)", "채널"),
        )
        assertEquals(listOf("inst"), SearchQuery.filterResults(list, autoFilter = true).map { it.videoId })
    }

    @Test
    fun strictFilterFallsBackToLooseListWhenZeroWhitelistMatches() {
        val list = listOf(
            song("plain1", "서지원 - 내 눈물 모아"),
            song("plain2", "서지원 - 내 눈물 모아 (Official Audio)"),
            song("noise", "서지원 - 내 눈물 모아 직캠"),
        )
        // 엄격 화이트리스트는 0곡이지만 기존 느슨한 필터(신호 없음 + 노이즈 없음)는 2곡을 남긴다
        val filtered = SearchQuery.filterResults(list, autoFilter = true)
        assertEquals(listOf("plain1", "plain2"), filtered.map { it.videoId })
    }

    @Test
    fun noiseWordsAreExcludedEvenWithStrongSignalUnlessOfficialChannel() {
        val list = listOf(
            song("weak", "내눈물모아 연주 직캠"),
            song("weak2", "내눈물모아 피아노 연주 1시간 모음"),
            song("strong", "내눈물모아 (Instrumental)"),
            song("strong2", "내눈물모아 반주기 라이브"),
            song("official", "내눈물모아 반주기 라이브", "TJ노래방 공식 유튜브채널"),
        )
        // 라이브·직캠 같은 강한 노이즈는 반주기 신호가 있어도 차단, 공식 TJ 채널만 예외.
        assertEquals(listOf("official", "strong"), SearchQuery.filterResults(list, autoFilter = true).map { it.videoId })
        assertTrue(SearchQuery.hasNoiseSignal("가사/lyrics"))
        assertTrue(SearchQuery.hasNoiseSignal("[가사/Lyrics]"))
        assertTrue(SearchQuery.hasNoiseSignal("cover"))
        assertTrue(SearchQuery.hasNoiseSignal("불러보았"))
        assertTrue(SearchQuery.hasNoiseSignal("1시간"))
        assertTrue(SearchQuery.hasNoiseSignal("모음"))
        assertTrue(SearchQuery.hasNoiseSignal("플레이리스트"))
        assertTrue(SearchQuery.hasNoiseSignal("playlist"))
        assertTrue(SearchQuery.hasNoiseSignal("라이브"))
        assertFalse(SearchQuery.hasNoiseSignal("discover"))
    }

    @Test
    fun detectTagFindsTjNumber() {
        assertEquals("TJ 52341", SearchQuery.detectTag("사랑을 늘 도망가 - 임영웅 (TJ 52341)", "채널"))
        assertEquals("TJ 46218", SearchQuery.detectTag("응급실 TJ-46218", ""))
        assertEquals("TJ 12345", SearchQuery.detectTag("그냥 제목", "TJ노래방 12345"))
    }

    @Test
    fun detectTagFindsKyNumber() {
        assertEquals("금영 46218", SearchQuery.detectTag("응급실 - izi (금영 46218)", ""))
        assertEquals("금영 82103", SearchQuery.detectTag("소주 한 잔 KY 82103", "금영노래방"))
    }

    @Test
    fun detectTagReturnsEmptyWhenNone() {
        assertEquals("", SearchQuery.detectTag("그냥 노래", "YouTube"))
        assertEquals("", SearchQuery.detectTag("", ""))
    }

    @Test
    fun tagKindClassifiesBadges() {
        assertEquals("tj", SearchQuery.tagKind("TJ 52341"))
        assertEquals("ky", SearchQuery.tagKind("금영 46218"))
        assertEquals("mr", SearchQuery.tagKind("MR 00123"))
        assertEquals("", SearchQuery.tagKind(""))
    }

    @Test
    fun regressionKaraokeVlogAndCoverFromYouSearchAreExcluded() {
        val list = listOf(
            song("vlog", "회식때 처음으로 노래방에 가보았다. (김상민 you)", "최형순Sing it"),
            song("cover", "김상민 - You 노래방 커버", "채널"),
            song("good", "[멜로디제거] 내 눈물 모아 - 서지원 (KY.4011) / KY Karaoke", "KY Karaoke"),
        )
        assertEquals(listOf("good"), SearchQuery.filterResults(list, autoFilter = true).map { it.videoId })
        assertTrue(SearchQuery.hasHardNoiseSignal("회식때 처음으로 노래방에 가보았다. (김상민 you)"))
        assertTrue(SearchQuery.hasHardNoiseSignal("김상민 - You 노래방 커버"))
        // 두 영상 모두 노이즈만 있고 단독으로 필터에 통과하면 안 된다.
        assertTrue(
            SearchQuery.filterResults(listOf(list[0]), autoFilter = true).isEmpty()
        )
        assertTrue(
            SearchQuery.filterResults(listOf(list[1]), autoFilter = true).isEmpty()
        )
    }

    @Test
    fun kyDotNumberAndMelodyRemovedTitlePassesAtTopTier() {
        val title = "[멜로디제거] 내 눈물 모아 - 서지원 (KY.4011) / KY Karaoke"
        assertEquals("금영 4011", SearchQuery.detectTag(title, "KY Karaoke"))
        val list = listOf(
            song("mr", "내눈물모아 - 서지원 (MR 반주)"),
            song("ky4011", title, "KY Karaoke"),
            song("plain", "내눈물모아 - 서지원 노래방"),
        )
        val filtered = SearchQuery.filterResults(list, autoFilter = true)
        assertEquals(listOf("ky4011", "mr"), filtered.map { it.videoId })
    }

    @Test
    fun eunsungAccompanimentWithLyricsLabelPasses() {
        val title = "[은성반주기] 내눈물모아 - 서지원 /악보/MR/가사"
        val list = listOf(song("eunsung", title, "은성반주기"))
        assertEquals(listOf("eunsung"), SearchQuery.filterResults(list, autoFilter = true).map { it.videoId })
        assertTrue(SearchQuery.hasSoftNoiseSignal(title))
        assertFalse(SearchQuery.hasHardNoiseSignal(title))
    }

    @Test
    fun officialTjChannelSongPassesAtTopTier() {
        val channel = "TJ노래방 공식 유튜브채널"
        assertTrue(SearchQuery.isOfficialChannel(channel))
        val list = listOf(
            song("mr", "내눈물모아 - 서지원 (MR)"),
            song("tjOfficial", "내 눈물 모아 - 서지원", channel),
            song("weak", "내눈물모아 - 서지원 노래방"),
        )
        val filtered = SearchQuery.filterResults(list, autoFilter = true)
        assertEquals(listOf("tjOfficial", "mr"), filtered.map { it.videoId })
    }

    @Test
    fun coreTierShadowsPlainKaraokeOnlyVideos() {
        val withCore = listOf(
            song("weak", "You - 김상민 노래방"),
            song("tj", "You - 김상민 (TJ 52341)"),
        )
        assertEquals(listOf("tj"), SearchQuery.filterResults(withCore, autoFilter = true).map { it.videoId })
        // Tier 1/2가 없으면 단순 `노래방` 영상도 유지된다.
        val noCore = listOf(song("weak", "You - 김상민 노래방"))
        assertEquals(listOf("weak"), SearchQuery.filterResults(noCore, autoFilter = true).map { it.videoId })
    }

    @Test
    fun strengthenedNoiseWordsAreAllBlocked() {
        val hardWords = listOf(
            "노래방에", "노래방에서", "노래방서", "가보았다", "가봤다", "회식", "커버",
            "불러보았다", "불러봤다", "불러봄", "열창", "라이브", "리액션", "브이로그",
            "코노", "코인노래방", "후기", "챌린지", "직캠", "콘서트", "쇼츠", "일반인",
            "보컬", "강의", "레슨", "연습", "떼창", "듀엣",
            "cover", "live", "reaction", "vlog", "challenge", "shorts", "duet",
        )
        for (w in hardWords) {
            val title = "내눈물모아 TJ노래방 $w"
            assertTrue("하드 노이즈 '$w' 감지", SearchQuery.hasNoiseSignal(title))
            assertTrue(
                "하드 노이즈 '$w'는 TJ 브랜드가 있어도 차단되어야 한다",
                SearchQuery.filterResults(listOf(song("x", title)), autoFilter = true).isEmpty()
            )
        }
        val softWords = listOf("가사", "듣기", "lyrics")
        for (w in softWords) {
            assertTrue(SearchQuery.hasSoftNoiseSignal("내눈물모아 노래방 $w"))
            assertTrue(
                "약한 노이즈 '$w'는 단순 노래방 신호만 있으면 차단",
                SearchQuery.filterResults(listOf(song("x", "내눈물모아 노래방 $w")), autoFilter = true).isEmpty()
            )
            // 핵심 반주 신호(MR·반주기)와 함께면 정품 반주 제목으로 허용.
            assertEquals(
                listOf("x"),
                SearchQuery.filterResults(listOf(song("x", "내눈물모아 MR 반주 $w")), autoFilter = true)
                    .map { it.videoId }
            )
        }
    }

    @Test
    fun zeroResultFallbackNeverLetsNoiseThrough() {
        val allNoise = listOf(
            song("cover", "서지원 - 내 눈물 모아 커버"),
            song("live", "서지원 - 내 눈물 모아 라이브"),
            song("vlog", "회식때 처음으로 노래방에 가보았다."),
        )
        assertTrue(SearchQuery.filterResults(allNoise, autoFilter = true).isEmpty())
        val mixed = allNoise + song("plain", "서지원 - 내 눈물 모아")
        assertEquals(listOf("plain"), SearchQuery.filterResults(mixed, autoFilter = true).map { it.videoId })
    }

    @Test
    fun asciiNoiseTokensUseWordBoundary() {
        assertFalse(SearchQuery.hasNoiseSignal("discover"))
        assertFalse(SearchQuery.hasNoiseSignal("Olive Tree"))
        assertFalse(SearchQuery.hasNoiseSignal("Alive"))
        assertFalse(SearchQuery.hasNoiseSignal("Deliver"))
        assertTrue(SearchQuery.hasNoiseSignal("Cover"))
        assertTrue(SearchQuery.hasNoiseSignal("Live"))
        assertTrue(SearchQuery.hasNoiseSignal("Reaction"))
        assertTrue(SearchQuery.hasNoiseSignal("Vlog"))
        assertTrue(SearchQuery.hasNoiseSignal("Challenge"))
    }

    @Test
    fun offVocalIsNotVocalNoiseAndTaejinBrandIsDetected() {
        assertFalse(SearchQuery.hasHardNoiseSignal("내눈물모아 (Off Vocal)"))
        assertTrue(SearchQuery.hasHardNoiseSignal("내눈물모아 여성 보컬"))
        assertEquals("TJ 52341", SearchQuery.detectTag("내눈물모아 태진 52341", ""))
        assertTrue(SearchQuery.hasKaraokeSignal("내눈물모아 태진 52341"))
        assertFalse(SearchQuery.hasKaraokeSignal("태진아 - 옥경이"))
    }
}
