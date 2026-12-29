package com.pickle.karaoke

/**
 * v1.0.4 YouTube/Google 로그인 화면(`loginMode`) 정책의 하위 호환 진입점.
 *
 * 로그인 중에는 플레이어 WebView가 터치 키보드(소프트 키보드) 위에서도 충분한 크기를 유지할 수
 * 있도록 주변 크롬(사이드바·오른쪽 패널·하단 컨트롤 도크·예약 바 등)을 숨기고, 로그인 화면을
 * 나갈 때 이전 상태(사이드바 접힘, 화면 크게 보기, 전체화면)를 그대로 복원한다.
 *
 * v1.0.9부터 실제 정책은 [TheaterLayout]이 로그인 모드와 `화면 크게 보기`(전체 영상 확장)를
 * 함께 계산하며, 이 객체는 이전 시그니처(확장 상태 없음 = 확장 아님)를 그대로 유지하기 위한
 * 위임자다. MainActivity는 [TheaterLayout]을 직접 사용한다.
 */
object LoginLayout {
    /** 기본 중앙 컬럼 가로 패딩(dp). */
    const val DEFAULT_CENTER_H_PADDING_DP = TheaterLayout.DEFAULT_CENTER_H_PADDING_DP

    /** 기본 중앙 컬럼 상하 패딩(dp). */
    const val DEFAULT_CENTER_V_PADDING_DP = TheaterLayout.DEFAULT_CENTER_V_PADDING_DP

    /** 기본 플레이어 카드 상단 여백(dp). */
    const val DEFAULT_CARD_TOP_MARGIN_DP = TheaterLayout.DEFAULT_CARD_TOP_MARGIN_DP

    /** 기본 WebView 여백(dp). */
    const val DEFAULT_WEBVIEW_MARGIN_DP = TheaterLayout.DEFAULT_WEBVIEW_MARGIN_DP

    /** 로그인 모드에서 중앙 컬럼 가로 패딩(dp) — WebView 폭을 최대로 넓힌다. */
    const val LOGIN_CENTER_H_PADDING_DP = TheaterLayout.LOGIN_CENTER_H_PADDING_DP

    /** 로그인 모드에서 중앙 컬럼 상하 패딩(dp) — WebView 높이를 최대로 넓힌다. */
    const val LOGIN_CENTER_V_PADDING_DP = TheaterLayout.LOGIN_CENTER_V_PADDING_DP

    /** 로그인 모드에서 플레이어 카드 상단 여백(dp). */
    const val LOGIN_CARD_TOP_MARGIN_DP = TheaterLayout.LOGIN_CARD_TOP_MARGIN_DP

    /** 로그인 모드에서 WebView 여백(dp) — 화면 가득 채운다. */
    const val LOGIN_WEBVIEW_MARGIN_DP = TheaterLayout.LOGIN_WEBVIEW_MARGIN_DP

    /** 왼쪽 사이드바 표시 여부: 로그인 모드이거나 화면 크게 보기면 숨긴다. */
    fun sidebarVisible(loginMode: Boolean, expandedPlayer: Boolean): Boolean =
        TheaterLayout.sidebarVisible(loginMode, expandedPlayer)

    /** 오른쪽 검색/예약 패널 표시 여부: 로그인 모드이거나 화면 크게 보기면 숨긴다. */
    fun rightPanelVisible(loginMode: Boolean, expandedPlayer: Boolean): Boolean =
        TheaterLayout.rightPanelVisible(loginMode, expandedPlayer)

    /** 하단 컨트롤 도크(재생 버튼·마이크 바·속도/반주 음량) 표시 여부(확장 아님 기준). */
    fun dockVisible(loginMode: Boolean): Boolean =
        TheaterLayout.dockVisible(loginMode, expandedPlayer = false)

    /** 하단 '바로 다음 예약곡' 바 표시 여부(확장 아님 기준). */
    fun nextBarVisible(loginMode: Boolean): Boolean =
        TheaterLayout.nextBarVisible(loginMode, expandedPlayer = false)

    /** 플레이어 하단 진행 바 표시 여부(확장 아님 기준). */
    fun progressVisible(loginMode: Boolean): Boolean =
        TheaterLayout.progressVisible(loginMode, expandedPlayer = false)

    /** 플레이어 상단 '화면 크게 보기' 버튼 표시 여부(확장 아님 기준). */
    fun expandButtonVisible(loginMode: Boolean): Boolean =
        TheaterLayout.expandButtonVisible(loginMode, expandedPlayer = false)

    /** 플레이어 상단 곡 태그 배지 표시 여부(확장 아님 기준). */
    fun songTagBadgeVisible(loginMode: Boolean): Boolean =
        TheaterLayout.songTagBadgeVisible(loginMode, expandedPlayer = false)

    fun centerHorizontalPaddingDp(loginMode: Boolean): Int =
        TheaterLayout.centerHorizontalPaddingDp(loginMode, expandedPlayer = false)

    fun centerVerticalPaddingDp(loginMode: Boolean): Int =
        TheaterLayout.centerVerticalPaddingDp(loginMode, expandedPlayer = false)

    fun playerCardTopMarginDp(loginMode: Boolean): Int =
        TheaterLayout.playerCardTopMarginDp(loginMode, expandedPlayer = false)

    fun webPlayerMarginDp(loginMode: Boolean): Int =
        TheaterLayout.webPlayerMarginDp(loginMode, expandedPlayer = false)
}
