package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryLogicTest {

    private fun song(id: String, title: String = "곡 $id") = Song(videoId = id, title = title)

    // ---------------------------------------------------------- 즐겨찾기
    @Test
    fun toggleFavoriteAddsToFront() {
        val favs = LibraryLogic.toggleFavorite(emptyList(), song("a"))
        assertEquals(listOf("a"), favs.map { it.videoId })
        val favs2 = LibraryLogic.toggleFavorite(favs, song("b"))
        assertEquals(listOf("b", "a"), favs2.map { it.videoId })
    }

    @Test
    fun toggleFavoriteRemovesExisting() {
        val favs = listOf(song("b"), song("a"))
        val updated = LibraryLogic.toggleFavorite(favs, song("b"))
        assertEquals(listOf("a"), updated.map { it.videoId })
    }

    @Test
    fun toggleFavoriteRespectsCapacity() {
        var favs = emptyList<Song>()
        for (i in 1..5) favs = LibraryLogic.toggleFavorite(favs, song("id$i"), max = 3)
        assertEquals(3, favs.size)
        assertEquals(listOf("id5", "id4", "id3"), favs.map { it.videoId })
    }

    @Test
    fun toggleFavoriteIgnoresBlankId() {
        assertTrue(LibraryLogic.toggleFavorite(emptyList(), Song(videoId = "", title = "x")).isEmpty())
    }

    @Test
    fun removeFavoriteAndIsFavorite() {
        val favs = listOf(song("a"), song("b"))
        assertTrue(LibraryLogic.isFavorite(favs, "a"))
        assertFalse(LibraryLogic.isFavorite(favs, "z"))
        assertEquals(listOf("b"), LibraryLogic.removeFavorite(favs, "a").map { it.videoId })
    }

    // ---------------------------------------------------------- 최근 부른 곡
    @Test
    fun addRecentMovesToFrontAndDedupes() {
        var recent = emptyList<Song>()
        recent = LibraryLogic.addRecent(recent, song("a"))
        recent = LibraryLogic.addRecent(recent, song("b"))
        recent = LibraryLogic.addRecent(recent, song("c"))
        assertEquals(listOf("c", "b", "a"), recent.map { it.videoId })
        recent = LibraryLogic.addRecent(recent, song("a"))
        assertEquals(listOf("a", "c", "b"), recent.map { it.videoId })
        assertEquals(3, recent.size)
    }

    @Test
    fun addRecentRespectsCapacity() {
        var recent = emptyList<Song>()
        for (i in 1..40) recent = LibraryLogic.addRecent(recent, song("id$i"))
        assertEquals(LibraryLogic.MAX_RECENT, recent.size)
        assertEquals("id40", recent.first().videoId)
        assertEquals("id11", recent.last().videoId)
    }

    @Test
    fun addRecentIgnoresBlankId() {
        assertTrue(LibraryLogic.addRecent(emptyList(), Song(videoId = " ", title = "x")).isEmpty())
    }

    @Test
    fun clearRecentReturnsEmpty() {
        assertTrue(LibraryLogic.clearRecent().isEmpty())
    }

    // ---------------------------------------------------------- 이전 곡 스택
    @Test
    fun pushAndPopHistory() {
        var h = emptyList<Song>()
        h = LibraryLogic.pushHistory(h, song("a"))
        h = LibraryLogic.pushHistory(h, song("b"))
        assertEquals(listOf("b", "a"), h.map { it.videoId })
        val (rest, popped) = LibraryLogic.popHistory(h)
        assertEquals("b", popped?.videoId)
        assertEquals(listOf("a"), rest.map { it.videoId })
    }

    @Test
    fun pushHistoryDedupesSameSong() {
        var h = emptyList<Song>()
        h = LibraryLogic.pushHistory(h, song("a"))
        h = LibraryLogic.pushHistory(h, song("b"))
        h = LibraryLogic.pushHistory(h, song("a"))
        assertEquals(listOf("a", "b"), h.map { it.videoId })
    }

    @Test
    fun popHistoryOnEmptyReturnsNull() {
        val (rest, popped) = LibraryLogic.popHistory(emptyList())
        assertNull(popped)
        assertTrue(rest.isEmpty())
    }

    // ---------------------------------------------------------- Song · JSON
    @Test
    fun songSubtitleJoinsPresentFields() {
        val s = Song("id", "제목", "TJ노래방", 241, "", "TJ 52341")
        assertEquals("TJ 52341 · TJ노래방 · 04:01", s.subtitle())
        val minimal = Song("id", "제목")
        assertEquals("", minimal.subtitle())
        assertEquals("00:00", minimal.durationLabel)
    }

    @Test
    fun songJsonRoundTrip() {
        val list = listOf(
            Song("abc123", "응급실 - izi", "TJ노래방", 241, "https://img/abc", "TJ 52341"),
            Song("def456", "소주 한 잔", "금영노래방", 293),
        )
        val encoded = SongJson.encode(list)
        val decoded = SongJson.decode(encoded)
        assertEquals(list, decoded)
    }

    @Test
    fun songJsonDecodeHandlesBrokenOrEmpty() {
        assertTrue(SongJson.decode(null).isEmpty())
        assertTrue(SongJson.decode("").isEmpty())
        assertTrue(SongJson.decode("not json").isEmpty())
        assertTrue(SongJson.decode("""{"videoId":"x"}""").isEmpty())
        val mixed = """[{"videoId":"ok","title":"제목","durationSec":"12"},{"title":"id 없음"},null]"""
        val decoded = SongJson.decode(mixed)
        assertEquals(1, decoded.size)
        assertEquals("ok", decoded[0].videoId)
        assertEquals(12, decoded[0].durationSec)
    }

    @Test
    fun songJsonDecodeFillsDefaults() {
        val decoded = SongJson.decode("""[{"videoId":"v1"}]""")
        assertEquals(1, decoded.size)
        assertEquals("(제목 없음)", decoded[0].title)
        assertEquals(0, decoded[0].durationSec)
    }
}
