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
    fun filterResultsKeepsKaraokeEvenWithNoiseWord() {
        val list = listOf(song("1", "직캠처럼 보이는 TJ 노래방 영상"))
        assertEquals(1, SearchQuery.filterResults(list, autoFilter = true).size)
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
    fun strictWhitelistKeepsAllKaraokeAndAccompanimentSignals() {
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
        assertEquals(list.map { it.videoId }.toSet(), filtered.map { it.videoId }.toSet())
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
        assertEquals(
            listOf("tj1", "ky1", "tj2", "mr1", "eunsung", "karaoke", "other1", "other2"),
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
    fun noiseWordsAreExcludedWhenOnlyWeakSignalPresentButKeptWithStrongSignal() {
        val list = listOf(
            song("weak", "내눈물모아 연주 직캠"),
            song("weak2", "내눈물모아 피아노 연주 1시간 모음"),
            song("strong", "내눈물모아 (Instrumental)"),
            song("strong2", "내눈물모아 반주기 라이브"),
        )
        assertEquals(listOf("strong", "strong2"), SearchQuery.filterResults(list, autoFilter = true).map { it.videoId })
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
}
