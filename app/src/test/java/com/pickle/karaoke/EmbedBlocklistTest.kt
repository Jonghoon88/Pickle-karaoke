package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.6 임베드 차단 기억(`EmbedBlocklist`) · 자동 스킵 정책(`EmbedSkipPolicy`) 순수 로직 테스트.
 */
class EmbedBlocklistTest {

    private fun song(id: String, channel: String = "", channelId: String = "") =
        Song(videoId = id, title = "곡 $id", channel = channel, channelId = channelId)

    @Test
    fun recordFailureStoresVideoIdAndChannelCounts() {
        var bl = EmbedBlocklist.EMPTY
        assertTrue(bl.isEmpty())
        val s = song("vid1", "TJ노래방", "UC_tj")
        bl = EmbedBlocklist.recordFailure(bl, s)
        assertTrue(bl.isVideoBlocked("vid1"))
        assertTrue(bl.isVideoBlocked("  vid1  "))
        assertFalse(bl.isVideoBlocked("vid2"))
        assertTrue(bl.isChannelKnown(s))
        assertFalse("1회 실패는 반복 차단이 아니다", bl.isChannelRepeated(s))
        assertEquals(1, bl.failCountFor(s))
        assertTrue(bl.channelFails.containsKey(EmbedBlocklist.channelTitleKey("TJ노래방")))
        assertTrue(bl.channelFails.containsKey(EmbedBlocklist.channelIdKey("UC_tj")))
    }

    @Test
    fun secondFailureOfSameChannelIsRepeatedAndMatchesByTitleOrId() {
        var bl = EmbedBlocklist.EMPTY
        bl = EmbedBlocklist.recordFailure(bl, song("a1", "TJ노래방", "UC_tj"))
        bl = EmbedBlocklist.recordFailure(bl, song("a2", "TJ노래방", "UC_tj"))
        assertTrue(bl.isChannelRepeated(song("a3", "TJ노래방")))
        assertTrue(bl.isChannelRepeated(song("a3", "", "UC_tj")))
        // 대소문자/공백이 달라도 같은 채널 제목으로 본다.
        assertTrue(bl.isChannelRepeated(song("a3", " tj노래방 ")))
        assertEquals(1, bl.repeatedChannelCount())
        assertFalse(bl.isChannelRepeated(song("a3", "다른 채널", "UC_other")))
    }

    @Test
    fun recordFailureIsIdempotentForSameVideoIdAndKeepsLatestAtEnd() {
        var bl = EmbedBlocklist.EMPTY
        bl = EmbedBlocklist.recordFailure(bl, song("v1", "채널A"))
        bl = EmbedBlocklist.recordFailure(bl, song("v2", "채널A"))
        bl = EmbedBlocklist.recordFailure(bl, song("v1", "채널A"))
        assertEquals(listOf("v2", "v1"), bl.videoIds)
        assertEquals(3, bl.channelFails[EmbedBlocklist.channelTitleKey("채널A")])
    }

    @Test
    fun recordFailureIgnoresBlankVideoId() {
        val bl = EmbedBlocklist.recordFailure(EmbedBlocklist.EMPTY, song("   ", "채널"))
        assertTrue(bl.isEmpty())
    }

    @Test
    fun jsonRoundTripRestoresVideoIdsAndChannelFails() {
        var bl = EmbedBlocklist.EMPTY
        bl = EmbedBlocklist.recordFailure(bl, song("v1", "채널A", "UC_a"))
        bl = EmbedBlocklist.recordFailure(bl, song("v2", "채널B"))
        val json = EmbedBlocklist.toJson(bl)
        val back = EmbedBlocklist.fromJson(json)
        assertEquals(bl.videoIds, back.videoIds)
        assertEquals(bl.channelFails, back.channelFails)
        assertTrue(back.isVideoBlocked("v1"))
        assertTrue(back.isChannelKnown(song("v9", "채널B")))
        assertTrue(EmbedBlocklist.fromJson(null).isEmpty())
        assertTrue(EmbedBlocklist.fromJson("").isEmpty())
        assertTrue(EmbedBlocklist.fromJson("broken{").isEmpty())
    }

    @Test
    fun applyExcludesFailedVideoIdsAndRepeatedChannels() {
        var bl = EmbedBlocklist.EMPTY
        bl = EmbedBlocklist.recordFailure(bl, song("tj1", "TJ노래방"))
        bl = EmbedBlocklist.recordFailure(bl, song("tj2", "TJ노래방"))
        bl = EmbedBlocklist.recordFailure(bl, song("once", "한번실패채널"))
        val songs = listOf(
            song("tj1", "TJ노래방"),
            song("ok1", "좋은채널"),
            song("once", "한번실패채널"),
            song("ok2", "좋은채널2"),
            song("tj3", "TJ노래방"),
            song("ok4", "한번실패채널"),
            song("ok3", "좋은채널3"),
        )
        val out = EmbedBlocklist.apply(songs, bl)
        // 실패 영상·반복 실패 채널(tj)은 제외되고, 1회 실패 채널은 맨 뒤로 후순위 배치된다.
        assertEquals(listOf("ok1", "ok2", "ok3", "ok4"), out.map { it.videoId })
        assertFalse(out.any { it.videoId == "tj1" || it.videoId == "tj2" || it.videoId == "tj3" || it.videoId == "once" })
    }

