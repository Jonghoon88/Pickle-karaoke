package com.pickle.karaoke

/**
 * 예약 목록(큐)의 순수 로직. Android 의존성 없이 JUnit으로 검증한다.
 *
 * 규칙
 * - 같은 영상(videoId)은 예약 목록에 한 번만 들어간다.
 * - 최대 [MAX_QUEUE] 곡까지 보관한다.
 * - 재생이 시작된 곡은 목록에서 빠지고([popFirst]), 남은 곡이 다음 차례가 된다.
 * - `위` 버튼은 한 칸 위로 올린다(0번은 그대로).
 */
object KaraokeQueue {
    const val MAX_QUEUE = 50

    fun add(queue: List<Song>, song: Song, max: Int = MAX_QUEUE): List<Song> {
        if (song.videoId.isBlank()) return queue
        if (queue.any { it.videoId == song.videoId }) return queue
        if (queue.size >= max) return queue
        return queue + song
    }

    fun removeAt(queue: List<Song>, index: Int): List<Song> {
        if (index !in queue.indices) return queue
        return queue.filterIndexed { i, _ -> i != index }
    }

    fun moveUp(queue: List<Song>, index: Int): List<Song> {
        if (index <= 0 || index !in queue.indices) return queue
        val mutable = queue.toMutableList()
        val prev = mutable[index - 1]
        mutable[index - 1] = mutable[index]
        mutable[index] = prev
        return mutable
    }

    fun clear(queue: List<Song>): List<Song> = emptyList()

    fun next(queue: List<Song>): Song? = queue.firstOrNull()

    /** 큐 맨 앞 곡을 꺼낸다. 비어 있으면 (같은 목록, null). */
    fun popFirst(queue: List<Song>): Pair<List<Song>, Song?> {
        val head = queue.firstOrNull() ?: return queue to null
        return queue.drop(1) to head
    }

    fun contains(queue: List<Song>, videoId: String): Boolean =
        queue.any { it.videoId == videoId }
}

/**
 * 즐겨찾기 · 최근 부른 곡 · 이전 곡 스택의 순수 로직.
 */
object LibraryLogic {
    const val MAX_FAVORITES = 100
    const val MAX_RECENT = 30
    const val MAX_HISTORY = 30

    fun isFavorite(favorites: List<Song>, videoId: String): Boolean =
        favorites.any { it.videoId == videoId }

    /** 즐겨찾기 토글: 있으면 빼고, 없으면 맨 앞에 추가한다. */
    fun toggleFavorite(favorites: List<Song>, song: Song, max: Int = MAX_FAVORITES): List<Song> {
        if (song.videoId.isBlank()) return favorites
        if (isFavorite(favorites, song.videoId)) {
            return favorites.filterNot { it.videoId == song.videoId }
        }
        return (listOf(song) + favorites).take(max)
    }

    fun removeFavorite(favorites: List<Song>, videoId: String): List<Song> =
        favorites.filterNot { it.videoId == videoId }

    /** 최근 부른 곡: 맨 앞으로 올리고 중복은 하나만, 최대 [max]개. */
    fun addRecent(recent: List<Song>, song: Song, max: Int = MAX_RECENT): List<Song> {
        if (song.videoId.isBlank()) return recent
        return (listOf(song) + recent.filterNot { it.videoId == song.videoId }).take(max)
    }

    fun clearRecent(): List<Song> = emptyList()

    /** `이전곡` 버튼용 재생 기록 스택에 현재 곡을 쌓는다(같은 곡 연속은 하나만). */
    fun pushHistory(history: List<Song>, song: Song, max: Int = MAX_HISTORY): List<Song> {
        if (song.videoId.isBlank()) return history
        return (listOf(song) + history.filterNot { it.videoId == song.videoId }).take(max)
    }

    /** `이전곡` 버튼: 스택 맨 위(가장 최근에 부른 곡)를 꺼낸다. */
    fun popHistory(history: List<Song>): Pair<List<Song>, Song?> {
        val head = history.firstOrNull() ?: return history to null
        return history.drop(1) to head
    }
}
