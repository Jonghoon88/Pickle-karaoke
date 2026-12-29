package com.pickle.karaoke

import org.json.JSONArray
import org.json.JSONObject

/**
 * 노래방 한 곡(YouTube 영상 1개)을 나타내는 순수 모델.
 * 예약 목록·즐겨찾기·최근 부른 곡은 모두 이 모델의 JSON 배열로 SharedPreferences 에 저장된다.
 */
data class Song(
    val videoId: String,
    val title: String,
    val channel: String = "",
    val durationSec: Int = 0,
    val thumbnailUrl: String = "",
    val tag: String = "",
    /** YouTube 채널 ID(있으면 차단 채널 기억에 함께 사용). */
    val channelId: String = "",
) {
    val durationLabel: String get() = YouTubeSearchParser.formatDuration(durationSec)

    /** 카드 부제: `TJ 52341 · TJ노래방 · 04:01` (비어 있는 항목은 생략) */
    fun subtitle(): String = listOf(tag, channel, if (durationSec > 0) durationLabel else "")
        .filter { it.isNotBlank() }
        .joinToString(" · ")
}

object SongJson {
    fun toJson(song: Song): JSONObject = JSONObject().apply {
        put("videoId", song.videoId)
        put("title", song.title)
        put("channel", song.channel)
        put("durationSec", song.durationSec)
        put("thumbnailUrl", song.thumbnailUrl)
        put("tag", song.tag)
        put("channelId", song.channelId)
    }

    fun fromJson(o: JSONObject): Song? {
        val id = o.optString("videoId").trim()
        if (id.isEmpty()) return null
        return Song(
            videoId = id,
            title = o.optString("title").ifBlank { "(제목 없음)" },
            channel = o.optString("channel"),
            durationSec = o.optInt("durationSec", 0).coerceAtLeast(0),
            thumbnailUrl = o.optString("thumbnailUrl"),
            tag = o.optString("tag"),
            channelId = o.optString("channelId"),
        )
    }

    fun encode(list: List<Song>): String {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        return arr.toString()
    }

    /** 깨진 JSON·잘못된 항목은 조용히 건너뛰고 읽을 수 있는 항목만 돌려준다. */
    fun decode(raw: String?): List<Song> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<Song>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                fromJson(o)?.let { out.add(it) }
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }
}
