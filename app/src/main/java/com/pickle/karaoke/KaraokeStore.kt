package com.pickle.karaoke

import android.content.Context

/**
 * 예약 목록 · 즐겨찾기 · 최근 부른 곡 · 화면 설정을 SharedPreferences 에 JSON으로 영구 저장한다.
 * 순수 로직(직렬화·목록 규칙)은 [SongJson] · [KaraokeQueue] · [LibraryLogic] 에 있고 여기서는 저장만 한다.
 */
class KaraokeStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var queue: List<Song>
        get() = SongJson.decode(prefs.getString(KEY_QUEUE, null))
        set(value) { prefs.edit().putString(KEY_QUEUE, SongJson.encode(value)).apply() }

    var favorites: List<Song>
        get() = SongJson.decode(prefs.getString(KEY_FAVORITES, null))
        set(value) { prefs.edit().putString(KEY_FAVORITES, SongJson.encode(value)).apply() }

    var recent: List<Song>
        get() = SongJson.decode(prefs.getString(KEY_RECENT, null))
        set(value) { prefs.edit().putString(KEY_RECENT, SongJson.encode(value)).apply() }

    var autoFilter: Boolean
        get() = prefs.getBoolean(KEY_AUTO_FILTER, true)
        set(value) { prefs.edit().putBoolean(KEY_AUTO_FILTER, value).apply() }

    var autoNext: Boolean
        get() = prefs.getBoolean(KEY_AUTO_NEXT, true)
        set(value) { prefs.edit().putBoolean(KEY_AUTO_NEXT, value).apply() }

    var micVolume: Int
        get() = prefs.getInt(KEY_MIC_VOLUME, 62).coerceIn(0, 100)
        set(value) { prefs.edit().putInt(KEY_MIC_VOLUME, value.coerceIn(0, 100)).apply() }

    var echoStrength: Int
        get() = prefs.getInt(KEY_ECHO, 48).coerceIn(0, 100)
        set(value) { prefs.edit().putInt(KEY_ECHO, value.coerceIn(0, 100)).apply() }

    var accompanimentVolume: Int
        get() = prefs.getInt(KEY_ACCOMP, 77).coerceIn(0, 100)
        set(value) { prefs.edit().putInt(KEY_ACCOMP, value.coerceIn(0, 100)).apply() }

    var speed: Float
        get() = prefs.getFloat(KEY_SPEED, 1.0f).let { if (it in 0.8f..1.2f) it else 1.0f }
        set(value) { prefs.edit().putFloat(KEY_SPEED, value.coerceIn(0.8f, 1.2f)).apply() }

    var sidebarCollapsed: Boolean
        get() = prefs.getBoolean(KEY_SIDEBAR_COLLAPSED, false)
        set(value) { prefs.edit().putBoolean(KEY_SIDEBAR_COLLAPSED, value).apply() }

    var selectedChip: String
        get() = prefs.getString(KEY_CHIP, SearchQuery.DEFAULT_CHIP.name) ?: SearchQuery.DEFAULT_CHIP.name
        set(value) { prefs.edit().putString(KEY_CHIP, value).apply() }

    /** 기본 재생 방식(앱 내 플레이어 / 공식 YouTube 앱 / 기본 브라우저). 저장값이 없으면 앱 내 플레이어. */
    var playbackMode: ExternalPlayback.PlaybackMode
        get() = ExternalPlayback.parseMode(prefs.getString(ExternalPlayback.PREFS_KEY_PLAYBACK_MODE, null))
        set(value) {
            prefs.edit()
                .putString(ExternalPlayback.PREFS_KEY_PLAYBACK_MODE, ExternalPlayback.encodeMode(value))
                .apply()
        }

    /**
     * 사용자가 앱 설정에서 직접 입력한 YouTube Data API v3 키. 기기 `SharedPreferences`에만 저장한다.
     * 비어 있으면 기존(InnerTube·HTML) 검색 + 임베드 차단 기억으로 동작한다.
     */
    var youtubeApiKey: String
        get() = prefs.getString(KEY_YOUTUBE_API_KEY, "") ?: ""
        set(value) { prefs.edit().putString(KEY_YOUTUBE_API_KEY, value.trim()).apply() }

    /** 임베드 재생 실패 영상·채널 기억(자동 스킵·검색 숨김용). */
    var embedBlocklist: EmbedBlocklist
        get() = EmbedBlocklist.fromJson(prefs.getString(KEY_EMBED_BLOCKLIST, null))
        set(value) { prefs.edit().putString(KEY_EMBED_BLOCKLIST, EmbedBlocklist.toJson(value)).apply() }

    companion object {
        const val PREFS_NAME = "pickle_karaoke"
        private const val KEY_QUEUE = "queue_json"
        private const val KEY_FAVORITES = "favorites_json"
        private const val KEY_RECENT = "recent_json"
        private const val KEY_AUTO_FILTER = "auto_filter"
        private const val KEY_AUTO_NEXT = "auto_next"
        private const val KEY_MIC_VOLUME = "mic_volume"
        private const val KEY_ECHO = "echo_strength"
        private const val KEY_ACCOMP = "accompaniment_volume"
        private const val KEY_SPEED = "playback_speed"
        private const val KEY_SIDEBAR_COLLAPSED = "sidebar_collapsed"
        private const val KEY_CHIP = "selected_chip"
        private const val KEY_YOUTUBE_API_KEY = "youtube_api_key"
        private const val KEY_EMBED_BLOCKLIST = "embed_blocklist_json"
    }
}
