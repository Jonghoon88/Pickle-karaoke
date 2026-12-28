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
        assertEquals(listOf("1", "4", "5", "6"), filtered.map { it.videoId })
    }

    @Test
    fun filterResultsKeepsKaraokeEvenWithNoiseWord() {
        val list = listOf(song("1", "직캠처럼 보이는 TJ 노래방 영상"))
        assertEquals(1, SearchQuery.filterResults(list, autoFilter = true).size)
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
