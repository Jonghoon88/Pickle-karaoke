package com.pickle.karaoke

import java.util.Locale

/**
 * 검색어 구성 · 칩 · 반주 자동 필터 · 노래방 번호 태그 감지의 순수 로직.
 *
 * v1.0.11 반주 자동 필터는 "엄격 2단계" 구조다.
 *  - Tier 1: TJ·금영·KY·태진 공식 브랜드/채널과 `TJ 52341`·`KY.4011` 같은 노래방 번호 태그
 *  - Tier 2: MR·반주·반주기·karaoke·instrumental·off vocal·inst·멜로디제거 등 명확한 반주 신호
 *  - Tier 3: `노래방`·`가라오케`·`연주` 같은 단순 단어 매칭뿐인 애매한 비공식 영상
 *
 * 비반주 노이즈(커버·라이브·직캠·브이로그·회식·`노래방에 가보았다` 등)는 공식 TJ/금영/KY/태진·
 * 은성반주기 채널이 아닌 한 항상 차단한다. `가사`·`lyrics`·`듣기`처럼 정품 반주 제목에도 흔한
 * 약한 표기는 Tier 1/2 핵심 반주 신호가 함께 있을 때만 허용한다. Tier 1/2 결과가 1건이라도 있으면
 * Tier 3만 남은 애매한 영상은 결과에서 완전히 제외한다.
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

    private fun hangulWord(word: String): Regex =
        Regex("(?<![가-힣])${Regex.escape(word)}(?![가-힣])")

    private val TJ_TOKEN = asciiToken("tj")
    private val KY_TOKEN = asciiToken("ky")
    private val MR_TOKEN = asciiToken("mr")
    private val INST_TOKEN = asciiToken("inst")
    private val TAEJIN_TOKEN = asciiToken("taejin")

    /** 가수 `태진아` 오탐을 피하기 위해 바로 뒤에 `아`가 오면 태진 브랜드로 보지 않는다. */
    private val TAEJIN_BRAND = Regex("태진(?!아)")

    /** 노래방·반주 화이트리스트 신호(한국어·영문 구문). */
    private val KARAOKE_WORD_SIGNALS = listOf(
        "금영", "노래방", "반주", "반주기", "가라오케", "karaoke",
        "instrumental", "off vocal", "offvocal", "off-vocal", "오프보컬",
        "연주", "트로트 반주", "싱어롱", "노래연습", "은성반주기",
        "노래방 번호", "노래방번호", "멜로디제거",
    )

    /** 노래방·반주 화이트리스트 신호(ASCII 단어 경계 약어·브랜드). */
    private val KARAOKE_TOKEN_SIGNALS = listOf(
        TJ_TOKEN, KY_TOKEN, MR_TOKEN, INST_TOKEN, TAEJIN_BRAND, TAEJIN_TOKEN,
    )

    /** Tier 2 핵심 반주 신호(한국어·영문 구문): MR·반주·반주기·karaoke·instrumental·off vocal 등. */
    private val ACCOMPANIMENT_WORD_SIGNALS = listOf(
        "반주", "반주기", "karaoke", "instrumental",
        "off vocal", "offvocal", "off-vocal", "오프보컬",
        "멜로디제거", "노래방 번호", "노래방번호",
    )
    private val ACCOMPANIMENT_TOKEN_SIGNALS = listOf(MR_TOKEN, INST_TOKEN)

    /** Tier 1 공식 브랜드(한국어) — TJ·금영·KY·태진. `은성반주기`는 `반주기`(Tier 2)로 분류한다. */
    private val BRAND_WORD_SIGNALS = listOf("금영")
    private val BRAND_TOKEN_SIGNALS = listOf(TJ_TOKEN, KY_TOKEN, TAEJIN_BRAND, TAEJIN_TOKEN)

    /**
     * 강한 비반주 노이즈: 제목·채널에 있으면 공식 TJ/금영/KY/태진·은성반주기 채널이 아닌 한
     * 반주 신호가 함께 있어도 통과시키지 않는다.
     */
    private val HARD_NOISE_WORD_SIGNALS = listOf(
        "노래방에", "노래방에서", "노래방서", "가보았", "가봤", "회식", "커버",
        "불러보", "불러봤", "불러봄", "열창", "라이브", "리액션", "브이로그",
        "코인노래방", "후기", "챌린지", "직캠", "콘서트", "쇼츠", "일반인",
        "강의", "레슨", "연습", "떼창", "듀엣", "안무", "티저", "예능",
        "뮤직비디오", "1시간", "모음", "플레이리스트", "라이브 무대", "콘서트 실황",
    )

    private val HARD_NOISE_TOKEN_SIGNALS = listOf(
        asciiToken("fancam"), asciiToken("teaser"), asciiToken("reaction"),
        asciiToken("shorts"), asciiToken("m/v"), asciiToken("mv"),
        asciiToken("music video"), asciiToken("cover"), asciiToken("live"),
        asciiToken("vlog"), asciiToken("challenge"), asciiToken("fan cam"),
        asciiToken("dance practice"), asciiToken("live stage"), asciiToken("duet"),
        asciiToken("playlist"),
    )

    /** `오프보컬`은 정상 반주 신호이므로 `보컬` 노이즈에서 제외한다. */
    private val VOCAL_NOISE = Regex("(?<!오프)보컬")
    private val KONO_NOISE = hangulWord("코노")

    /**
     * 약한 비반주 표기: `가사`·`lyrics`·`듣기`는 정품 반주 제목(`/악보/MR/가사` 등)에도 흔해
     * 핵심 반주 신호(Tier 1/2)가 함께 있을 때만 허용한다.
     */
    private val SOFT_NOISE_WORD_SIGNALS = listOf("가사", "듣기")
    private val SOFT_NOISE_TOKEN_SIGNALS = listOf(asciiToken("lyrics"))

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

    /** 강한 비반주 노이즈(커버·라이브·직캠·브이로그·회식·`노래방에` 등). */
    fun hasHardNoiseSignal(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return HARD_NOISE_WORD_SIGNALS.any { lower.contains(it) } ||
            HARD_NOISE_TOKEN_SIGNALS.any { it.containsMatchIn(lower) } ||
            VOCAL_NOISE.containsMatchIn(lower) ||
            KONO_NOISE.containsMatchIn(lower)
    }

    /** 약한 비반주 표기(`가사`·`lyrics`·`듣기`) — 핵심 반주 신호가 있으면 허용된다. */
    fun hasSoftNoiseSignal(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return SOFT_NOISE_WORD_SIGNALS.any { lower.contains(it) } ||
            SOFT_NOISE_TOKEN_SIGNALS.any { it.containsMatchIn(lower) }
    }

    fun hasNoiseSignal(text: String): Boolean =
        hasHardNoiseSignal(text) || hasSoftNoiseSignal(text)

    /** 공식 채널 문맥(노래방·karaoke·공식·official·미디어·반주 등). */
    private val OFFICIAL_CHANNEL_CONTEXT = listOf(
        "노래방", "karaoke", "공식", "official", "media", "미디어",
        "반주", "엔터테인먼트", "entertainment",
    )

    /**
     * 공식 TJ·금영·KY·태진·은성반주기 채널인지. 공식 채널은 비반주 노이즈 예외를 둔다.
     * `DJ KY` 같은 개인 이니셜 채널 오탐을 막기 위해 TJ/KY/태진 약어는 노래방·karaoke·공식 등
     * 공식 채널 문맥이 함께 있을 때만 인정한다.
     */
    fun isOfficialChannel(channel: String): Boolean {
        val lower = channel.lowercase(Locale.US)
        if (lower.isBlank()) return false
        if (lower.contains("금영") || lower.contains("은성반주기")) return true
        val hasBrand = TJ_TOKEN.containsMatchIn(lower) || KY_TOKEN.containsMatchIn(lower) ||
            TAEJIN_BRAND.containsMatchIn(lower) || TAEJIN_TOKEN.containsMatchIn(lower)
        if (!hasBrand) return false
        return OFFICIAL_CHANNEL_CONTEXT.any { lower.contains(it) }
    }

    /** 노이즈 단어가 있어도 지우지 않는 명시적 노래방·MR·반주 신호(호환용). */
    fun hasStrongKaraokeSignal(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return ACCOMPANIMENT_WORD_SIGNALS.any { lower.contains(it) } ||
            ACCOMPANIMENT_TOKEN_SIGNALS.any { it.containsMatchIn(lower) } ||
            isBrandText(lower)
    }

    private fun isBrandText(lower: String): Boolean =
        BRAND_WORD_SIGNALS.any { lower.contains(it) } ||
            BRAND_TOKEN_SIGNALS.any { it.containsMatchIn(lower) }

    /**
     * 반주 자동 필터 적용.
     * - 필터가 꺼져 있으면 원래 순서·그대로.
     * - 켜져 있으면 노래방/반주 화이트리스트 신호가 있는 영상만 후보로 남긴다.
     * - 강한 비반주 노이즈는 공식 TJ/금영/KY/태진·은성반주기 채널이 아닌 한 항상 제외한다.
     * - 약한 노이즈(`가사`·`lyrics`·`듣기`)는 Tier 1/2 핵심 반주 신호가 함께 있을 때만 유지한다.
     * - Tier 1/2(공식 브랜드·번호 태그 또는 반주기·MR·karaoke·instrumental 등) 결과가 1건 이상 있으면
     *   단순 `노래방` 단어 매칭(Tier 3)뿐인 애매한 비공식 영상은 결과에서 완전히 제외한다.
     * - 유지된 영상은 1) TJ/금영/KY/태진 브랜드·번호 태그 → 2) 반주기·MR·karaoke·instrumental
     *   → 3) 기타 노래방 신호 순으로 안정 정렬한다(동순위는 원래 YouTube 순서 유지).
     * - 엄격 필터 결과가 0곡이면 노이즈가 없는 원본 영상만으로 폴백한다(비반주 노이즈는 절대 통과시키지 않음).
     */
    fun filterResults(songs: List<Song>, autoFilter: Boolean): List<Song> {
        if (!autoFilter) return songs
        val strict = songs.filter { isAccompanimentCandidate(it) }
        val hasCoreTier = strict.any { coreTier(it) <= 2 }
        val kept = if (hasCoreTier) strict.filter { coreTier(it) <= 2 } else strict
        val finalList = kept.ifEmpty {
            songs.filter { song -> !hasNoiseSignal("${song.title} ${song.channel}") }
        }
        return rankResults(finalList)
    }

    private fun isAccompanimentCandidate(song: Song): Boolean {
        val text = "${song.title} ${song.channel}"
        if (!hasKaraokeSignal(text)) return false
        val official = isOfficialChannel(song.channel)
        if (hasHardNoiseSignal(text)) return official
        if (hasSoftNoiseSignal(text)) return official || coreTier(song) <= 2
        return true
    }

    /** Tier 1: TJ·금영·KY·태진 브랜드/채널 또는 `TJ 52341`·`KY.4011` 같은 노래방 번호 태그. */
    private fun isBrandKaraoke(song: Song): Boolean {
        if (detectTag(song.title, song.channel).isNotEmpty()) return true
        val lower = "${song.title} ${song.channel}".lowercase(Locale.US)
        return isBrandText(lower)
    }

    /** Tier 2: 반주기·MR·반주·karaoke·instrumental·off vocal·inst·멜로디제거 등 핵심 반주 신호. */
    private fun hasAccompanimentSignal(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return ACCOMPANIMENT_WORD_SIGNALS.any { lower.contains(it) } ||
            ACCOMPANIMENT_TOKEN_SIGNALS.any { it.containsMatchIn(lower) }
    }

    private fun coreTier(song: Song): Int = when {
        isBrandKaraoke(song) -> 1
        hasAccompanimentSignal("${song.title} ${song.channel}") -> 2
        else -> 3
    }

    /** 동순위는 원래 순서를 그대로 유지하는 안정 정렬. */
    private fun rankResults(songs: List<Song>): List<Song> {
        if (songs.size < 2) return songs
        return songs.withIndex()
            .sortedWith(compareBy<IndexedValue<Song>> { coreTier(it.value) }.thenBy { it.index })
            .map { it.value }
    }

    private val TJ_TAG = Regex("""(?i)(?:태진|(?<![a-z])TJ)\s*(?:노래방)?\s*[-#.]?\s*(\d{3,6})\b""")
    private val KY_TAG = Regex("""(?i)(?:금영|(?<![a-z])KY)\s*(?:노래방)?\s*[-#.]?\s*(\d{3,6})\b""")

    /** 제목·채널에서 `TJ 52341` / `KY.4011` / `금영 46218` 같은 노래방 번호를 찾는다. 없으면 빈 문자열. */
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
