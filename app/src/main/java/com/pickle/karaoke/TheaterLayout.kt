package com.pickle.karaoke

/**
 * v1.0.9 `화면 크게 보기`(전체 영상 확장, `expandedPlayer`) 모드의 순수 레이아웃 정책.
 *
 * - `expandedPlayer = true`: 주변 크롬을 **모두** 숨긴다.
 *   왼쪽 사이드바 · 오른쪽 검색/예약 패널 · 상단 헤더(지금 재생 중 · 곡 제목 · 빠른 열기 ·
 *   `화면 크게 보기` 버튼 행) · 플레이어 하단 진행 바 · 하단 컨트롤 도크 · `바로 다음 예약곡` 바,
 *   그리고 플레이어 안의 YouTube 배지 · 곡 태그 배지 · `반주 플레이어로 전환` 버튼까지 숨긴다.
 *   영상 위 오른쪽 위에 떠 있는 `화면 복원` 버튼([floatingRestoreVisible])만 남긴다.
 *   여백/패딩도 0으로 만들어 플레이어 카드(WebView)가 화면 전체를 채우게 한다 —
 *   16:9 YouTube 영상이 좌우 검은 기둥 없이 꽉 찬다.
 * - `expandedPlayer = false`: 이전 레이아웃(로그인 모드 규칙 포함)을 그대로 복원한다.
 * - 로그인 모드(`loginMode`)가 우선한다: 로그인 중에는 확장 상태여도 로그인 레이아웃(크롬 숨김)을
 *   쓰고, 떠 있는 `화면 복원` 버튼도 보이지 않는다.
 */
object TheaterLayout {

    /** 기본 중앙 컬럼 가로 패딩(dp). */
    const val DEFAULT_CENTER_H_PADDING_DP = 14

    /** 기본 중앙 컬럼 상하 패딩(dp). */
    const val DEFAULT_CENTER_V_PADDING_DP = 12

    /** 기본 플레이어 카드 상단 여백(dp). */
    const val DEFAULT_CARD_TOP_MARGIN_DP = 10

    /** 기본 WebView 여백(dp). */
    const val DEFAULT_WEBVIEW_MARGIN_DP = 4

    /** 로그인 모드에서 중앙 컬럼 가로 패딩(dp) — WebView 폭을 최대로 넓힌다. */
    const val LOGIN_CENTER_H_PADDING_DP = 4

    /** 로그인 모드에서 중앙 컬럼 상하 패딩(dp) — WebView 높이를 최대로 넓힌다. */
    const val LOGIN_CENTER_V_PADDING_DP = 4

    /** 로그인 모드에서 플레이어 카드 상단 여백(dp). */
    const val LOGIN_CARD_TOP_MARGIN_DP = 4

    /** 로그인 모드에서 WebView 여백(dp). */
    const val LOGIN_WEBVIEW_MARGIN_DP = 0

    /** 확장 모드에서 중앙 컬럼 패딩 · 플레이어 여백(dp) — 화면 가장자리까지 꽉 채운다. */
    const val EXPANDED_PADDING_DP = 0

    /** 떠 있는 `화면 복원` 버튼의 높이(dp) — 터치 목표 44dp 이상. */
    const val RESTORE_FLOATING_HEIGHT_DP = 48

    /** 왼쪽 사이드바 표시 여부: 로그인 모드이거나 화면 크게 보기(확장)면 숨긴다. */
    fun sidebarVisible(loginMode: Boolean, expandedPlayer: Boolean = false): Boolean =
        !loginMode && !expandedPlayer

    /** 오른쪽 검색/예약 패널 표시 여부: 로그인 모드이거나 확장이면 숨긴다. */
    fun rightPanelVisible(loginMode: Boolean, expandedPlayer: Boolean = false): Boolean =
        !loginMode && !expandedPlayer

    /** 상단 헤더(지금 재생 중·곡 제목·빠른 열기·`화면 크게 보기` 버튼 행) 표시 여부. */
    fun topHeaderVisible(loginMode: Boolean, expandedPlayer: Boolean = false): Boolean =
        !loginMode && !expandedPlayer

