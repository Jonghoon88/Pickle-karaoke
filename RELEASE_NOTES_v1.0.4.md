# 피클 노래방 (Pickle Karaoke) v1.0.4

SHA-256: da5288a32c0a04a9fde3b85fb4ec12786a39b27d1fd49344f5aa1fc6deb1f6d6

## 설치 파일
- `PickleKaraoke-v1.0.4-dark.apk` (4,711,856 bytes)
- 버전: `versionName = "1.0.4"`, `versionCode = 5`

## 변경 사항

### 1) YouTube 로그인 화면에서 터치 키보드가 올라와도 화면이 잘리지 않음
- 로그인 모드(`loginMode == true`)에서는 왼쪽 사이드바·오른쪽 검색/예약 패널·하단 재생/마이크 도크(`dock`)·`바로 다음 예약곡` 바(`nextBar`)·진행 바·`화면 크게 보기` 버튼을 자동으로 숨겨, 플레이어 `playerCard`와 `webPlayer`가 화면 가득 차도록 했습니다.
- 로그인 모드에서는 중앙 컬럼 여백과 플레이어 카드/WebView 여백을 최소화해(가로 패딩 14→4dp, 세로 패딩 12→4dp, 카드 상단 10→4dp, WebView 여백 4→0dp) 소프트 키보드가 올라와도 Google 로그인 페이지가 충분히 보입니다.
- 로그인 상태 배지(`● YouTube 로그인`)와 상단 **`반주 플레이어로 전환`** 버튼은 항상 보이며, 누르면 이전 화면 배치(사이드바 접힘·화면 크게 보기·전체화면)를 그대로 복원합니다.
- `AndroidManifest.xml`의 `android:windowSoftInputMode="adjustResize"`를 유지해 키보드가 올라오면 WebView 영역이 줄어들며 Google 로그인 폼을 스크롤할 수 있습니다.

### 2) WebView 터치 포커스·키보드 입력 수정
- `activity_main.xml`의 `webPlayer`에 `android:focusable="true"`, `android:focusableInTouchMode="true"`를 추가했습니다.
- `setupWebView()`에서 `webPlayer.isFocusable = true`, `webPlayer.isFocusableInTouchMode = true`, 터치(`ACTION_DOWN`/`ACTION_UP`) 시 `requestFocus()`를 호출하는 `setOnTouchListener`를 설정했습니다. 리스너는 `false`를 반환해 WebView가 탭·스크롤·입력창 포커스를 정상적으로 받습니다.
- `openYouTubeLogin()`에서 `webPlayer.requestFocus(View.FOCUS_DOWN)`으로 포커스를 WebView로 옮겨, 입력창을 터치하면 터치 키보드로 이메일·비밀번호를 입력할 수 있습니다.

### 3) 유지되는 사항
- `CookieManager` 쿠키 영구 저장(`setAcceptCookie(true)`, `setAcceptThirdPartyCookies(webPlayer, true)`, `flush()`)과 허용 호스트(`WebPlayback`)는 그대로 유지했습니다.
- 광고 차단·유료 기능 우회·차량 연동 코드는 없습니다. Google 공식 로그인 페이지만 엽니다.

### 4) 버전 · 테스트
- `versionName = "1.0.4"`, `versionCode = 5`. UI의 `업데이트 확인 (v1.0.4)` 표기를 갱신했습니다.
- 단위 테스트 144개 전부 통과(기존 135개 + 신규 9개): `LoginLayoutTest` — 로그인 모드에서 사이드바·오른쪽 패널·도크·예약 바·진행 바 숨김/복원 정책, 여백 축소, `webPlayer` `focusable`/`focusableInTouchMode` 속성, 터치 포커스·`requestFocus(View.FOCUS_DOWN)`, `applyLoginLayout()` 적용·복원, `adjustResize` 유지, 쿠키 영구 저장 유지 검증.

## 서명
- v1.0.0~v1.0.3과 **동일한 릴리스 서명 키**로 서명되어, 기존 곡 목록·설정을 유지한 채 덮어쓰기 설치됩니다.
- 서명 인증서 지문: `695e3c3e48e25b3f3e1142d654cc19f008083f154acbcc2294a7939fea5fbfe7`

## 업데이트 방법
- 앱 사이드바 하단 `업데이트 확인 (v1.0.4)` → `다운로드 및 설치` (SHA-256 검증 후 덮어쓰기 설치)
- 또는 GitHub Releases `v1.0.4`에서 `PickleKaraoke-v1.0.4-dark.apk`를 내려받아 설치

이 앱은 일반 안드로이드 태블릿용이며 차량 주행 제한 우회·차량 연동 기능을 포함하지 않습니다.
