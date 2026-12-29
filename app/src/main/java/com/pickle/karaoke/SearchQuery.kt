package com.pickle.karaoke

import java.util.Locale

/**
 * 검색어 구성 · 칩 · 반주 자동 필터 · 노래방 번호 태그 감지의 순수 로직.
 */
object SearchQuery {
    enum class Chip(val label: String, val suffix: String) {
        /** 기본 모드: TJ·금영 구분 없이 "<검색어> 노래방"으로 통합 검색 */
        ALL("통합", ""),
        TJ("TJ 노래방", "TJ 노래방"),
        KY("금영", "금영 노래방"),
        MR("MR", "MR 반주"),
        POP("팝송", "karaoke"),
    }

    /** 기본 선택 칩은 통합 검색. */
    val DEFAULT_CHIP: Chip = Chip.ALL

    /**
     * ASCII 약어(`TJ`·`KY`·`MR`·`INST`)는 앞뒤가 영문·숫자가 아닐 때만 일치시킨다.
     * → `Instagram`·`instead`·`lucky` 같은 일반 단어 오탐 방지, `TJ노래방`·`MR/가사`는 일치.
     */
    private fun asciiToken(token: String): Regex =
        Regex("(?<![a-z0-9])${Regex.escape(token)}(?![a-z0-9])")

    private val TJ_TOKEN = asciiToken("tj")
    private val KY_TOKEN = asciiToken("ky")
    private val MR_TOKEN = asciiToken("mr")
    private val INST_TOKEN = asciiToken("inst")

    /** 노래방·반주 화이트리스트 신호(한국어·영문 구문). */
    private val KARAOKE_WORD_SIGNALS = listOf(
        "금영", "노래방", "반주", "반주기", "가라오케", "karaoke",
        "instrumental", "off vocal", "offvocal", "off-vocal", "오프보컬",
        "연주", "트로트 반주", "싱어롱", "노래연습",
    )

    /** 노래방·반주 화이트리스트 신호(ASCII 단어 경계 약어). */
    private val KARAOKE_TOKEN_SIGNALS = listOf(TJ_TOKEN, KY_TOKEN, MR_TOKEN, INST_TOKEN)

    /**
     * 노이즈 단어(직캠·라이브·커버 등)가 있어도 명시적 노래방/MR/반주 신호가 있으면
     * 반주 영상으로 인정한다. (예: `[은성반주기] … /악보/MR/가사`, `직캠처럼 보이는 TJ 노래방 영상`)
     */
    private val STRONG_KARAOKE_WORD_SIGNALS = listOf(
        "금영", "노래방", "반주", "반주기", "가라오케", "karaoke",
        "instrumental", "off vocal", "offvocal", "off-vocal", "오프보컬",
        "트로트 반주", "싱어롱", "노래연습",
    )
    private val STRONG_KARAOKE_TOKEN_SIGNALS = listOf(TJ_TOKEN, KY_TOKEN, MR_TOKEN)

    /** 전용 반주 신호(2순위): 반주기·MR·karaoke·instrumental·off vocal·inst 등. */
    private val ACCOMPANIMENT_WORD_SIGNALS = listOf(
        "반주", "반주기", "karaoke", "instrumental",
        "off vocal", "offvocal", "off-vocal", "오프보컬",
    )
    private val ACCOMPANIMENT_TOKEN_SIGNALS = listOf(MR_TOKEN, INST_TOKEN)

    /** 반주가 아닌 영상(가사/커버/라이브/직캠/쇼츠/플레이리스트 등)을 거르는 노이즈 신호. */
    private val NOISE_WORD_SIGNALS = listOf(
        "직캠", "안무", "티저", "리액션", "예능", "쇼츠", "뮤직비디오",
        "커버", "불러보았", "라이브", "1시간", "모음", "플레이리스트",
        "가사/lyrics", "fan cam", "dance practice", "live stage",
        "라이브 무대", "콘서트 실황",
    )

    private val NOISE_TOKEN_SIGNALS = listOf(
        asciiToken("fancam"), asciiToken("teaser"), asciiToken("reaction"),
        asciiToken("shorts"), asciiToken("m/v"), asciiToken("mv"),
        asciiToken("music video"), asciiToken("lyrics"), asciiToken("cover"),
        asciiToken("playlist"),
    )

