package com.pickle.karaoke

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * YouTube Data API v3 `search.list` 공식 클라이언트(순수 Kotlin).
 *
 * - `videoEmbeddable=true`로 검색 단계부터 임베드 허용 영상만 받아온다.
 * - v1.0.13: 검색 결과 최대 50개의 ID를 `videos.list?part=contentDetails,status` 배치 1회(쿼터 1유닛)로
 *   조회해 `status.embeddable=false`, `status.privacyStatus != "public"`, `regionRestriction.blocked`에 `KR` 포함,
 *   `regionRestriction.allowed`가 있는데 `KR` 미포함, 응답에서 빠진 ID를 제외한다.
 *   `videos.list` 호출 자체가 실패(네트워크/일시 오류)하면 `search.list` 결과를 그대로 사용한다.
 * - API 키는 사용자가 앱 `설정 · 마이크` 다이얼로그에서 직접 입력해 기기 `SharedPreferences`에만 저장하며,
 *   이 코드/리소스/저장소/로그/토스트/오류 메시지 어디에도 하드코딩·출력하지 않는다.
 * - 쿼터 초과·키 오류(400/403/429)는 [ApiException]으로 분류해 호출부가 기존 검색으로 안전하게 폴백한다.
 */
object YouTubeDataApi {
    const val SEARCH_ENDPOINT = "https://www.googleapis.com/youtube/v3/search"
    /** v1.0.13: 검색된 영상 ID의 임베드 가능 여부·공개 상태·지역 제한을 배치로 확인하는 공식 엔드포인트. */
    const val VIDEOS_ENDPOINT = "https://www.googleapis.com/youtube/v3/videos"
    /** `videos.list`에 한 번에 넣을 수 있는 최대 ID 수. */
    const val MAX_VIDEOS_BATCH = 50
    /** `search.list` 허용 최대치(1~50). 쿼터(100 units)는 같으므로 50개를 받아 엄격 필터 여유를 둔다. */
    const val MAX_RESULTS = 50
    const val REGION_CODE = "KR"
    const val RELEVANCE_LANGUAGE = "ko"

    /** YouTube Data API v3 키 길이 허용 범위(구글 발급 키는 보통 39자). */
    const val MIN_API_KEY_LENGTH = 10
    const val MAX_API_KEY_LENGTH = 200

    const val STATUS_SET = "상태: 설정됨 · YouTube API 임베드 허용 필터 사용 중"
    const val STATUS_NOT_SET = "상태: 설정 안 됨 · 기본 검색 + 차단 기억 사용"
    const val NETWORK_MESSAGE = "YouTube API에 연결하지 못했습니다. 기존 검색으로 전환합니다."

    enum class ErrorKind {
        INVALID_KEY,
        API_NOT_ENABLED,
        QUOTA_EXCEEDED,
        RATE_LIMITED,
        HTTP_ERROR,
        NETWORK,
    }

    /** 사용자에게 보여 줄 [userMessage]에는 API 키를 절대 넣지 않는다. */
    class ApiException(
        val kind: ErrorKind,
        val httpCode: Int = 0,
        val userMessage: String,
    ) : IOException(userMessage)

    /** v1.0.13 `videos.list` 응답에서 읽는 영상별 재생 가능 정보. */
    data class VideoDetails(
        val videoId: String,
        val embeddable: Boolean,
        val privacyStatus: String,
        val regionBlocked: Set<String>,
        val regionAllowed: Set<String>?,
    )

    fun isConfigured(apiKey: String?): Boolean = !apiKey.isNullOrBlank()

    /**
     * 붙여넣기·전송된 키에서 공백·줄바꿈·제어문자를 제거한다.
     * 이 함수도 키 값을 밖으로 출력하지 않으며, 정리된 값은 저장에만 쓴다.
     */
    fun sanitizeKey(raw: String?): String =
        raw.orEmpty().filterNot { it.isWhitespace() || it.isISOControl() }.trim()

