package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class KaraokeQueueTest {

    private fun song(id: String, title: String = "곡 $id") = Song(videoId = id, title = title)

    @Test
    fun addToEmptyQueue() {
        val q = KaraokeQueue.add(emptyList(), song("a"))
        assertEquals(1, q.size)
        assertEquals("a", q[0].videoId)
    }

    @Test
    fun addIgnoresDuplicateVideoId() {
        val q = listOf(song("a"))
        val q2 = KaraokeQueue.add(q, song("a", "다른 제목"))
        assertEquals(1, q2.size)
        assertEquals("곡 a", q2[0].title)
    }

    @Test
    fun addIgnoresBlankVideoId() {
        val q = KaraokeQueue.add(emptyList(), Song(videoId = "  ", title = "x"))
        assertTrue(q.isEmpty())
    }

    @Test
    fun addRespectsMaxCapacity() {
        var q = emptyList<Song>()
        for (i in 1..5) q = KaraokeQueue.add(q, song("id$i"), max = 3)
        assertEquals(3, q.size)
        assertEquals(listOf("id1", "id2", "id3"), q.map { it.videoId })
    }

    @Test
    fun addKeepsOrderOfReservations() {
        var q = emptyList<Song>()
        q = KaraokeQueue.add(q, song("a"))
        q = KaraokeQueue.add(q, song("b"))
        q = KaraokeQueue.add(q, song("c"))
        assertEquals(listOf("a", "b", "c"), q.map { it.videoId })
    }

    @Test
    fun removeAtValidIndex() {
        val q = listOf(song("a"), song("b"), song("c"))
        assertEquals(listOf("a", "c"), KaraokeQueue.removeAt(q, 1).map { it.videoId })
    }

    @Test
    fun removeAtInvalidIndexReturnsSameList() {
        val q = listOf(song("a"))
        assertSame(q, KaraokeQueue.removeAt(q, -1))
        assertSame(q, KaraokeQueue.removeAt(q, 5))
    }

    @Test
    fun moveUpSwapsWithPrevious() {
        val q = listOf(song("a"), song("b"), song("c"))
        assertEquals(listOf("a", "c", "b"), KaraokeQueue.moveUp(q, 2).map { it.videoId })
        assertEquals(listOf("b", "a", "c"), KaraokeQueue.moveUp(q, 1).map { it.videoId })
    }

    @Test
    fun moveUpAtTopOrOutOfRangeDoesNothing() {
        val q = listOf(song("a"), song("b"))
        assertSame(q, KaraokeQueue.moveUp(q, 0))
        assertSame(q, KaraokeQueue.moveUp(q, 9))
        assertSame(q, KaraokeQueue.moveUp(q, -1))
    }

    @Test
    fun popFirstReturnsHeadAndRest() {
        val q = listOf(song("a"), song("b"))
        val (rest, head) = KaraokeQueue.popFirst(q)
        assertEquals("a", head?.videoId)
        assertEquals(listOf("b"), rest.map { it.videoId })
    }

    @Test
    fun popFirstOnEmptyReturnsNull() {
        val (rest, head) = KaraokeQueue.popFirst(emptyList())
        assertNull(head)
        assertTrue(rest.isEmpty())
    }

    @Test
    fun nextReturnsFirstOrNull() {
        assertEquals("a", KaraokeQueue.next(listOf(song("a"), song("b")))?.videoId)
        assertNull(KaraokeQueue.next(emptyList()))
    }

    @Test
    fun clearEmptiesQueue() {
        assertTrue(KaraokeQueue.clear(listOf(song("a"))).isEmpty())
    }

    @Test
    fun containsChecksVideoId() {
        val q = listOf(song("a"))
        assertTrue(KaraokeQueue.contains(q, "a"))
        assertFalse(KaraokeQueue.contains(q, "b"))
    }
}
