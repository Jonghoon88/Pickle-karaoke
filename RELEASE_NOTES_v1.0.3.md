# 피클 노래방 (Pickle Karaoke) v1.0.3

SHA-256: d09a9de9eef7f71d98fd5e7cdc172c63110c3dcf419fcb02310c68f7168c0496

## 설치 파일
- `PickleKaraoke-v1.0.3-dark.apk` (4,711,052 bytes)
- 버전: `versionName = "1.0.3"`, `versionCode = 4`

## 변경 사항

### 1) YouTube 로그인 버튼 (본인 Google 계정 · YouTube Premium 공식 혜택)
왼쪽 사이드바 하단 `업데이트 확인` 위에 **`YouTube 로그인`** 버튼(`btnYouTubeLogin`)을 추가했습니다.

- 버튼을 누르면 **같은 플레이어 `webPlayer` WebView**를 `webMode = true`(일반 모바일 Chrome UA, `WebPlayback.WEB_MODE_USER_AGENT`)로 전환해 Google 공식 로그인 주소(`https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com`)를 엽니다.
- 로그인 완료 후 돌아오기 쉽도록 상단 **`반주 플레이어로 전환`** 버튼이 로그인 화면에서도 계속 보입니다. 누르면 노래방 반주 플레이어(임베드)로 돌아옵니다.
- 로그인 상태는 쿠키 존재 여부로 확인해 버튼 문구를 `YouTube 로그인됨 · 재로그인`으로 바꿔 보여 줍니다. 다시 누르면 언제든 재로그인할 수 있습니다.
- 광고 차단·유료(프리미엄) 기능 우회·주행 제한 우회 코드는 넣지 않았습니다. YouTube 공식 로그인 페이지를 그대로 여는 것만 하며, 로그인 후에는 YouTube가 제공하는 공식 Premium 혜택 그대로 광고 없이 시청합니다.

### 2) 쿠키 영구 저장 (앱을 껐다 켜도 YouTube 로그인 유지)
- `MainActivity` WebView 초기화 시 `CookieManager.getInstance()`로 `setAcceptCookie(true)` · `setAcceptThirdPartyCookies(webPlayer, true)`를 설정합니다.
- `onPause()`, `onStop()`, `onPageFinished()`에서 `CookieManager.getInstance().flush()`를 호출해 로그인 쿠키를 디스크에 즉시 기록합니다.
- 로그인 흐름 중 `accounts.google.com`, `myaccount.google.com`, `m.youtube.com`, `accounts.youtube.com`, `google.co.kr` 등 정상 Google 인증 호스트가 막히지 않도록 `WebPlayback.isWebPlaybackHost`를 보완했습니다(`google.co.kr` · `googleapis.com` · `ggpht.com` 추가).

### 3) 버전 · 테스트
- `versionName = "1.0.3"`, `versionCode = 4`. UI의 `업데이트 확인 (v1.0.3)` 표기를 갱신했습니다.
- 단위 테스트 135개 전부 통과(기존 125개 + 신규 10개): `YouTubeLoginContractTest` — `btnYouTubeLogin` 사이드바 배치, `CookieManager` `flush` / `setAcceptThirdPartyCookies` 설정, `google.co.kr` 등 허용 호스트 계약, 로그인 쿠키 판별, 로그인 화면에서 `반주 플레이어로 전환` 버튼 노출, 광고 차단·우회 코드 부재 검증.

## 서명
- v1.0.0~v1.0.2와 **동일한 릴리스 서명 키**로 서명되어, 기존 곡 목록·설정을 유지한 채 덮어쓰기 설치됩니다.
- 서명 인증서 지문: `695e3c3e48e25b3f3e1142d654cc19f008083f154acbcc2294a7939fea5fbfe7`

## 업데이트 방법
- 앱 사이드바 하단 `업데이트 확인 (v1.0.3)` → `다운로드 및 설치` (SHA-256 검증 후 덮어쓰기 설치)
- 또는 GitHub Releases `v1.0.3`에서 `PickleKaraoke-v1.0.3-dark.apk`를 내려받아 설치

이 앱은 일반 안드로이드 태블릿용이며 차량 주행 제한 우회·차량 연동 기능을 포함하지 않습니다.
