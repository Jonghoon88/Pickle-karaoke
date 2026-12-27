package com.pickle.karaoke

import java.util.Locale

/**
 * 검색어 구성 · 칩 · 반주 자동 필터 · 노래방 번호 태그 감지의 순수 로직.
 */
object SearchQuery {
    enum class Chip(val label: String, val suffix: String) {
        TJ("TJ 노래방", "TJ 노래방"),
        KY("금영", "금영 노래방"),
        MR("MR", "MR 반주"),
        POP("팝송", "karaoke"),
    }

    private val KARAOKE_SIGNALS = listOf(
        "tj", "금영", "ky", "노래방", "반주", "mr", "karaoke", "가라오케",
        "instrumental", "off vocal", "offvocal", "inst", "연주", "트로트 반주",
    )

    private val NOISE_SIGNALS = listOf(
        "직캠", "fancam", "fan cam", "dance practice", "안무", "티저", "teaser",
        "reaction", "리액션", "예능", "shorts", "쇼츠", "뮤직비디오", "m/v", "mv ",
        "music video", "live stage", "라이브 무대", "콘서트 실황",
    )

    /**
     * 최종 검색어.
     * - 칩을 고르면 해당 칩의 키워드를 붙인다.
     * - 반주 자동 필터가 켜져 있고 검색어에 아직 노래방/반주 신호가 없으면 `노래방`을 붙인다.
     * - 원문이 비어 있으면 빈 문자열(검색하지 않음).
     */
    fun buildQuery(raw: String, chip: Chip?, autoFilter: Boolean): String {
        val base = raw.trim()
        if (base.isEmpty()) return ""
        val withChip = if (chip != null) "$base ${chip.suffix}" else base
        if (!autoFilter) return withChip.trim()
        val lower = withChip.lowercase(Locale.US)
        val already = KARAOKE_SIGNALS.any { lower.contains(it) }
        return if (already) withChip.trim() else "$withChip 노래방".trim()
    }

    fun hasKaraokeSignal(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return KARAOKE_SIGNALS.any { lower.contains(it) }
    }

    fun hasNoiseSignal(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return NOISE_SIGNALS.any { lower.contains(it) }
    }

    /**
     * 반주 자동 필터 적용.
     * - 필터가 꺼져 있으면 그대로.
     * - 노래방/반주 신호가 있으면 무조건 유지(노이즈 단어가 있어도).
     * - 신호가 없고 노이즈 신호(직캠·댄스 연습·티저 등)가 있으면 제외.
     */
    fun filterResults(songs: List<Song>, autoFilter: Boolean): List<Song> {
        if (!autoFilter) return songs
        return songs.filter { song ->
            val text = "${song.title} ${song.channel}"
            if (hasKaraokeSignal(text)) true else !hasNoiseSignal(text)
        }
    }

    private val TJ_TAG = Regex("""(?i)\bTJ\s*(?:노래방)?\s*[-#]?\s*(\d{3,6})\b""")
    private val KY_TAG = Regex("""(?i)(?:금영|KY)\s*(?:노래방)?\s*[-#]?\s*(\d{3,6})\b""")

    /** 제목·채널에서 `TJ 52341` / `금영 46218` 같은 노래방 번호를 찾는다. 없으면 빈 문자열. */
    fun detectTag(title: String, channel: String): String {
        val text = "$title $channel"
        TJ_TAG.find(text)?.let { return "TJ ${it.groupValues[1]}" }
        KY_TAG.find(text)?.let { return "금영 ${it.groupValues[1]}" }
        return ""
    }

    /** 썸네일 배지 색 분류용: tj / ky / mr / "" */
    fun tagKind(tag: String): String = when {
        tag.startsWith("TJ", ignoreCase = true) -> "tj"
        tag.startsWith("금영", ignoreCase = true) -> "ky"
        tag.contains("MR", ignoreCase = true) -> "mr"
        else -> ""
    }
}
