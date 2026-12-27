package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeSearchParserTest {

    private val sampleInnerTube = """
    {
      "responseContext": {"visitorData": "abc"},
      "contents": {
        "twoColumnSearchResultsRenderer": {
          "primaryContents": {
            "sectionListRenderer": {
              "contents": [
                {"itemSectionRenderer": {"contents": [
                  {"videoRenderer": {
                    "videoId": "aaa111",
                    "title": {"runs": [{"text": "응급실 - izi (TJ 노래방)"}]},
                    "ownerText": {"runs": [{"text": "TJ노래방 공식"}]},
                    "lengthText": {"simpleText": "04:01"},
                    "thumbnail": {"thumbnails": [{"url": "https://i.ytimg.com/vi/aaa111/hq.jpg"}]}
                  }},
                  {"videoRenderer": {
                    "videoId": "live222",
                    "title": {"simpleText": "응급실 라이브"},
                    "ownerText": {"runs": [{"text": "방송 채널"}]},
                    "badges": [{"metadataBadgeRenderer": {"style": "BADGE_STYLE_TYPE_LIVE_NOW"}}]
                  }},
                  {"videoRenderer": {
                    "videoId": "bbb333",
                    "title": {"runs": [{"text": "소주 한 잔 - 임창정 (금영 46218)"}]},
                    "longBylineText": {"runs": [{"text": "금영노래방"}, {"text": " · "}]},
                    "lengthText": {"simpleText": "5:53"}
                  }},
                  {"videoRenderer": {
                    "videoId": "aaa111",
                    "title": {"simpleText": "중복 항목"},
                    "lengthText": {"simpleText": "04:01"}
                  }}
                ]}},
                {"continuationItemRenderer": {"trigger": "x"}}
              ]
            }
          }
        }
      }
    }
    """

    @Test
    fun parseDurationLabelHandlesMinuteSecondAndHour() {
        assertEquals(241, YouTubeSearchParser.parseDurationLabel("04:01"))
        assertEquals(3723, YouTubeSearchParser.parseDurationLabel("1:02:03"))
        assertEquals(59, YouTubeSearchParser.parseDurationLabel("59"))
        assertEquals(0, YouTubeSearchParser.parseDurationLabel("00:00"))
    }

    @Test
    fun parseDurationLabelReturnsMinusOneForInvalid() {
        assertEquals(-1, YouTubeSearchParser.parseDurationLabel(null))
        assertEquals(-1, YouTubeSearchParser.parseDurationLabel(""))
        assertEquals(-1, YouTubeSearchParser.parseDurationLabel("LIVE"))
        assertEquals(-1, YouTubeSearchParser.parseDurationLabel("1:2:3:4"))
        assertEquals(-1, YouTubeSearchParser.parseDurationLabel("ab:cd"))
    }

    @Test
    fun formatDurationFormatsMinAndHour() {
        assertEquals("04:01", YouTubeSearchParser.formatDuration(241))
        assertEquals("00:00", YouTubeSearchParser.formatDuration(0))
        assertEquals("00:00", YouTubeSearchParser.formatDuration(-5))
        assertEquals("1:02:03", YouTubeSearchParser.formatDuration(3723))
    }

    @Test
    fun parseInnerTubeExtractsSongsInOrder() {
        val songs = YouTubeSearchParser.parseInnerTube(sampleInnerTube)
        assertEquals(listOf("aaa111", "bbb333"), songs.map { it.videoId })
    }

    @Test
    fun parseInnerTubeFillsTitleChannelDurationTagThumbnail() {
        val first = YouTubeSearchParser.parseInnerTube(sampleInnerTube).first()
        assertEquals("응급실 - izi (TJ 노래방)", first.title)
        assertEquals("TJ노래방 공식", first.channel)
        assertEquals(241, first.durationSec)
        assertEquals("", first.tag) // 'TJ 노래방'에는 번호가 없어 태그 없음
    }

    @Test
    fun parseInnerTubeFieldsForSecondVideo() {
        val second = YouTubeSearchParser.parseInnerTube(sampleInnerTube)[1]
        assertEquals("소주 한 잔 - 임창정 (금영 46218)", second.title)
        assertEquals("금영노래방 ·", second.channel)
        assertEquals(353, second.durationSec)
        assertEquals("금영 46218", second.tag)
        assertEquals("https://i.ytimg.com/vi/bbb333/mqdefault.jpg", second.thumbnailUrl)
    }

    @Test
    fun parseInnerTubeSkipsLiveVideoWithoutLength() {
        val ids = YouTubeSearchParser.parseInnerTube(sampleInnerTube).map { it.videoId }
        assertTrue("live222" !in ids)
    }

    @Test
    fun parseInnerTubeDeduplicatesVideoId() {
        val songs = YouTubeSearchParser.parseInnerTube(sampleInnerTube)
        assertEquals(songs.size, songs.map { it.videoId }.distinct().size)
    }

    @Test
    fun parseInnerTubeHandlesBrokenInput() {
        assertTrue(YouTubeSearchParser.parseInnerTube(null).isEmpty())
        assertTrue(YouTubeSearchParser.parseInnerTube("").isEmpty())
        assertTrue(YouTubeSearchParser.parseInnerTube("{not json").isEmpty())
        assertTrue(YouTubeSearchParser.parseInnerTube("{}").isEmpty())
    }

    @Test
    fun parseHtmlSearchPageExtractsInitialData() {
        val html = "<html><head><script>var ytInitialData = " + sampleInnerTube + ";</script>" +
            "<script>var other = {a:1};</script></head><body></body></html>"
        val songs = YouTubeSearchParser.parseHtmlSearchPage(html)
        assertEquals(listOf("aaa111", "bbb333"), songs.map { it.videoId })
    }

    @Test
    fun parseHtmlSearchPageWithQuotedJsonKey() {
        val html = """<script>window["ytInitialData"] = ${sampleInnerTube};</script>"""
        // 따옴표 형태 키도 지원한다
        assertEquals(2, YouTubeSearchParser.parseHtmlSearchPage(html).size)
    }

    @Test
    fun parseHtmlSearchPageReturnsEmptyWhenMissing() {
        assertTrue(YouTubeSearchParser.parseHtmlSearchPage(null).isEmpty())
        assertTrue(YouTubeSearchParser.parseHtmlSearchPage("<html>no data</html>").isEmpty())
        assertTrue(YouTubeSearchParser.parseHtmlSearchPage("var ytInitialData = {noVideo:true};").isEmpty())
    }

    @Test
    fun extractBalancedObjectHandlesBracesInsideStringsAndEscapes() {
        val text = """prefix {"a":"} not end {", "b":"quote \" and } brace", "c":{"d":1}} suffix"""
        val start = text.indexOf('{')
        val json = YouTubeSearchParser.extractBalancedObject(text, start)
        assertNotNull(json)
        assertEquals("""{"a":"} not end {", "b":"quote \" and } brace", "c":{"d":1}}""", json)
    }

    @Test
    fun extractBalancedObjectReturnsNullForInvalidStartOrUnclosed() {
        assertNull(YouTubeSearchParser.extractBalancedObject("abc", 0))
        assertNull(YouTubeSearchParser.extractBalancedObject("{\"a\":1", 0))
    }

    @Test
    fun extractInitialDataJsonReturnsNullWhenNoMarker() {
        assertNull(YouTubeSearchParser.extractInitialDataJson("<html></html>"))
        assertNull(YouTubeSearchParser.extractInitialDataJson(null))
    }

    @Test
    fun parseVideoWithMissingTitleUsesFallbackTitle() {
        val json = """{"videoRenderer":{"videoId":"x1","lengthText":{"simpleText":"03:10"}}}"""
        val song = YouTubeSearchParser.parseInnerTube(json).single()
        assertEquals("(제목 없음)", song.title)
        assertEquals("", song.channel)
        assertEquals(190, song.durationSec)
    }
}
