package com.pickle.karaoke

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * API 키 없이 YouTube 검색 결과(영상 ID · 제목 · 채널 · 길이 · 썸네일)를 가져온다.
 *
 * 시도 순서
 * 1. InnerTube `POST /youtubei/v1/search` (공개 웹 클라이언트 키, 영상 필터)
 * 2. 같은 요청 필터 없이
 * 3. `GET https://www.youtube.com/results?search_query=...` HTML의 `ytInitialData` 파싱
 * 모두 실패하면 [IOException]을 던지고, 화면은 인앱 WebView YouTube 검색 폴백을 안내한다.
 */
object YouTubeSearchClient {
    const val INNERTUBE_KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
    const val INNERTUBE_SEARCH_URL = "https://www.youtube.com/youtubei/v1/search"
    const val HTML_SEARCH_BASE = "https://www.youtube.com/results?search_query="
    const val WEB_CLIENT_VERSION = "2.20240726.00.00"
    /** InnerTube `params` — 검색 결과를 영상만 표시 */
    const val PARAMS_VIDEOS_ONLY = "EgIQAQ%3D%3D"
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13; Tablet) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    /** InnerTube 검색 요청 본문(순수 함수 — 단위 테스트 대상). */
    fun innerTubeBody(query: String, filterVideosOnly: Boolean, clientVersion: String = WEB_CLIENT_VERSION): String {
        val context = JSONObject().put(
            "client",
            JSONObject()
                .put("clientName", "WEB")
                .put("clientVersion", clientVersion)
                .put("hl", "ko")
                .put("gl", "KR")
        )
        val body = JSONObject()
            .put("context", context)
            .put("query", query)
        if (filterVideosOnly) body.put("params", PARAMS_VIDEOS_ONLY)
        return body.toString()
    }

    /** HTML 검색 페이지 URL(순수 함수). */
    fun htmlSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return "$HTML_SEARCH_BASE$encoded&hl=ko&gl=KR"
    }

    /** 앱에서 호출: 위 시도 순서대로 검색한다. 결과가 없거나 실패하면 IOException. */
    @Throws(IOException::class)
    fun search(query: String): List<Song> {
        if (query.isBlank()) return emptyList()
        val errors = StringBuilder()
        for (filter in listOf(true, false)) {
            try {
                val songs = innerTubeSearch(query, filter)
                if (songs.isNotEmpty()) return songs
            } catch (e: Exception) {
                errors.append("innertube(filter=$filter): ${e.message}; ")
            }
        }
        try {
            val songs = htmlSearch(query)
            if (songs.isNotEmpty()) return songs
            errors.append("html: 결과 없음; ")
        } catch (e: Exception) {
            errors.append("html: ${e.message}; ")
        }
        throw IOException("YouTube 검색 실패 — $errors")
    }

    fun innerTubeSearch(query: String, filterVideosOnly: Boolean): List<Song> {
        val url = "$INNERTUBE_SEARCH_URL?key=$INNERTUBE_KEY&prettyPrint=false"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 10_000
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Accept-Language", "ko-KR,ko;q=0.9")
            setRequestProperty("Origin", "https://www.youtube.com")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val body = innerTubeBody(query, filterVideosOnly).toByteArray(Charsets.UTF_8)
            conn.setFixedLengthStreamingMode(body.size)
            conn.outputStream.use { it.write(body) }
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return YouTubeSearchParser.parseInnerTube(text)
        } finally {
            conn.disconnect()
        }
    }

    fun htmlSearch(query: String): List<Song> {
        val conn = (URL(htmlSearchUrl(query)).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 12_000
            requestMethod = "GET"
            setRequestProperty("Accept", "text/html,application/xhtml+xml")
            setRequestProperty("Accept-Language", "ko-KR,ko;q=0.9")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            val html = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return YouTubeSearchParser.parseHtmlSearchPage(html)
        } finally {
            conn.disconnect()
        }
    }

    fun formatQueryForLog(query: String): String = query.lowercase(Locale.US).trim()
}
