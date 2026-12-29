package com.pickle.karaoke

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * API 키 없이 받아 온 YouTube 검색 응답(InnerTube JSON 또는 `ytInitialData` HTML)을
 * [Song] 목록으로 바꾸는 순수 파서.
 */
object YouTubeSearchParser {

    const val THUMBNAIL_URL_TEMPLATE = "https://i.ytimg.com/vi/%s/mqdefault.jpg"

    /** "04:01" → 241, "1:02:03" → 3723. 해석할 수 없으면(라이브 등) -1. */
    fun parseDurationLabel(label: String?): Int {
        val text = label?.trim().orEmpty()
        if (text.isEmpty()) return -1
        val parts = text.split(":")
        if (parts.size !in 1..3) return -1
        var total = 0
        for (p in parts) {
            if (p.isEmpty() || p.length > 3 || p.any { !it.isDigit() }) return -1
            total = total * 60 + p.toInt()
        }
        return total
    }

    /** 241 → "04:01", 3723 → "1:02:03" */
    fun formatDuration(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
        else String.format(Locale.US, "%02d:%02d", m, sec)
    }

    /** InnerTube `/youtubei/v1/search` 응답 JSON에서 videoRenderer들을 찾아 순서대로 돌려준다. */
    fun parseInnerTube(json: String?): List<Song> {
        if (json.isNullOrBlank()) return emptyList()
        val root = try {
            JSONObject(json)
        } catch (e: Exception) {
            return emptyList()
        }
        val out = ArrayList<Song>()
        val seen = HashSet<String>()
        collectVideoRenderers(root, out, seen)
        return out
    }

    private fun collectVideoRenderers(node: Any?, out: MutableList<Song>, seen: MutableSet<String>) {
        when (node) {
            is JSONObject -> {
                val vr = node.optJSONObject("videoRenderer")
                if (vr != null) {
                    parseVideoRenderer(vr)?.let { song ->
                        if (seen.add(song.videoId)) out.add(song)
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key == "videoRenderer") continue
                    collectVideoRenderers(node.opt(key), out, seen)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectVideoRenderers(node.opt(i), out, seen)
                }
            }
        }
    }

    private fun textOf(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText").trim()
        if (simple.isNotEmpty()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            val run = runs.optJSONObject(i) ?: continue
            sb.append(run.optString("text"))
        }
        return sb.toString().trim()
    }

    private fun parseVideoRenderer(vr: JSONObject): Song? {
        val id = vr.optString("videoId").trim()
        if (id.isEmpty()) return null
        val title = textOf(vr.optJSONObject("title")).ifBlank { "(제목 없음)" }

        val channel = textOf(vr.optJSONObject("ownerText"))
            .ifBlank { textOf(vr.optJSONObject("longBylineText")) }
            .ifBlank { textOf(vr.optJSONObject("shortBylineText")) }
        val channelId = channelIdOf(vr.optJSONObject("ownerText"))
            .ifBlank { channelIdOf(vr.optJSONObject("longBylineText")) }
            .ifBlank { channelIdOf(vr.optJSONObject("shortBylineText")) }

        // 길이 표시가 없으면 라이브·예고편 등이라 노래방 영상으로 쓰지 않는다.
        val lengthLabel = textOf(vr.optJSONObject("lengthText"))
        val duration = parseDurationLabel(lengthLabel)
        if (duration < 0) return null

        return Song(
            videoId = id,
            title = title,
            channel = channel,
            durationSec = duration,
            thumbnailUrl = String.format(Locale.US, THUMBNAIL_URL_TEMPLATE, id),
            tag = SearchQuery.detectTag(title, channel),
            channelId = channelId,
        )
    }

    /** byline runs[0].navigationEndpoint.browseEndpoint.browseId에서 채널 ID를 꺼낸다. */
    private fun channelIdOf(obj: JSONObject?): String {
        val run = obj?.optJSONArray("runs")?.optJSONObject(0) ?: return ""
        val endpoint = run.optJSONObject("navigationEndpoint") ?: return ""
        return endpoint.optJSONObject("browseEndpoint")?.optString("browseId")?.trim().orEmpty()
    }

    /**
     * `https://www.youtube.com/results?search_query=...` HTML에서 `ytInitialData` JSON을 꺼내
     * 같은 파서로 읽는다.
     */
    fun parseHtmlSearchPage(html: String?): List<Song> {
        val data = extractInitialDataJson(html) ?: return emptyList()
        return parseInnerTube(data)
    }

    /** HTML 안의 `var ytInitialData = {...};` 또는 `"ytInitialData":{...}` 에서 JSON 객체 문자열을 꺼낸다. */
    fun extractInitialDataJson(html: String?): String? {
        if (html.isNullOrBlank()) return null
        var from = 0
        while (true) {
            val idx = html.indexOf("ytInitialData", from)
            if (idx < 0) return null
            from = idx + 1
            val brace = html.indexOf('{', idx)
            if (brace < 0) return null
            // 키와 객체 사이에는 따옴표·대괄호·공백·구분자만 있어야 한다(설명 문장이면 다음 후보로)
            val between = html.substring(idx + "ytInitialData".length, brace)
            if (!between.all { it == '"' || it == '\'' || it == ']' || it == ':' || it == '=' || it.isWhitespace() }) continue
            val json = extractBalancedObject(html, brace) ?: continue
            if (json.contains("videoRenderer")) return json
        }
    }

    /** [start]가 '{'인 위치에서 문자열/이스케이프를 고려해 짝이 맞는 '}'까지 잘라낸다. */
    fun extractBalancedObject(text: String, start: Int): String? {
        if (start !in text.indices || text[start] != '{') return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until text.length) {
            val c = text[i]
            if (inString) {
                if (escaped) escaped = false
                else if (c == '\\') escaped = true
                else if (c == '"') inString = false
                continue
            }
            when (c) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return text.substring(start, i + 1)
                }
            }
        }
        return null
    }
}
