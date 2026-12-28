package com.pickle.karaoke

/**
 * YouTube/Google 로그인 화면(`loginMode`)에서 플레이어 WebView가 터치 키보드(소프트 키보드)
 * 위에서도 충분한 크기를 유지할 수 있도록 주변 크롬(사이드바·오른쪽 패널·하단 컨트롤 도크·
 * 예약 바 등)을 숨기고, 로그인 화면을 나갈 때 이전 상태(사이드바 접힘, 화면 크게 보기,
 * 전체화면)를 그대로 복원하기 위한 순수 레이아웃 정책.
 */
object LoginLayout {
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

    /** 로그인 모드에서 WebView 여백(dp) — 화면 가득 채운다. */
    const val LOGIN_WEBVIEW_MARGIN_DP = 0

    /** 왼쪽 사이드바 표시 여부: 로그인 모드이거나 화면 크게 보기면 숨긴다. */
    fun sidebarVisible(loginMode: Boolean, expandedPlayer: Boolean): Boolean =
        !loginMode && !expandedPlayer

    /** 오른쪽 검색/예약 패널 표시 여부: 로그인 모드이거나 화면 크게 보기면 숨긴다. */
    fun rightPanelVisible(loginMode: Boolean, expandedPlayer: Boolean): Boolean =
        !loginMode && !expandedPlayer

    /** 하단 컨트롤 도크(재생 버튼·마이크 바·속도/반주 음량) 표시 여부. */
    fun dockVisible(loginMode: Boolean): Boolean = !loginMode

    /** 하단 '바로 다음 예약곡' 바 표시 여부. */
    fun nextBarVisible(loginMode: Boolean): Boolean = !loginMode

    /** 플레이어 하단 진행 바 표시 여부. */
    fun progressVisible(loginMode: Boolean): Boolean = !loginMode

    /** 플레이어 상단 '화면 크게 보기' 버튼 표시 여부. */
    fun expandButtonVisible(loginMode: Boolean): Boolean = !loginMode

    /** 플레이어 상단 곡 태그 배지 표시 여부. */
    fun songTagBadgeVisible(loginMode: Boolean): Boolean = !loginMode

    fun centerHorizontalPaddingDp(loginMode: Boolean): Int =
        if (loginMode) LOGIN_CENTER_H_PADDING_DP else DEFAULT_CENTER_H_PADDING_DP

    fun centerVerticalPaddingDp(loginMode: Boolean): Int =
        if (loginMode) LOGIN_CENTER_V_PADDING_DP else DEFAULT_CENTER_V_PADDING_DP

    fun playerCardTopMarginDp(loginMode: Boolean): Int =
        if (loginMode) LOGIN_CARD_TOP_MARGIN_DP else DEFAULT_CARD_TOP_MARGIN_DP

    fun webPlayerMarginDp(loginMode: Boolean): Int =
        if (loginMode) LOGIN_WEBVIEW_MARGIN_DP else DEFAULT_WEBVIEW_MARGIN_DP
}
