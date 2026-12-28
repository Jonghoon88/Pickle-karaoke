# 피클 노래방 (Pickle Karaoke) v1.0.5

SHA-256: 17404a947c32245fe9581e1404b58970e1b88f88f27abcd18206c33c40ad9318

## 설치 파일
- `PickleKaraoke-v1.0.5-dark.apk` (4,727,136 bytes)
- 버전: `versionName = "1.0.5"`, `versionCode = 6`

## 변경 사항

### 1) 앱 밖에서 재생 — `공식 YouTube 앱` · `기본 브라우저`
- Google은 앱 안 WebView에서의 YouTube 로그인을 `"로그인할 수 없음 — 브라우저 또는 앱이 안전하지 않을 수 있습니다"`로 차단합니다. 이 제한을 우회하지 않고, 곡을 **공식 YouTube 앱** 또는 **기본 브라우저**로 열어 재생할 수 있는 정식 재생 방식을 추가했습니다.
- **`공식 YouTube 앱`** 모드: `https://www.youtube.com/watch?v=<videoId>`를 공식 YouTube 패키지(`com.google.android.youtube`)로 명시적 `ACTION_VIEW` 실행합니다. 설치되어 있지 않으면 `공식 YouTube 앱이 설치되어 있지 않아 기본 브라우저로 엽니다` 안내 후 기본 브라우저로 대체합니다.
- **`기본 브라우저`** 모드: `ACTION_VIEW` + `CATEGORY_BROWSABLE`로 엽니다. 가능하면 공식 YouTube 앱이 가로채지 않도록 일반 https 주소를 처리하는 기본 브라우저 앱을 찾아 패키지를 지정하고, 찾지 못하면 패키지 없는 표준 `ACTION_VIEW`로 엽니다.
- 외부로 여는 곡은 유효한 영상 ID만 허용하며(`ExternalPlayback.sanitizeVideoId`), 잘못된 주소는 열지 않고 안내합니다.
- 외부 모드에서도 고른 곡이 **`최근 부른 곡`**·`이전곡` 기록과 현재 곡 표시에 그대로 남습니다. 외부 앱은 앱이 재생 상태를 제어할 수 없으므로, `재생`·`처음부터` 버튼은 같은 곡을 다시 외부에서 엽니다.
- 앱 안 WebView의 로그인 세션을 외부로 옮기지 않으며, 광고 차단·정책 우회 기능은 없습니다. 로그인 상태는 공식 YouTube 앱·브라우저 자체의 YouTube 계정으로 유지됩니다.

### 2) 기본 재생 방식 선택 · 저장
- 사이드바의 기존 `YouTube 로그인` 버튼을 **`재생 방식 · 외부 열기`** 버튼으로 바꾸었습니다. 버튼을 누르면 `앱 내 플레이어` · `공식 YouTube 앱` · `기본 브라우저` 중 기본 재생 방식을 고르는 다이얼로그가 열리고, Google WebView 로그인 제한 안내와 지금 재생 중인 곡을 바로 외부에서 여는 `YouTube 앱` · `브라우저` 버튼을 함께 보여 줍니다.
- `설정 · 마이크` 다이얼로그에도 같은 **기본 재생 방식** 선택(3개 버튼)과 안내를 추가했습니다.
- 선택한 방식은 `SharedPreferences`(`playback_mode`)에 저장됩니다. 저장값이 없으면 기존 동작인 `앱 내 플레이어`를 그대로 유지합니다.
- 플레이어 상단에 **`YouTube 앱`** · **`브라우저`** 빠른 열기 버튼을 추가해, `앱 내 플레이어` 모드에서도 지금 재생 중인 곡을 한 번에 앱 밖에서 열 수 있습니다. 오류 오버레이의 `YouTube에서 열기`도 공식 YouTube 앱(없으면 기본 브라우저)으로 연결됩니다.
- 플레이어 상단 배지에 현재 기본 모드(`▶ YouTube 앱` / `▶ 기본 브라우저`)를 표시합니다.

### 3) Android 11+ 패키지 가시성
- `AndroidManifest.xml`에 `<queries>`를 추가해 공식 YouTube 패키지(`com.google.android.youtube`)와 `ACTION_VIEW` + `CATEGORY_BROWSABLE`(http/https) 인텐트를 처리하는 브라우저 앱을 조회할 수 있게 했습니다.

### 4) 유지되는 사항
- 앱 내 플레이어(YouTube IFrame 임베드, 오류 101/150이면 모바일 웹 자동 전환), 검색·예약·즐겨찾기·최근 곡, 블루투스 마이크 에코, 앱 내 업데이트는 그대로 유지했습니다.
- 광고 차단·유료 기능 우회·차량 연동 코드는 없습니다. 공식 YouTube 패키지와 표준 `ACTION_VIEW`만 사용합니다.

### 5) 버전 · 테스트
- `versionName = "1.0.5"`, `versionCode = 6`. UI의 `업데이트 확인 (v1.0.5)` 표기를 갱신했습니다.
- 단위 테스트 **173개 전부 통과**(기존 144개 + 신규 29개 `ExternalPlaybackTest`): `PlaybackMode` 라벨·직렬화·기본값, `OFFICIAL_YOUTUBE_PACKAGE == "com.google.android.youtube"`, `watchUrl`·영상 ID 검증(공백/구분자/경로/길이 거부), 외부 모드 판별, 빠른 열기·배지·문구, `KaraokeStore` 저장 계약, 레이아웃(`btnPlaybackMode`, `btnQuickYouTubeApp`, `btnQuickBrowser`, `dialog_playback_mode`, 설정 다이얼로그)·매니페스트 `<queries>`·문자열 계약, `MainActivity`의 공식 YouTube 앱 우선 실행·`ActivityNotFoundException` 대체·브라우저 패키지 조회·`playSong` 외부 분기·최근 곡 기록 검증.

## 서명
- v1.0.0~v1.0.4와 **동일한 릴리스 서명 키**로 서명되어, 기존 곡 목록·설정을 유지한 채 덮어쓰기 설치됩니다.
- 서명 인증서 지문: `695e3c3e48e25b3f3e1142d654cc19f008083f154acbcc2294a7939fea5fbfe7`

## 업데이트 방법
- 앱 사이드바 하단 `업데이트 확인 (v1.0.5)` → `다운로드 및 설치` (SHA-256 검증 후 덮어쓰기 설치)
- 또는 GitHub Releases `v1.0.5`에서 `PickleKaraoke-v1.0.5-dark.apk`를 내려받아 설치

이 앱은 일반 안드로이드 태블릿용이며 차량 주행 제한 우회·차량 연동 기능을 포함하지 않습니다.