    /** 정리된 키가 합리적인 길이와 문자(영문·숫자·`-`·`_`)로만 되어 있는지 검사한다. */
    fun isValidKeyFormat(key: String): Boolean {
        if (key.length !in MIN_API_KEY_LENGTH..MAX_API_KEY_LENGTH) return false
        return key.all { c ->
            c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '-' || c == '_'
        }
    }

    /** 화면·토스트에 표시하는 키 상태 문구(키 값 자체는 표시하지 않음). */
    fun keyStatusText(apiKey: String?): String = if (isConfigured(apiKey)) STATUS_SET else STATUS_NOT_SET

    /** 로그·테스트용 마스킹 라벨: `설정됨` 또는 `설정 안 됨`만 돌려준다. */
    fun maskedKeyLabel(apiKey: String?): String = if (isConfigured(apiKey)) "설정됨" else "설정 안 됨"

    /** 문자열 안에 우연히 섞인 API 키 값을 지운다(로그·오류 문구 보호용). */
    fun redactKey(text: String?, apiKey: String?): String {
        val t = text.orEmpty()
        val k = apiKey?.trim().orEmpty()
        if (k.isEmpty()) return t
        return t.replace(k, "***")
    }

    /**
     * `search.list` 요청 URL.
     * `part=snippet&type=video&videoEmbeddable=true&maxResults=50&regionCode=KR&relevanceLanguage=ko&q=...&key=...`
     */
    fun searchUrl(apiKey: String, query: String): String {
        val q = URLEncoder.encode(query, "UTF-8")
        val k = URLEncoder.encode(apiKey.trim(), "UTF-8")
        return "$SEARCH_ENDPOINT?part=snippet&type=video&videoEmbeddable=true&maxResults=$MAX_RESULTS" +
            "&regionCode=$REGION_CODE&relevanceLanguage=$RELEVANCE_LANGUAGE&q=$q&key=$k"
    }