    /**
     * 최종 검색어.
     * - 통합(ALL) 칩은 브랜드 접미사를 붙이지 않는다 → TJ·금영·개인 MR·가사 영상이 한 번에 섞여 나온다.
     * - TJ/금영/MR/팝송 칩을 고르면 해당 칩의 키워드를 붙인다.
     * - 반주 자동 필터가 켜져 있고 검색어에 아직 노래방/반주 신호가 없으면 `노래방`을 붙인다.
     * - 원문이 비어 있으면 빈 문자열(검색하지 않음).
     */
    fun buildQuery(raw: String, chip: Chip?, autoFilter: Boolean): String {
        val base = raw.trim()
        if (base.isEmpty()) return ""
        val withChip = if (chip != null && chip.suffix.isNotBlank()) "$base ${chip.suffix}" else base
        if (!autoFilter) return withChip.trim()
        val already = hasKaraokeSignal(withChip)
        return if (already) withChip.trim() else "$withChip 노래방".trim()
    }

    fun hasKaraokeSignal(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return KARAOKE_WORD_SIGNALS.any { lower.contains(it) } ||
            KARAOKE_TOKEN_SIGNALS.any { it.containsMatchIn(lower) }
    }

    fun hasNoiseSignal(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return NOISE_WORD_SIGNALS.any { lower.contains(it) } ||
            NOISE_TOKEN_SIGNALS.any { it.containsMatchIn(lower) }
    }

    /** 노이즈 단어가 있어도 지우지 않는 명시적 노래방·MR·반주 신호. */
    fun hasStrongKaraokeSignal(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return STRONG_KARAOKE_WORD_SIGNALS.any { lower.contains(it) } ||
            STRONG_KARAOKE_TOKEN_SIGNALS.any { it.containsMatchIn(lower) }
    }

    /**
     * 반주 자동 필터 적용.
     * - 필터가 꺼져 있으면 원래 순서·그대로.
     * - 켜져 있으면 노래방/반주 화이트리스트 신호가 있어야만 유지한다.
     * - 노이즈 단어(직캠·라이브·커버·가사/Lyrics 등)가 있으면 명시적 노래방·MR·반주 신호가
     *   있을 때만 유지한다.
     * - 유지된 영상은 1) TJ/금영 브랜드(또는 번호 태그) → 2) 반주기·MR·karaoke·instrumental
     *   → 3) 기타 노래방 신호 순으로 안정 정렬한다(동순위는 원래 YouTube 순서 유지).
     * - 엄격 필터가 모든 결과를 지워 0곡이 되면 기존 느슨한 필터 결과로 폴백해 빈 화면을 막는다.
     */
    fun filterResults(songs: List<Song>, autoFilter: Boolean): List<Song> {
        if (!autoFilter) return songs
        val strict = songs.filter { song ->
            val text = "${song.title} ${song.channel}"
            hasKaraokeSignal(text) && (!hasNoiseSignal(text) || hasStrongKaraokeSignal(text))
        }
        val kept = strict.ifEmpty {
            songs.filter { song ->
                val text = "${song.title} ${song.channel}"
                hasKaraokeSignal(text) || !hasNoiseSignal(text)
            }
        }
        return rankResults(kept)
    }

    /** 1순위: TJ·금영·KY 브랜드 또는 `TJ 52341`·`금영 46218` 같은 노래방 번호 태그. */
    private fun isBrandKaraoke(song: Song): Boolean {
        if (detectTag(song.title, song.channel).isNotEmpty()) return true
        val lower = "${song.title} ${song.channel}".lowercase(Locale.US)
        return lower.contains("금영") || TJ_TOKEN.containsMatchIn(lower) || KY_TOKEN.containsMatchIn(lower)
    }

    /** 2순위: 반주기·MR·반주·karaoke·instrumental·off vocal·inst 전용 반주 신호. */
    private fun hasAccompanimentSignal(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return ACCOMPANIMENT_WORD_SIGNALS.any { lower.contains(it) } ||
            ACCOMPANIMENT_TOKEN_SIGNALS.any { it.containsMatchIn(lower) }
    }

    private fun rankTier(song: Song): Int = when {
        isBrandKaraoke(song) -> 1
        hasAccompanimentSignal("${song.title} ${song.channel}") -> 2
        else -> 3
    }

    /** 동순위는 원래 순서를 그대로 유지하는 안정 정렬. */
    private fun rankResults(songs: List<Song>): List<Song> {
        if (songs.size < 2) return songs
        return songs.withIndex()
            .sortedWith(compareBy<IndexedValue<Song>> { rankTier(it.value) }.thenBy { it.index })
            .map { it.value }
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
