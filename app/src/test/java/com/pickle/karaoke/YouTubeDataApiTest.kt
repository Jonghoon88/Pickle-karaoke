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

    // ---------------------------------------------------------- v1.0.13 videos.list 배치 임베드 제한 필터
    private fun song(id: String): Song = Song(videoId = id, title = "곡 $id")

    @Test
    fun videosUrlRequestsContentDetailsAndStatusForUpTo50IdsInOneBatch() {
        val ids = (1..55).map { "vid%03d".format(it) }
        val url = YouTubeDataApi.videosUrl(sampleKey, ids)
        assertTrue(url.startsWith("https://www.googleapis.com/youtube/v3/videos?"))
        assertTrue(url.contains("part=contentDetails,status"))
        val idParam = url.substringAfter("id=").substringBefore("&")
        val sentIds = idParam.split(",")
        assertEquals(50, sentIds.size)
        assertEquals("vid001", sentIds.first())
        assertEquals("vid050", sentIds.last())
        assertTrue(url.contains("key=$sampleKey"))
        assertFalse(url.contains(" "))
        assertEquals(50, YouTubeDataApi.MAX_VIDEOS_BATCH)
        // 중복·공백 ID는 정리된다.
        val dedup = YouTubeDataApi.videosUrl("  $sampleKey  ", listOf(" a1 ", "a1", "", "b2"))
        assertTrue(dedup.contains("id=a1,b2&"))
        assertTrue(dedup.contains("key=$sampleKey"))
    }

    @Test
    fun parseVideosResponseReadsEmbeddablePrivacyAndRegionRestriction() {
        val json = """
        {
          "kind": "youtube#videoListResponse",
          "items": [
            {"id": "ok1", "status": {"embeddable": true, "privacyStatus": "public"},
             "contentDetails": {"regionRestriction": {"blocked": ["DE"]}}},
            {"id": "blockKR", "status": {"embeddable": true, "privacyStatus": "public"},
             "contentDetails": {"regionRestriction": {"blocked": ["kr", "JP"]}}},
            {"id": "onlyUS", "status": {"embeddable": true, "privacyStatus": "public"},
             "contentDetails": {"regionRestriction": {"allowed": ["US", "CA"]}}},
            {"id": "noStatus"}
          ]
        }
        """.trimIndent()
        val map = YouTubeDataApi.parseVideosResponse(json)
        assertEquals(4, map.size)
        assertTrue(map.getValue("ok1").embeddable)
        assertEquals("public", map.getValue("ok1").privacyStatus)
        assertEquals(setOf("DE"), map.getValue("ok1").regionBlocked)
        assertEquals(null, map.getValue("ok1").regionAllowed)
        assertEquals(setOf("KR", "JP"), map.getValue("blockKR").regionBlocked)
        assertEquals(setOf("US", "CA"), map.getValue("onlyUS").regionAllowed)
        assertFalse(map.getValue("noStatus").embeddable)
        assertEquals("", map.getValue("noStatus").privacyStatus)
        assertTrue(YouTubeDataApi.parseVideosResponse(null).isEmpty())
        assertTrue(YouTubeDataApi.parseVideosResponse("not json").isEmpty())
    }

    @Test
    fun isPlayableInRegionEnforcesEmbeddablePrivacyAndKoreanRegionRules() {
        fun details(
            embeddable: Boolean = true,
            privacy: String = "public",
            blocked: Set<String> = emptySet(),
            allowed: Set<String>? = null,
        ) = YouTubeDataApi.VideoDetails("v", embeddable, privacy, blocked, allowed)

        assertTrue(YouTubeDataApi.isPlayableInRegion(details()))
        assertTrue(YouTubeDataApi.isPlayableInRegion(details(blocked = setOf("US", "JP"))))
        assertTrue(YouTubeDataApi.isPlayableInRegion(details(allowed = setOf("KR", "US"))))
        assertFalse("embeddable=false 제외", YouTubeDataApi.isPlayableInRegion(details(embeddable = false)))
        assertFalse("unlisted 제외", YouTubeDataApi.isPlayableInRegion(details(privacy = "unlisted")))
        assertFalse("private 제외", YouTubeDataApi.isPlayableInRegion(details(privacy = "private")))
        assertFalse("privacyStatus 누락 제외", YouTubeDataApi.isPlayableInRegion(details(privacy = "")))
        assertFalse("blocked에 KR 포함 제외", YouTubeDataApi.isPlayableInRegion(details(blocked = setOf("KR"))))
        assertFalse("allowed가 있는데 KR 미포함 제외", YouTubeDataApi.isPlayableInRegion(details(allowed = setOf("US", "CA"))))
        assertFalse("allowed 빈 배열(KR 미포함) 제외", YouTubeDataApi.isPlayableInRegion(details(allowed = emptySet())))
    }

    @Test
    fun filterPlayableDropsEmbedRestrictedVideosAndKeepsNormalOnesInOrder() {
        val songs = listOf(
            song("ok1"), song("notEmbeddable"), song("unlistedVid"), song("privateVid"),
            song("blockedKR"), song("allowedUSOnly"), song("allowedKR"), song("missingFromResponse"), song("ok2"),
        )
        val videosJson = """
        {
          "items": [
            {"id": "ok1", "status": {"embeddable": true, "privacyStatus": "public"},
             "contentDetails": {"regionRestriction": {"blocked": ["US"]}}},
            {"id": "notEmbeddable", "status": {"embeddable": false, "privacyStatus": "public"}},
            {"id": "unlistedVid", "status": {"embeddable": true, "privacyStatus": "unlisted"}},
            {"id": "privateVid", "status": {"embeddable": true, "privacyStatus": "private"}},
            {"id": "blockedKR", "status": {"embeddable": true, "privacyStatus": "public"},
             "contentDetails": {"regionRestriction": {"blocked": ["KR"]}}},
            {"id": "allowedUSOnly", "status": {"embeddable": true, "privacyStatus": "public"},
             "contentDetails": {"regionRestriction": {"allowed": ["US", "CA"]}}},
            {"id": "allowedKR", "status": {"embeddable": true, "privacyStatus": "public"},
             "contentDetails": {"regionRestriction": {"allowed": ["KR", "JP"]}}},
            {"id": "ok2", "status": {"embeddable": true, "privacyStatus": "public"}}
          ]
        }
        """.trimIndent()
        val kept = YouTubeDataApi.filterPlayable(songs, videosJson)
        assertEquals(listOf("ok1", "allowedKR", "ok2"), kept.map { it.videoId })
        assertTrue(YouTubeDataApi.filterPlayable(emptyList(), videosJson).isEmpty())
    }

    @Test
    fun filterPlayableKeepsSearchResultsWhenVideosListCallFailed() {
        val songs = listOf(song("a"), song("b"))
        // videos.list 호출이 네트워크/일시 오류로 실패해 응답이 없으면 search.list 결과를 그대로 쓴다.
        assertEquals(listOf("a", "b"), YouTubeDataApi.filterPlayable(songs, null).map { it.videoId })
        assertEquals(listOf("a", "b"), YouTubeDataApi.filterPlayable(songs, "   ").map { it.videoId })
        assertEquals(listOf("a", "b"), YouTubeDataApi.filterPlayable(songs, "not json").map { it.videoId })
        // 정상 응답인데 items가 비어 있으면 응답에서 빠진 ID이므로 모두 제외한다.
        assertTrue(YouTubeDataApi.filterPlayable(songs, """{"items":[]}""").isEmpty())
    }

    @Test
    fun searchAppliesVideosListBatchFilterAndFallsBackOnItsFailure() {
        val apiKt = moduleFile("src/main/java/com/pickle/karaoke/YouTubeDataApi.kt").readText(Charsets.UTF_8)
        assertTrue(apiKt.contains("https://www.googleapis.com/youtube/v3/videos"))
        assertTrue(apiKt.contains("part=contentDetails,status"))
        val searchFn = apiKt.substringAfter("fun search(apiKey: String, query: String)").substringBefore("private fun filterWithVideoDetails")
        assertTrue("search.list 결과를 videos.list 필터로 넘겨야 합니다", searchFn.contains("filterWithVideoDetails(apiKey, songs)"))
        val detailFn = apiKt.substringAfter("private fun filterWithVideoDetails").substringBefore("\n}")
        assertTrue(detailFn.contains("videosUrl(apiKey, songs.map { it.videoId })"))
        assertTrue(detailFn.contains("filterPlayable(songs, text)"))
        assertTrue("videos.list 실패 시 원본 search.list 결과 유지", detailFn.contains("return songs"))
        // 이미 저장된 개별 videoId 차단 기억(EmbedBlocklist)은 그대로 검색 결과 적용 단계에 남아 있다.
        val activity = moduleFile("src/main/java/com/pickle/karaoke/MainActivity.kt").readText(Charsets.UTF_8)
        assertTrue(activity.contains("EmbedBlocklist.apply(autoFiltered, store.embedBlocklist)"))
    }
}
