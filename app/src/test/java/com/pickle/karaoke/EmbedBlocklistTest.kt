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
        val s = song("vid1", "일반채널", "UC_general")
        bl = EmbedBlocklist.recordFailure(bl, s)
        assertTrue(bl.isVideoBlocked("vid1"))
        assertTrue(bl.isVideoBlocked("  vid1  "))
        assertFalse(bl.isVideoBlocked("vid2"))
        assertTrue(bl.isChannelKnown(s))
        assertFalse("1회 실패는 반복 차단이 아니다", bl.isChannelRepeated(s))
        assertEquals(1, bl.failCountFor(s))
        assertTrue(bl.channelFails.containsKey(EmbedBlocklist.channelTitleKey("일반채널")))
        assertTrue(bl.channelFails.containsKey(EmbedBlocklist.channelIdKey("UC_general")))
    }

    @Test
    fun secondFailureOfSameChannelIsRepeatedAndMatchesByTitleOrId() {
        var bl = EmbedBlocklist.EMPTY
        bl = EmbedBlocklist.recordFailure(bl, song("a1", "일반채널", "UC_general"))
        bl = EmbedBlocklist.recordFailure(bl, song("a2", "일반채널", "UC_general"))
        assertTrue(bl.isChannelRepeated(song("a3", "일반채널")))
        assertTrue(bl.isChannelRepeated(song("a3", "", "UC_general")))
        // 대소문자/공백이 달라도 같은 채널 제목으로 본다.
        assertTrue(bl.isChannelRepeated(song("a3", " 일반채널 ")))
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
        bl = EmbedBlocklist.recordFailure(bl, song("r1", "반복실패채널"))
        bl = EmbedBlocklist.recordFailure(bl, song("r2", "반복실패채널"))
        bl = EmbedBlocklist.recordFailure(bl, song("once", "한번실패채널"))
        val songs = listOf(
            song("r1", "반복실패채널"),
            song("ok1", "좋은채널"),
            song("once", "한번실패채널"),
            song("ok2", "좋은채널2"),
            song("r3", "반복실패채널"),
            song("ok4", "한번실패채널"),
            song("ok3", "좋은채널3"),
        )
        val out = EmbedBlocklist.apply(songs, bl)
        // 실패 영상·반복 실패 채널은 제외되고, 1회 실패 채널은 맨 뒤로 후순위 배치된다.
        assertEquals(listOf("ok1", "ok2", "ok3", "ok4"), out.map { it.videoId })
        assertFalse(out.any { it.videoId == "r1" || it.videoId == "r2" || it.videoId == "r3" || it.videoId == "once" })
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
            song("a", "반복실패채널"),
            song("b", "채널B"),
            song("c", "반복실패채널"),
            song("d", "채널D"),
        )
        var bl = EmbedBlocklist.recordFailure(EmbedBlocklist.EMPTY, song("t1", "반복실패채널"))
        bl = EmbedBlocklist.recordFailure(bl, song("t2", "반복실패채널"))
        // 'd'(마지막)에서 실패하면 앞으로 돌아가 'b'를 고른다('a'·'c'는 반복 실패 채널).
        val next = EmbedSkipPolicy.nextCandidate(songs[3], songs, setOf("d", "a"), bl)
        assertEquals("b", next?.videoId)
        // 모두 시도했으면 null.
        assertNull(EmbedSkipPolicy.nextCandidate(songs[3], songs, setOf("a", "b", "c", "d"), bl))
        // 후보가 비었으면 null.
        assertNull(EmbedSkipPolicy.nextCandidate(songs[0], emptyList(), emptySet(), bl))
    }

    // ----------------------------------------------------------------
    // v1.0.12: 공식 반주 채널 통차단 완전 해제 (기존 저장 데이터 포함)
    // ----------------------------------------------------------------

    private val officialChannels = listOf(
        "TJ노래방 공식 유튜브채널",
        "금영 노래방 공식 유튜브 채널",
        "KY Karaoke",
        "태진 노래방",
        "은성반주기",
    )

    @Test
    fun officialChannelsAreNeverRepeatedOrKnownAsChannel() {
        for (channel in officialChannels) {
            assertTrue("공식 채널 판별: $channel", SearchQuery.isOfficialChannel(channel))
            var bl = EmbedBlocklist.EMPTY
            val s1 = song("f1", channel, "UC_official_$channel")
            val s2 = song("f2", channel, "UC_official_$channel")
            bl = EmbedBlocklist.recordFailure(bl, s1)
            bl = EmbedBlocklist.recordFailure(bl, s2)
            // 개별 영상 ID는 그대로 기억한다.
            assertEquals(listOf("f1", "f2"), bl.videoIds)
            // 공식 채널은 channelFails 카운트를 절대 올리지 않는다.
            assertTrue("공식 채널 키가 생기면 안 된다: $channel", bl.channelFails.isEmpty())
            assertEquals(0, bl.failCountFor(s1))
            assertFalse(bl.isChannelRepeated(song("f3", channel, "UC_official_$channel")))
            assertFalse(bl.isChannelKnown(song("f3", channel, "UC_official_$channel")))
            assertEquals(0, bl.repeatedChannelCount())
        }
    }

    @Test
    fun officialChannelFailuresKeepOtherSameChannelSongsInApplyAndNextCandidate() {
        for (channel in listOf("TJ노래방 공식 유튜브채널", "금영 노래방 공식 유튜브 채널", "KY Karaoke")) {
            var bl = EmbedBlocklist.EMPTY
            bl = EmbedBlocklist.recordFailure(bl, song("o1", channel, "UC_" + channel))
            bl = EmbedBlocklist.recordFailure(bl, song("o2", channel, "UC_" + channel))
            val songs = listOf(
                song("o1", channel, "UC_" + channel),
                song("keep1", channel, "UC_" + channel),
                song("other", "좋은채널"),
                song("o2", channel, "UC_" + channel),
                song("keep2", channel, "UC_" + channel),
            )
            val out = EmbedBlocklist.apply(songs, bl)
            // 실패한 그 videoId 2개만 빠지고, 같은 공식 채널의 다른 영상은 순서 그대로 남는다(후순위 배치 금지).
            assertEquals(listOf("keep1", "other", "keep2"), out.map { it.videoId })
            assertEquals(2, EmbedBlocklist.countHidden(songs, bl))
            // nextCandidate도 같은 공식 채널의 다른 영상을 건너뛰지 않는다.
            val next = EmbedSkipPolicy.nextCandidate(songs[0], songs, setOf("o1"), bl)
            assertEquals("keep1", next?.videoId)
            val afterKeep1 = EmbedSkipPolicy.nextCandidate(songs[1], songs, setOf("o1", "keep1"), bl)
            assertEquals("other", afterKeep1?.videoId)
            val afterOther = EmbedSkipPolicy.nextCandidate(songs[2], songs, setOf("o1", "keep1", "other"), bl)
            assertEquals("keep2", afterOther?.videoId)
        }
    }

    @Test
    fun storedOfficialChannelFailsAreIgnoredOnLoadApplyAndCountHidden() {
        // v1.0.11 이하에서 기기에 저장해 둔 옛 데이터 모양 그대로.
        val oldJson = """
            {
              "videoIds": ["dead1"],
              "channelFails": {
                "t:tj노래방 공식 유튜브채널": 7,
                "c:UC_official_tj": 7,
                "t:금영 노래방 공식 유튜브 채널": 2,
                "t:일반채널": 2,
                "t:한번채널": 1
              }
            }
        """.trimIndent()
        val bl = EmbedBlocklist.fromJson(oldJson)
        // 공식 채널 제목 키는 읽을 때 버린다. 개별 videoId와 일반 채널 키는 남는다.
        assertFalse(bl.channelFails.containsKey(EmbedBlocklist.channelTitleKey("TJ노래방 공식 유튜브채널")))
        assertFalse(bl.channelFails.containsKey(EmbedBlocklist.channelTitleKey("금영 노래방 공식 유튜브 채널")))
        assertEquals(2, bl.channelFails[EmbedBlocklist.channelTitleKey("일반채널")])
        assertEquals(1, bl.channelFails[EmbedBlocklist.channelTitleKey("한번채널")])
        assertEquals(listOf("dead1"), bl.videoIds)
        // 반복 차단 채널 수에도 공식 채널은 세지 않는다(일반채널 1개만).
        assertEquals(1, bl.repeatedChannelCount())

        val tj = "TJ노래방 공식 유튜브채널"
        val ky = "금영 노래방 공식 유튜브 채널"
        val songs = listOf(
            song("dead1", tj, "UC_official_tj"),
            song("alive1", tj, "UC_official_tj"),
            song("alive2", ky, "UC_official_ky"),
            song("gen1", "일반채널"),
            song("gen2", "일반채널"),
            song("clean", "깨끗한채널"),
        )
        val out = EmbedBlocklist.apply(songs, bl)
        // 공식 채널 곡(alive1·alive2)은 즉시 살아나고, 일반채널(2회 실패)은 그대로 제외, 실패한 개별 videoId는 제외.
        assertEquals(listOf("alive1", "alive2", "clean"), out.map { it.videoId })
        // 숨김 수 = dead1(개별 실패) + gen1·gen2(일반채널 반복 실패). 공식 채널 통차단은 0.
        assertEquals(3, EmbedBlocklist.countHidden(songs, bl))
        assertFalse(bl.isChannelRepeated(song("alive3", tj, "UC_official_tj")))
        assertFalse(bl.isChannelKnown(song("alive3", tj, "UC_official_tj")))
        // nextCandidate: dead1 다음 후보로 같은 공식 채널의 alive1을 바로 고른다.
        assertEquals("alive1", EmbedSkipPolicy.nextCandidate(songs[0], songs, setOf("dead1"), bl)?.videoId)
    }

    @Test
    fun officialSongIgnoresAndPurgesLegacyOfficialChannelFailsConstructedInMemory() {
        val tj = "TJ노래방 공식 유튜브채널"
        // fromJson을 거치지 않고 직접 만든 블록리스트에 옛 공식 채널 키가 남아 있는 경우도 무시해야 한다.
        val legacy = EmbedBlocklist(
            videoIds = listOf("oldFail"),
            channelFails = mapOf(
                EmbedBlocklist.channelTitleKey(tj) to 9,
                EmbedBlocklist.channelIdKey("UC_official_tj") to 9,
                EmbedBlocklist.channelTitleKey("일반채널") to 1,
            ),
        )
        val officialSong = song("fresh", tj, "UC_official_tj")
        assertFalse(legacy.isChannelRepeated(officialSong))
        assertFalse(legacy.isChannelKnown(officialSong))
        assertEquals(0, legacy.failCountFor(officialSong))
        assertEquals(0, legacy.repeatedChannelCount())
        val songs = listOf(officialSong, song("another", tj, "UC_official_tj"))
        assertEquals(listOf("fresh", "another"), EmbedBlocklist.apply(songs, legacy).map { it.videoId })
        assertEquals(0, EmbedBlocklist.countHidden(songs, legacy))

        // 공식 채널 곡을 기록하면 개별 videoId만 추가되고 옛 공식 채널 키는 정리된다.
        val updated = EmbedBlocklist.recordFailure(legacy, officialSong)
        assertEquals(listOf("oldFail", "fresh"), updated.videoIds)
        assertFalse(updated.channelFails.containsKey(EmbedBlocklist.channelTitleKey(tj)))
        assertFalse(updated.channelFails.containsKey(EmbedBlocklist.channelIdKey("UC_official_tj")))
        assertEquals(1, updated.channelFails[EmbedBlocklist.channelTitleKey("일반채널")])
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
