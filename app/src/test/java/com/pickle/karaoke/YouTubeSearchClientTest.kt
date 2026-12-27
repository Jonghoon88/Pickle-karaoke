package com.pickle.karaoke

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeSearchClientTest {

    @Test
    fun innerTubeBodyContainsQueryContextAndVideoFilter() {
        val body = JSONObject(YouTubeSearchClient.innerTubeBody("응급실 TJ 노래방", filterVideosOnly = true))
        assertEquals("응급실 TJ 노래방", body.getString("query"))
        assertEquals("EgIQAQ%3D%3D", body.getString("params"))
        val client = body.getJSONObject("context").getJSONObject("client")
        assertEquals("WEB", client.getString("clientName"))
        assertEquals("ko", client.getString("hl"))
        assertEquals("KR", client.getString("gl"))
        assertEquals(YouTubeSearchClient.WEB_CLIENT_VERSION, client.getString("clientVersion"))
    }

    @Test
    fun innerTubeBodyOmitsParamsWhenFilterOff() {
        val body = JSONObject(YouTubeSearchClient.innerTubeBody("응급실", filterVideosOnly = false))
        assertEquals("응급실", body.getString("query"))
        assertFalse(body.has("params"))
    }

    @Test
    fun innerTubeBodyEscapesQuotesAndBackslashes() {
        val query = "제목 \"따옴표\" \\ 백슬래시"
        val body = YouTubeSearchClient.innerTubeBody(query, filterVideosOnly = true)
        assertTrue(body.contains("\\\""))
        assertEquals(query, JSONObject(body).getString("query"))
    }

    @Test
    fun htmlSearchUrlEncodesKoreanQuery() {
        val url = YouTubeSearchClient.htmlSearchUrl("응급실 노래방")
        assertTrue(url.startsWith(YouTubeSearchClient.HTML_SEARCH_BASE))
        assertTrue(url.contains("%EC%9D%91%EA%B8%89%EC%8B%A4"))
        assertTrue(url.contains("hl=ko"))
        assertTrue(url.contains("gl=KR"))
        assertFalse(url.contains(" "))
    }

    @Test
    fun htmlSearchUrlEncodesSpacesAsPlus() {
        val url = YouTubeSearchClient.htmlSearchUrl("good day karaoke")
        assertTrue(url.contains("good+day+karaoke"))
    }
}