    /**
     * `videos.list` 요청 URL.
     * `part=contentDetails,status&id=<최대 50개 ID 콤마 연결>&key=...`
     */
    fun videosUrl(apiKey: String, videoIds: List<String>): String {
        val ids = videoIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_VIDEOS_BATCH)
        val k = URLEncoder.encode(apiKey.trim(), "UTF-8")
        return "$VIDEOS_ENDPOINT?part=contentDetails,status&id=${ids.joinToString(",")}&key=$k"
    }

    private fun stringSet(array: org.json.JSONArray?): Set<String> {
        if (array == null) return emptySet()
        val out = LinkedHashSet<String>()
        for (i in 0 until array.length()) {
            val v = array.optString(i).trim().uppercase(Locale.US)
            if (v.isNotEmpty()) out.add(v)
        }
        return out
    }

    private fun detailsFromRoot(root: JSONObject): Map<String, VideoDetails> {
        val items = root.optJSONArray("items") ?: return emptyMap()
        val out = LinkedHashMap<String, VideoDetails>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val id = item.optString("id").trim()
            if (id.isEmpty()) continue
            val status = item.optJSONObject("status")
            val embeddable = status?.optBoolean("embeddable", false) ?: false
            val privacy = status?.optString("privacyStatus", "").orEmpty()
            val restriction = item.optJSONObject("contentDetails")?.optJSONObject("regionRestriction")
            val blocked = stringSet(restriction?.optJSONArray("blocked"))
            val allowedArray = restriction?.optJSONArray("allowed")
            val allowed = if (allowedArray != null) stringSet(allowedArray) else null
            out[id] = VideoDetails(id, embeddable, privacy, blocked, allowed)
        }
        return out
    }

    /** `videos.list` 응답 JSON을 `videoId → [VideoDetails]` 맵으로 바꾼다. */
    fun parseVideosResponse(json: String?): Map<String, VideoDetails> {
        if (json.isNullOrBlank()) return emptyMap()
        val root = try {
            JSONObject(json)
        } catch (_: Exception) {
            return emptyMap()
        }
        return detailsFromRoot(root)
    }

    /**
     * 영상이 [region]에서 임베드 재생 가능한지 판정한다.
     * - `embeddable == false` → 불가
     * - `privacyStatus != "public"` (unlisted/private 등) → 불가
     * - `regionRestriction.blocked`에 지역 포함 → 불가
     * - `regionRestriction.allowed`가 존재하는데 지역 미포함 → 불가
     */
    fun isPlayableInRegion(details: VideoDetails, region: String = REGION_CODE): Boolean {
        if (!details.embeddable) return false
        if (details.privacyStatus != "public") return false
        val code = region.trim().uppercase(Locale.US)
        if (details.regionBlocked.contains(code)) return false
        val allowed = details.regionAllowed
        if (allowed != null && !allowed.contains(code)) return false
        return true
    }

    /**
     * `search.list` 결과에 `videos.list` 응답을 적용해 재생 가능한 곡만 검색 순서대로 남긴다.
     * - `videosJson`이 null/공백이거나 JSON이 깨져 있으면 `videos.list` 실패로 보고 원본 [songs]를 그대로 돌려준다.
     * - 응답이 정상이면 위 조건을 통과하지 못한 곡과 응답에 아예 없는 ID를 제외한다.
     */
    fun filterPlayable(songs: List<Song>, videosJson: String?): List<Song> {
        if (songs.isEmpty()) return emptyList()
        if (videosJson.isNullOrBlank()) return songs
        val root = try {
            JSONObject(videosJson)
        } catch (_: Exception) {
            return songs
        }
        val details = detailsFromRoot(root)
        return songs.filter { song ->
            val d = details[song.videoId] ?: return@filter false
            isPlayableInRegion(d)
        }
    }

    /** `search.list` 응답 JSON을 [Song] 목록으로 바꾼다. 라이브·예정 방송은 제외한다. */
    fun parseSearchResponse(json: String?): List<Song> {
        if (json.isNullOrBlank()) return emptyList()
        val root = try {
            JSONObject(json)
        } catch (e: Exception) {
            return emptyList()
        }
        val items = root.optJSONArray("items") ?: return emptyList()
        val out = ArrayList<Song>()
        val seen = HashSet<String>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val idObj = item.optJSONObject("id") ?: continue
            val id = idObj.optString("videoId").trim()
            if (id.isEmpty() || !seen.add(id)) continue
            val snippet = item.optJSONObject("snippet") ?: continue
            val live = snippet.optString("liveBroadcastContent", "none")
            if (live == "live" || live == "upcoming") continue
            val title = snippet.optString("title").trim().ifBlank { "(제목 없음)" }
            val channel = snippet.optString("channelTitle").trim()
            val channelId = snippet.optString("channelId").trim()
            val thumb = snippet.optJSONObject("thumbnails")?.let { th ->
                th.optJSONObject("medium")?.optString("url")
                    ?: th.optJSONObject("high")?.optString("url")
                    ?: th.optJSONObject("default")?.optString("url")
            }.orEmpty().ifBlank {
                String.format(Locale.US, YouTubeSearchParser.THUMBNAIL_URL_TEMPLATE, id)
            }
            out.add(
                Song(
                    videoId = id,
                    title = title,
                    channel = channel,
                    durationSec = 0,
                    thumbnailUrl = thumb,
                    tag = SearchQuery.detectTag(title, channel),
                    channelId = channelId,
                )
            )
        }
        return out
    }

    /** HTTP 오류 코드와 응답 본문을 사용자 안내 문구가 담긴 [ApiException]으로 분류한다. */
    fun classifyHttpError(httpCode: Int, body: String?): ApiException {
        val reasonText = reasonsFrom(body).joinToString(",").lowercase(Locale.US)
        return when {
            httpCode == 429 -> ApiException(
                ErrorKind.RATE_LIMITED,
                httpCode,
                "YouTube API 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요. 기존 검색으로 전환합니다."
            )
            httpCode == 403 && (reasonText.contains("quotaexceeded") || reasonText.contains("dailylimitexceeded")) ->
                ApiException(
                    ErrorKind.QUOTA_EXCEEDED,
                    httpCode,
                    "YouTube API 일일 검색 한도를 초과했습니다. 기존 검색으로 전환합니다."
                )
            httpCode == 403 && (reasonText.contains("ratelimitexceeded") || reasonText.contains("userratelimitexceeded")) ->
                ApiException(
                    ErrorKind.RATE_LIMITED,
                    httpCode,
                    "YouTube API 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요. 기존 검색으로 전환합니다."
                )
            httpCode == 403 && (reasonText.contains("accessnotconfigured") || reasonText.contains("servicedisabled")) ->
                ApiException(
                    ErrorKind.API_NOT_ENABLED,
                    httpCode,
                    "YouTube Data API v3가 사용 설정되지 않은 키입니다. Google Cloud Console에서 API를 켜 주세요. 기존 검색으로 전환합니다."
                )
            httpCode == 400 || httpCode == 401 || httpCode == 403 -> ApiException(
                ErrorKind.INVALID_KEY,
                httpCode,
                "YouTube API 키가 올바르지 않거나 사용할 수 없습니다. 설정에서 키를 확인해 주세요. 기존 검색으로 전환합니다."
            )
            else -> ApiException(
                ErrorKind.HTTP_ERROR,
                httpCode,
                "YouTube API 오류(HTTP $httpCode)로 기존 검색으로 전환합니다."
            )
        }
    }

    private fun reasonsFrom(body: String?): List<String> {
        if (body.isNullOrBlank()) return emptyList()
        val out = ArrayList<String>()
        try {
            val root = JSONObject(body)
            val err = root.optJSONObject("error") ?: return out
            val errors = err.optJSONArray("errors")
            if (errors != null) {
                for (i in 0 until errors.length()) {
                    errors.optJSONObject(i)?.optString("reason")?.takeIf { it.isNotBlank() }?.let { out.add(it) }
                }
            }
            err.optString("status").takeIf { it.isNotBlank() }?.let { out.add(it) }
            err.optString("message").takeIf { it.isNotBlank() }?.let { out.add(it) }
        } catch (_: Exception) {
        }
        return out
    }

    /** 앱에서 호출: YouTube Data API v3로 임베드 허용 영상만 검색한다. 실패하면 [ApiException]. */
    @Throws(ApiException::class)
    fun search(apiKey: String, query: String): List<Song> {
        if (query.isBlank()) return emptyList()
        if (!isConfigured(apiKey)) {
            throw ApiException(
                ErrorKind.INVALID_KEY,
                0,
                "YouTube API 키가 설정되지 않았습니다. 기존 검색으로 전환합니다."
            )
        }
        val conn = try {
            (URL(searchUrl(apiKey, query)).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Accept-Language", "ko-KR,ko;q=0.9")
            }
        } catch (e: Exception) {
            throw ApiException(ErrorKind.NETWORK, 0, NETWORK_MESSAGE)
        }
        try {
            val code = try {
                conn.responseCode
            } catch (e: Exception) {
                throw ApiException(ErrorKind.NETWORK, 0, NETWORK_MESSAGE)
            }
            if (code !in 200..299) {
                val body = try {
                    conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }
                throw classifyHttpError(code, body)
            }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val songs = parseSearchResponse(text)
            if (songs.isEmpty()) return songs
            // v1.0.13: 검색 결과 ID를 videos.list 배치 1회로 확인해 임베드 불가·비공개·지역 차단 영상을 제외한다.
            return filterWithVideoDetails(apiKey, songs)
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            throw ApiException(ErrorKind.NETWORK, 0, NETWORK_MESSAGE)
        } finally {
            conn.disconnect()
        }
    }

    /**
     * `videos.list`를 배치 1회 호출해 [filterPlayable]로 걸러낸다.
     * 호출 자체가 네트워크·일시 오류(HTTP 오류 포함)로 실패하면 원본 [songs]를 그대로 사용한다.
     */
    private fun filterWithVideoDetails(apiKey: String, songs: List<Song>): List<Song> {
        val text = try {
            val url = videosUrl(apiKey, songs.map { it.videoId })
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Accept-Language", "ko-KR,ko;q=0.9")
            }
            try {
                val code = conn.responseCode
                if (code in 200..299) {
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        } ?: return songs
        return filterPlayable(songs, text)
    }
}
