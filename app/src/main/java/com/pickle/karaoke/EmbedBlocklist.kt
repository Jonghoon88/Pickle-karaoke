package com.pickle.karaoke

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * 임베드 재생이 막힌 영상·채널을 기기에 기억하는 순수 모델.
 *
 * - `videoIds`: IFrame 오류(101/150/153)로 재생에 실패한 영상 ID 목록 — 다음 검색부터 제외한다.
 * - `channelFails`: 채널(제목 소문자 / 채널 ID)별 실패 횟수 — 2회 이상 반복 실패한 채널은 제외,
 *   1회 실패한 채널은 목록 맨 뒤로 후순위 배치한다.
 *
 * JSON 직렬화는 `org.json`을 사용해 단위 테스트에서 그대로 검증할 수 있다.
 */
data class EmbedBlocklist(
    val videoIds: List<String> = emptyList(),
    val channelFails: Map<String, Int> = emptyMap(),
) {
    fun isEmpty(): Boolean = videoIds.isEmpty() && channelFails.isEmpty()

    fun isVideoBlocked(videoId: String): Boolean = videoIds.contains(videoId.trim())

    /** 이 곡 채널의 최대 실패 횟수(채널 제목 키 / 채널 ID 키 중 큰 값). */
    fun failCountFor(song: Song): Int {
        val keys = channelKeys(song)
        return keys.maxOfOrNull { channelFails[it] ?: 0 } ?: 0
    }

    /** 같은 채널에서 [REPEAT_THRESHOLD]회 이상 실패했는지(검색에서 제외 대상). */
    fun isChannelRepeated(song: Song): Boolean = failCountFor(song) >= REPEAT_THRESHOLD

    /** 한 번이라도 실패한 채널인지(후순위 배치 대상). */
    fun isChannelKnown(song: Song): Boolean = failCountFor(song) >= 1

    /** 반복 실패(제외 대상)로 기억된 채널 수. 채널 제목 키만 세어 중복 계상을 피한다. */
    fun repeatedChannelCount(): Int =
        channelFails.count { it.key.startsWith(CHANNEL_TITLE_PREFIX) && it.value >= REPEAT_THRESHOLD }

    companion object {
        /** 같은 채널이 이 횟수 이상 실패하면 검색 결과에서 제외한다. */
        const val REPEAT_THRESHOLD = 2
        const val MAX_VIDEO_IDS = 300
        const val MAX_CHANNEL_KEYS = 200
        const val CHANNEL_TITLE_PREFIX = "t:"
        const val CHANNEL_ID_PREFIX = "c:"

        val EMPTY = EmbedBlocklist()

        fun channelTitleKey(title: String): String =
            CHANNEL_TITLE_PREFIX + title.trim().lowercase(Locale.US)

        fun channelIdKey(channelId: String): String = CHANNEL_ID_PREFIX + channelId.trim()

        /** 곡의 채널을 식별하는 키 목록(채널 제목·채널 ID). 비어 있으면 빈 목록. */
        fun channelKeys(song: Song): List<String> {
            val keys = ArrayList<String>(2)
            if (song.channel.isNotBlank()) keys.add(channelTitleKey(song.channel))
            if (song.channelId.isNotBlank()) keys.add(channelIdKey(song.channelId))
            return keys
        }

        fun fromJson(raw: String?): EmbedBlocklist {
            if (raw.isNullOrBlank()) return EMPTY
            return try {
                val root = JSONObject(raw)
                val ids = ArrayList<String>()
                root.optJSONArray("videoIds")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val id = arr.optString(i).trim()
                        if (id.isNotEmpty() && id !in ids) ids.add(id)
                    }
                }
                val fails = LinkedHashMap<String, Int>()
                root.optJSONObject("channelFails")?.let { o ->
                    val keys = o.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = o.optInt(k, 0)
                        if (k.isNotBlank() && v > 0) fails[k] = v
                    }
                }
                EmbedBlocklist(ids, fails)
            } catch (e: Exception) {
                EMPTY
            }
        }

        fun toJson(blocklist: EmbedBlocklist): String {
            val root = JSONObject()
            val arr = JSONArray()
            blocklist.videoIds.forEach { arr.put(it) }
            root.put("videoIds", arr)
            val fails = JSONObject()
            blocklist.channelFails.forEach { (k, v) -> fails.put(k, v) }
            root.put("channelFails", fails)
            return root.toString()
        }

        /**
         * 실패한 곡을 기록한다.
         * - 영상 ID는 맨 뒤에 추가하고 오래된 항목부터 [MAX_VIDEO_IDS]개까지 유지한다.
         * - 채널 제목·채널 ID 키의 실패 횟수를 각각 1씩 올린다(최대 [MAX_CHANNEL_KEYS]개 키).
         */
        fun recordFailure(blocklist: EmbedBlocklist, song: Song): EmbedBlocklist {
            val id = song.videoId.trim()
            if (id.isEmpty()) return blocklist
            val ids = (blocklist.videoIds.filterNot { it == id } + id).let {
                if (it.size > MAX_VIDEO_IDS) it.takeLast(MAX_VIDEO_IDS) else it
            }
            val fails = LinkedHashMap(blocklist.channelFails)
            for (key in channelKeys(song)) {
                fails[key] = (fails[key] ?: 0) + 1
            }
            val trimmed = if (fails.size > MAX_CHANNEL_KEYS) {
                fails.entries.sortedBy { -it.value }.take(MAX_CHANNEL_KEYS)
                    .associate { it.key to it.value }
            } else {
                fails
            }
            return EmbedBlocklist(ids, trimmed)
        }

        /**
         * 검색 결과에 차단 기억을 적용한다.
         * 1) 실패한 영상 ID는 제외
         * 2) [REPEAT_THRESHOLD]회 이상 반복 실패한 채널은 제외
         * 3) 1회 실패한 채널은 순서를 유지한 채 맨 뒤로 후순위 배치
         */
        fun apply(songs: List<Song>, blocklist: EmbedBlocklist): List<Song> {
            if (blocklist.isEmpty()) return songs
            val kept = ArrayList<Song>(songs.size)
            val deprioritized = ArrayList<Song>()
            for (song in songs) {
                if (blocklist.isVideoBlocked(song.videoId)) continue
                if (blocklist.isChannelRepeated(song)) continue
                if (blocklist.isChannelKnown(song)) deprioritized.add(song) else kept.add(song)
            }
            kept.addAll(deprioritized)
            return kept
        }

        /** 차단 기억으로 숨겨진(제외된) 항목 수. 후순위 배치는 숨김으로 세지 않는다. */
        fun countHidden(songs: List<Song>, blocklist: EmbedBlocklist): Int {
            if (blocklist.isEmpty()) return 0
            return songs.count { blocklist.isVideoBlocked(it.videoId) || blocklist.isChannelRepeated(it) }
        }
    }
}
