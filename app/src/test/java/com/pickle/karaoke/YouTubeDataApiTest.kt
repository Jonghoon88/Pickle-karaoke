package com.pickle.karaoke

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v1.0.6 YouTube Data API v3(`videoEmbeddable=true`) 공식 필터 클라이언트 계약 테스트.
 * - 검색 URL에 임베드 허용 필터·한국 설정이 들어가야 한다.
 * - 키 오류/쿼터 초과/429를 구분하고, 어떤 안내 문구에도 실제 키가 들어가면 안 된다.
 * - 공개 저장소이므로 API 키가 소스·리소스에 하드코딩되어 있으면 안 된다.
 */
class YouTubeDataApiTest {

    private val sampleKey = "TEST_KEY_1234567890_abcdef"

    private fun moduleFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("파일을 찾을 수 없습니다: $relative")
    }

    @Test
    fun searchUrlRequestsOfficialSearchListWithEmbeddableTrue() {
        val url = YouTubeDataApi.searchUrl(sampleKey, "응급실 노래방")
        assertTrue(url.startsWith("https://www.googleapis.com/youtube/v3/search?"))
        assertTrue(url.contains("part=snippet"))
        assertTrue(url.contains("type=video"))
        assertTrue(url.contains("videoEmbeddable=true"))
        assertEquals(50, YouTubeDataApi.MAX_RESULTS)
        assertTrue(url.contains("maxResults=50"))
        assertTrue(url.contains("regionCode=KR"))
        assertTrue(url.contains("relevanceLanguage=ko"))
        assertTrue(url.contains("q=%EC%9D%91%EA%B8%89%EC%8B%A4+%EB%85%B8%EB%9E%98%EB%B0%A9"))
        assertTrue(url.contains("key=$sampleKey"))
        assertFalse(url.contains(" "))
    }

    @Test
    fun searchUrlTrimsKeyAndEncodesQuerySpacesAsPlus() {
        val url = YouTubeDataApi.searchUrl("  $sampleKey  ", "good day karaoke")
        assertTrue(url.contains("q=good+day+karaoke"))
        assertTrue(url.contains("key=$sampleKey"))
        assertFalse(url.contains("%20"))
    }

    @Test
    fun parseSearchResponseMapsVideoSnippetFields() {
        val json = """
        {
          "kind": "youtube#searchListResponse",
          "items": [
            {
              "kind": "youtube#searchResult",
              "id": {"kind": "youtube#video", "videoId": "abc123XYZ_-"},
              "snippet": {
                "title": "내눈물모아 - 서지원 (TJ 52341 노래방)",
                "channelTitle": "개인 MR 채널",
                "channelId": "UC_chan_1",
                "liveBroadcastContent": "none",
                "thumbnails": {"medium": {"url": "https://i.ytimg.com/vi/abc123XYZ_-/mqdefault.jpg"}}
              }
            },
            {
              "id": {"videoId": "live123"},
              "snippet": {"title": "라이브", "channelTitle": "채널", "liveBroadcastContent": "live"}
            },
            {
              "id": {"videoId": "upcoming123"},
              "snippet": {"title": "예정", "channelTitle": "채널", "liveBroadcastContent": "upcoming"}
            },
            {
              "id": {"videoId": "abc123XYZ_-"},
              "snippet": {"title": "중복", "channelTitle": "채널"}
            }
          ]
        }
        """.trimIndent()
        val songs = YouTubeDataApi.parseSearchResponse(json)
        assertEquals(1, songs.size)
        val s = songs[0]
        assertEquals("abc123XYZ_-", s.videoId)
        assertEquals("내눈물모아 - 서지원 (TJ 52341 노래방)", s.title)
        assertEquals("개인 MR 채널", s.channel)
        assertEquals("UC_chan_1", s.channelId)
        assertEquals("TJ 52341", s.tag)
        assertEquals(0, s.durationSec)
        assertTrue(s.thumbnailUrl.contains("abc123XYZ_-"))
    }

    @Test
    fun parseSearchResponseHandlesMissingThumbnailsAndBadJson() {
        val json = """{"items":[{"id":{"videoId":"vid000001"},"snippet":{"title":"제목","channelTitle":"채널"}}]}"""
        val songs = YouTubeDataApi.parseSearchResponse(json)
        assertEquals(1, songs.size)
        assertEquals(
            String.format(java.util.Locale.US, YouTubeSearchParser.THUMBNAIL_URL_TEMPLATE, "vid000001"),
            songs[0].thumbnailUrl
        )
        assertTrue(YouTubeDataApi.parseSearchResponse(null).isEmpty())
        assertTrue(YouTubeDataApi.parseSearchResponse("not json").isEmpty())
        assertTrue(YouTubeDataApi.parseSearchResponse("{}").isEmpty())
        assertTrue(YouTubeDataApi.parseSearchResponse("""{"items":"bad"}""").isEmpty())
    }

    @Test
    fun classifyHttpErrorDistinguishesKeyQuotaAndRateLimit() {
        val badKey = """{"error":{"code":400,"message":"API key not valid. Please pass a valid API key.","errors":[{"reason":"keyInvalid"}]}}"""
        val e400 = YouTubeDataApi.classifyHttpError(400, badKey)
        assertEquals(YouTubeDataApi.ErrorKind.INVALID_KEY, e400.kind)
        assertTrue(e400.userMessage.contains("기존 검색으로 전환"))

        val quota = """{"error":{"code":403,"errors":[{"reason":"quotaExceeded"}],"message":"quota"}}"""
        val eQuota = YouTubeDataApi.classifyHttpError(403, quota)
        assertEquals(YouTubeDataApi.ErrorKind.QUOTA_EXCEEDED, eQuota.kind)
        assertTrue(eQuota.userMessage.contains("한도"))

        val daily = """{"error":{"errors":[{"reason":"dailyLimitExceeded"}]}}"""
        assertEquals(YouTubeDataApi.ErrorKind.QUOTA_EXCEEDED, YouTubeDataApi.classifyHttpError(403, daily).kind)

        val disabled = """{"error":{"errors":[{"reason":"accessNotConfigured"}]}}"""
        assertEquals(YouTubeDataApi.ErrorKind.API_NOT_ENABLED, YouTubeDataApi.classifyHttpError(403, disabled).kind)

        val e403Generic = YouTubeDataApi.classifyHttpError(403, """{"error":{"errors":[{"reason":"forbidden"}]}}""")
        assertEquals(YouTubeDataApi.ErrorKind.INVALID_KEY, e403Generic.kind)

        val e429 = YouTubeDataApi.classifyHttpError(429, null)
        assertEquals(YouTubeDataApi.ErrorKind.RATE_LIMITED, e429.kind)

        val e500 = YouTubeDataApi.classifyHttpError(500, "")
        assertEquals(YouTubeDataApi.ErrorKind.HTTP_ERROR, e500.kind)
        assertEquals(500, e500.httpCode)
    }

    @Test
    fun errorMessagesNeverContainTheApiKeyEvenInServerBody() {
        val body = """{"error":{"code":403,"message":"bad key $sampleKey","errors":[{"reason":"keyInvalid","message":"key $sampleKey rejected"}]}}"""
        val ex = YouTubeDataApi.classifyHttpError(403, body)
        assertFalse(ex.userMessage.contains(sampleKey))
        assertFalse(ex.message.orEmpty().contains(sampleKey))
        assertTrue(YouTubeDataApi.redactKey("오류 $sampleKey 입니다", sampleKey).contains("***"))
        assertFalse(YouTubeDataApi.redactKey("오류 $sampleKey 입니다", sampleKey).contains(sampleKey))
        assertTrue(YouTubeDataApi.redactKey("일반 메시지", "").contains("일반 메시지"))
    }

    @Test
    fun keyStatusAndMaskingOnlySayWhetherConfigured() {
        assertFalse(YouTubeDataApi.isConfigured(null))
        assertFalse(YouTubeDataApi.isConfigured(""))
        assertFalse(YouTubeDataApi.isConfigured("   "))
        assertTrue(YouTubeDataApi.isConfigured(sampleKey))
        assertEquals("설정 안 됨", YouTubeDataApi.maskedKeyLabel(""))
        assertEquals("설정됨", YouTubeDataApi.maskedKeyLabel(sampleKey))
        assertFalse(YouTubeDataApi.keyStatusText(sampleKey).contains(sampleKey))
        assertTrue(YouTubeDataApi.keyStatusText(sampleKey).contains("설정됨"))
        assertTrue(YouTubeDataApi.keyStatusText("").contains("설정 안 됨"))
        assertEquals(YouTubeDataApi.STATUS_SET, YouTubeDataApi.keyStatusText(sampleKey))
        assertEquals(YouTubeDataApi.STATUS_NOT_SET, YouTubeDataApi.keyStatusText(null))
    }

    @Test
    fun noHardcodedApiKeyInSourceOrResources() {
        val apiKt = moduleFile("src/main/java/com/pickle/karaoke/YouTubeDataApi.kt").readText(Charsets.UTF_8)
        assertFalse("YouTubeDataApi.kt에 실제 API 키처럼 보이는 문자열이 있으면 안 됩니다", Regex("AIza[0-9A-Za-z_\\-]{20,}").containsMatchIn(apiKt))
        val activity = moduleFile("src/main/java/com/pickle/karaoke/MainActivity.kt").readText(Charsets.UTF_8)
        assertFalse("MainActivity.kt에 키 하드코딩 금지", Regex("AIza[0-9A-Za-z_\\-]{20,}").containsMatchIn(activity))
        val strings = moduleFile("src/main/res/values/strings.xml").readText(Charsets.UTF_8)
        assertFalse("strings.xml에 키 하드코딩 금지", Regex("AIza[0-9A-Za-z_\\-]{20,}").containsMatchIn(strings))
        val overlapBody = JSONObject("""{"a":1}""")
        assertEquals(1, overlapBody.getInt("a"))
    }
}