    /** 하단 컨트롤 도크(재생 버튼·마이크 바·속도/반주 음량) 표시 여부. */
    fun dockVisible(loginMode: Boolean, expandedPlayer: Boolean = false): Boolean =
        !loginMode && !expandedPlayer

    /** 하단 '바로 다음 예약곡' 바 표시 여부. */
    fun nextBarVisible(loginMode: Boolean, expandedPlayer: Boolean = false): Boolean =
        !loginMode && !expandedPlayer

    /** 플레이어 하단 진행 바 표시 여부. */
    fun progressVisible(loginMode: Boolean, expandedPlayer: Boolean = false): Boolean =
        !loginMode && !expandedPlayer

    /** 플레이어 상단 '화면 크게 보기' 버튼 표시 여부(확장 중에는 헤더와 함께 숨는다). */
    fun expandButtonVisible(loginMode: Boolean, expandedPlayer: Boolean = false): Boolean =
        !loginMode && !expandedPlayer

    /** 영상 위 오른쪽 위에 떠 있는 `화면 복원` 버튼 표시 여부. */
    fun floatingRestoreVisible(loginMode: Boolean, expandedPlayer: Boolean): Boolean =
        expandedPlayer && !loginMode

    /** 플레이어 안 YouTube 배지('▶ YouTube' · 재생 방식 배지) 표시 여부 — 확장 중에는 숨긴다. */
    fun youtubeBadgeVisible(loginMode: Boolean, expandedPlayer: Boolean = false): Boolean =
        !expandedPlayer

    /** 플레이어 안 곡 태그 배지 표시 여부 — 로그인 모드·확장 중에는 숨긴다. */
    fun songTagBadgeVisible(loginMode: Boolean, expandedPlayer: Boolean = false): Boolean =
        !loginMode && !expandedPlayer

    /** 플레이어 안 '반주 플레이어로 전환' 버튼 표시 여부 — 웹/로그인 모드에서만 보이며 확장 중에는 숨긴다. */
    fun switchEmbedVisible(loginMode: Boolean, expandedPlayer: Boolean = false): Boolean =
        !expandedPlayer

    /** 중앙 컬럼 가로 패딩(dp): 확장 0 / 로그인 4 / 기본 14. */
    fun centerHorizontalPaddingDp(loginMode: Boolean, expandedPlayer: Boolean = false): Int = when {
        expandedPlayer && !loginMode -> EXPANDED_PADDING_DP
        loginMode -> LOGIN_CENTER_H_PADDING_DP
        else -> DEFAULT_CENTER_H_PADDING_DP
    }

    /** 중앙 컬럼 상하 패딩(dp): 확장 0 / 로그인 4 / 기본 12. */
    fun centerVerticalPaddingDp(loginMode: Boolean, expandedPlayer: Boolean = false): Int = when {
        expandedPlayer && !loginMode -> EXPANDED_PADDING_DP
        loginMode -> LOGIN_CENTER_V_PADDING_DP
        else -> DEFAULT_CENTER_V_PADDING_DP
    }

    /** 플레이어 카드 상단 여백(dp): 확장 0 / 로그인 4 / 기본 10. */
    fun playerCardTopMarginDp(loginMode: Boolean, expandedPlayer: Boolean = false): Int = when {
        expandedPlayer && !loginMode -> EXPANDED_PADDING_DP
        loginMode -> LOGIN_CARD_TOP_MARGIN_DP
        else -> DEFAULT_CARD_TOP_MARGIN_DP
    }

    /** WebView 여백(dp): 확장 0 / 로그인 0 / 기본 4. */
    fun webPlayerMarginDp(loginMode: Boolean, expandedPlayer: Boolean = false): Int = when {
        expandedPlayer && !loginMode -> EXPANDED_PADDING_DP
        loginMode -> LOGIN_WEBVIEW_MARGIN_DP
        else -> DEFAULT_WEBVIEW_MARGIN_DP
    }
}
