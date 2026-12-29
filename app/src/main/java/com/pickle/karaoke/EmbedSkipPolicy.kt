package com.pickle.karaoke

/**
 * 임베드 재생 오류(IFrame 오류 101/150/153)가 났을 때
 * 검은 웹 재생 화면으로 떨어뜨리지 않고 다음 임베드 허용 후보로 자동 전환하는 순수 정책.
 *
 * - 수동 `유튜브 웹 재생`·`브라우저`·`YouTube 앱` 버튼은 사용자가 직접 누를 때만 동작한다.
 * - 자동 스킵은 사용자가 고른 곡 1곡당 최대 [MAX_AUTO_SKIPS]회까지만 시도해 무한 루프를 막는다.
 */
object EmbedSkipPolicy {
    const val MAX_AUTO_SKIPS = 5

    const val EMBED_BLOCKED_101 = 101
    const val EMBED_BLOCKED_150 = 150
    const val EMBED_BLOCKED_153 = 153

    /** 자동 스킵 시 표시하는 토스트 문구. */
    const val AUTO_SKIP_TOAST = "임베드 차단 영상이라 다음 반주로 자동 전환했습니다"

    /** 자동 스킵 한도에 도달했을 때 오류 오버레이 제목. */
    const val LIMIT_TITLE = "자동 전환 한도(최대 ${MAX_AUTO_SKIPS}회)에 도달했습니다."

    /** 다음 후보가 없을 때 오류 오버레이 제목. */
    const val NO_CANDIDATE_TITLE = "임베드 재생이 제한된 영상입니다."

    /** 임베드 재생이 막히는 YouTube IFrame 오류 코드(101·150·153). */
    fun isEmbedBlockedError(code: Int): Boolean =
        code == EMBED_BLOCKED_101 || code == EMBED_BLOCKED_150 || code == EMBED_BLOCKED_153

    /** 아직 자동 스킵 횟수가 남았는지. */
    fun canAutoSkip(attemptsSoFar: Int): Boolean = attemptsSoFar < MAX_AUTO_SKIPS

    /**
     * 지금 실패한 [current] 다음 순서부터(끝이면 처음으로 돌아가) 차단되지 않은 다음 후보를 고른다.
     * - 이미 시도한 영상([triedVideoIds])과 차단 기억의 영상·반복 실패 채널은 건너뛴다.
     * - 후보가 없으면 null.
     */
    fun nextCandidate(
        current: Song?,
        candidates: List<Song>,
        triedVideoIds: Set<String>,
        blocklist: EmbedBlocklist,
    ): Song? {
        if (candidates.isEmpty()) return null
        val currentId = current?.videoId
        val currentIdx = if (currentId != null) candidates.indexOfFirst { it.videoId == currentId } else -1
        val ordered: List<Song> = if (currentIdx >= 0) {
            val size = candidates.size
            (1 until size).map { offset -> candidates[(currentIdx + offset) % size] }
        } else {
            candidates
        }
        return ordered.firstOrNull { song ->
            song.videoId.isNotBlank() &&
                song.videoId != currentId &&
                !triedVideoIds.contains(song.videoId) &&
                !blocklist.isVideoBlocked(song.videoId) &&
                !blocklist.isChannelRepeated(song)
        }
    }
}