    @Test
    fun applyWithoutBlocklistReturnsSameList() {
        val songs = listOf(song("a"), song("b"))
        assertEquals(songs, EmbedBlocklist.apply(songs, EmbedBlocklist.EMPTY))
    }

    @Test
    fun countHiddenCountsOnlyExcludedItemsNotDeprioritized() {
        var bl = EmbedBlocklist.EMPTY
        bl = EmbedBlocklist.recordFailure(bl, song("v1", "채널A"))
        bl = EmbedBlocklist.recordFailure(bl, song("v2", "채널A"))
        bl = EmbedBlocklist.recordFailure(bl, song("v3", "한번채널"))
        val songs = listOf(song("v1", "채널A"), song("v2", "채널A"), song("v3x", "한번채널"), song("ok", "좋은채널"))
        // v1·v2는 실패 영상 ID + 반복 실패 채널로 숨김, v3x는 같은 채널이지만 다른 영상이라 후순위만(숨김 아님).
        assertEquals(2, EmbedBlocklist.countHidden(songs, bl))
        assertEquals(0, EmbedBlocklist.countHidden(songs, EmbedBlocklist.EMPTY))
    }

    @Test
    fun storageCapsKeepListBounded() {
        var bl = EmbedBlocklist.EMPTY
        repeat(EmbedBlocklist.MAX_VIDEO_IDS + 5) { i ->
            bl = EmbedBlocklist.recordFailure(bl, song("vid$i", "채널$i"))
        }
        assertEquals(EmbedBlocklist.MAX_VIDEO_IDS, bl.videoIds.size)
        assertFalse("가장 오래된 항목부터 밀려난다", bl.isVideoBlocked("vid0"))
        assertTrue(bl.isVideoBlocked("vid" + (EmbedBlocklist.MAX_VIDEO_IDS + 4)))
        assertTrue(bl.channelFails.size <= EmbedBlocklist.MAX_CHANNEL_KEYS)
    }

    @Test
    fun embedBlockedErrorCodesAre101And150And153() {
        assertTrue(EmbedSkipPolicy.isEmbedBlockedError(101))
        assertTrue(EmbedSkipPolicy.isEmbedBlockedError(150))
        assertTrue(EmbedSkipPolicy.isEmbedBlockedError(153))
        assertFalse(EmbedSkipPolicy.isEmbedBlockedError(100))
        assertFalse(EmbedSkipPolicy.isEmbedBlockedError(2))
        assertFalse(EmbedSkipPolicy.isEmbedBlockedError(5))
    }

    @Test
    fun autoSkipLimitIsFive() {
        assertEquals(5, EmbedSkipPolicy.MAX_AUTO_SKIPS)
        assertTrue(EmbedSkipPolicy.canAutoSkip(0))
        assertTrue(EmbedSkipPolicy.canAutoSkip(4))
        assertFalse(EmbedSkipPolicy.canAutoSkip(5))
        assertFalse(EmbedSkipPolicy.canAutoSkip(6))
        assertEquals("임베드 차단 영상이라 다음 반주로 자동 전환했습니다", EmbedSkipPolicy.AUTO_SKIP_TOAST)
    }

    @Test
    fun nextCandidatePicksNextUnblockedAfterCurrent() {
        val songs = listOf(song("a", "채널A"), song("b", "채널B"), song("c", "채널C"))
        val bl = EmbedBlocklist.recordFailure(EmbedBlocklist.EMPTY, songs[0])
        val next = EmbedSkipPolicy.nextCandidate(songs[0], songs, setOf("a"), bl)
        assertEquals("b", next?.videoId)
    }

    @Test
    fun nextCandidateSkipsTriedVideoAndRepeatedChannelAndWrapsAround() {
        val songs = listOf(
            song("a", "TJ노래방"),
            song("b", "채널B"),
            song("c", "TJ노래방"),
            song("d", "채널D"),
        )
        var bl = EmbedBlocklist.recordFailure(EmbedBlocklist.EMPTY, song("t1", "TJ노래방"))
        bl = EmbedBlocklist.recordFailure(bl, song("t2", "TJ노래방"))
        // 'd'(마지막)에서 실패하면 앞으로 돌아가 'b'를 고른다('c'는 반복 실패 채널).
        val next = EmbedSkipPolicy.nextCandidate(songs[3], songs, setOf("d", "a"), bl)
        assertEquals("b", next?.videoId)
        // 모두 시도했으면 null.
        assertNull(EmbedSkipPolicy.nextCandidate(songs[3], songs, setOf("a", "b", "c", "d"), bl))
        // 후보가 비었으면 null.
        assertNull(EmbedSkipPolicy.nextCandidate(songs[0], emptyList(), emptySet(), bl))
    }

    @Test
    fun nextCandidateStartsAtFirstWhenCurrentNotInResults() {
        val songs = listOf(song("a", "채널A"), song("b", "채널B"))
        val bl = EmbedBlocklist.recordFailure(EmbedBlocklist.EMPTY, song("outside", "다른채널"))
        assertEquals("a", EmbedSkipPolicy.nextCandidate(song("outside"), songs, setOf("outside"), bl)?.videoId)
        val onlyOne = listOf(song("a", "채널A"))
        assertNull(EmbedSkipPolicy.nextCandidate(song("a"), onlyOne, setOf("a"), EmbedBlocklist.EMPTY))
    }
}
