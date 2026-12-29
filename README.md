# 피클 노래방 (Pickle Karaoke) v1.0.8

안드로이드 태블릿 가로 모드(1920×1080 기준, 반응형)용 **YouTube 노래방 앱**입니다.
URL/API 키 입력 없이 유튜브에서 노래방 반주 영상을 검색하고, 예약 목록·즐겨찾기·최근 부른 곡을 관리하며,
블루투스 마이크 + 소프트웨어 에코 DSP로 실시간 노래를 부를 수 있습니다.

- **앱 이름**: 피클 노래방
- **패키지명**: `com.pickle.karaoke`
- **버전**: `versionName = "1.0.8"`, `versionCode = 9`
- **SDK**: `minSdk 26` (Android 8) / `targetSdk 34` (Android 14) / `compileSdk 34`
- **화면**: 가로 모드(`sensorLandscape`) · 피클 매트 다크 팔레트 · 왼쪽 사이드바 + 중앙 플레이어 + 오른쪽 검색/예약 패널
- **설치 파일**: GitHub Releases `v1.0.8` → `PickleKaraoke-v1.0.8-dark.apk`
- **저장소**: https://github.com/Jonghoon88/Pickle-karaoke

이 앱은 일반 안드로이드 태블릿용 앱이며, 차량 주행 제한 우회나 차량 연동 기능은 포함하지 않습니다.

## v1.0.8 변경 사항
- **`반주 자동 필터`를 엄격한 노래방 화이트리스트로 강화**: 차량에서 `내눈물모아`를 `통합` 검색했을 때 `[가사/Lyrics]`·일반 보컬·커버·라이브 영상이 섞여 나오던 문제를 고쳤습니다.
  - 필터가 켜져 있으면 제목·채널에 **노래방/반주 신호**가 있는 영상만 남깁니다: `TJ`·`금영`·`KY`·`노래방`·`반주`·`반주기`·`MR`·`karaoke`·`가라오케`·`instrumental`·`off vocal`·`offvocal`·`inst`·`연주`·`싱어롱`·`노래연습`.
  - `[가사/Lyrics]`·`가사/lyrics`·`lyrics`·`cover`·`커버`·`불러보았`·`라이브`·`직캠`·`리액션`·`shorts`·`쇼츠`·`뮤직비디오`·`m/v`·`music video`·`teaser`·`티저`·`1시간`·`모음`·`플레이리스트`·`playlist` 같은 비반주 영상은 **명시적 노래방/MR/반주 신호(`TJ`·`금영`·`KY`·`노래방`·`반주`·`반주기`·`MR`·`karaoke`·`instrumental`·`off vocal`)가 없는 한 제외**합니다. 실제 반주 영상인 `[은성반주기] 내눈물모아 - 서지원 /악보/MR/가사`는 `반주기`·`MR` 신호가 있어 그대로 유지됩니다.
  - **우선순위 안정 정렬**: ① TJ·금영·KY 브랜드/노래방 번호 태그(`TJ 52341`, `금영 46218`) → ② 반주기·MR·반주·karaoke·instrumental·off vocal·inst → ③ 기타 노래방 신호(예: `노래방`, `가라오케`, `연주`) 순으로 배치하고, 같은 순위 안에서는 원래 YouTube 검색 순서를 그대로 지킵니다.
  - **안전 폴백**: 엄격 필터 결과가 0곡이면(희귀곡 등) 기존 느슨한 필터 결과로 폴백해 빈 화면이 되지 않습니다.
  - `TJ`·`KY`·`MR`·`inst` 같은 ASCII 약어는 **단어 경계**로 일치시켜 `Instagram`·`instead`·`Lucky`·`Whisky` 같은 일반 단어 오탐을 막았습니다.
- **YouTube Data API v3 `maxResults` 25 → 50**: `search.list` 쿼터(100 units)는 같으므로 최대 50개를 받아 엄격 필터가 진짜 노래방·MR 영상을 더 많이 남기도록 했습니다(API 최대 허용치 50).
- **버전**: `versionName = "1.0.8"`, `versionCode = 9` (`업데이트 확인 (v1.0.8)`). 이전 버전과 같은 릴리스 서명 키로 서명되어 덮어쓰기 설치됩니다.

## v1.0.7 변경 사항
- **`폰으로 키 보내기` (같은 Wi-Fi/핫스팟에서 휴대폰으로 YouTube Data API v3 키 전송)**: 차량/태블릿에서 39자 API 키를 가려진 입력란에 손으로 치다 오타가 나기 쉬워, 휴대폰에서 붙여넣어 보내는 방법을 추가했습니다.
  - `설정 · 마이크` → **`폰으로 키 보내기`**를 누르면 앱 안에서 **일회성 로컬 HTTP 서버**(`ServerSocket`, `0.0.0.0` 바인딩, 기본 `8787~8799` 포트, 사용 중이면 임시 포트)가 열리고, **6자리 일회성 토큰** 경로(`http://<태블릿 IP>:<포트>/k/<token>`)와 이를 담은 **큰 QR 코드**(`com.google.zxing:core`, 카메라 권한 불필요)를 보여 줍니다.
  - 태블릿 IP는 `NetworkInterface`에서 사설 IPv4 후보(`wlan*`/`swlan*`/`ap*`/`eth*`/`rndis*`, `192.168.*`·`10.*`·`172.16~31.*`)를 우선 선택하고, 찾지 못하면 안내 문구를 표시합니다.
  - 휴대폰에서 QR을 찍거나 주소를 열면 **모바일용 다크 한국어 폼**(키 붙여넣기 입력란, `보기/숨기기` 토글, 붙여넣으면 평문으로 확인, `전송` 버튼)이 뜹니다. 전송된 키는 공백·제어문자를 정리하고 길이/문자를 검증한 뒤 **기기에 즉시 저장**하고, 서버를 바로 종료하며, 다이얼로그 상태를 `상태: 설정됨 · YouTube API 임베드 허용 필터 사용 중`으로 갱신하고 `휴대폰에서 API 키를 받아 저장했습니다!` 토스트를 띄웁니다.
  - 전송 성공·`중지`·다이얼로그 닫기·**3분 타임아웃** 중 먼저 오는 시점에 서버 소켓을 즉시 닫습니다. 토큰이 틀린 요청은 404로 거절합니다. 키 값은 응답 HTML·로그·토스트·오류 문구 어디에도 다시 쓰지 않습니다.
- **API 키 입력란 `보기/숨기기` 토글**: 입력란 옆 버튼으로 `textPassword`(기본 숨김) ↔ `textVisiblePassword`(평문)를 전환하며, 전환해도 커서 위치를 유지합니다.
- **마이크 볼륨 커브·에코 튜닝(실차 테스트 피드백 반영)**:
  - 마이크 볼륨을 `0..2배` 선형에서 **제곱 커브 `0..0.9배`**로 바꿨습니다(`0% = 0f` 완전 무음, `50% ≈ 0.225`, `100% = 0.9`). 예전에는 조금만 올려도 과증폭·하울링이 생겼지만, 이제 낮은 구간을 촘촘하게 미세 조절할 수 있습니다.
  - 에코는 **딜레이 `200ms`**(노래방 체감 구간 180~220ms), `wet = 0..0.85`, **`feedback = wet × 0.70` (상한 0.65)**로 바꿔 에코 강도 조절이 귀에 뚜렷하게 느껴집니다(`0%`면 완전히 dry).
  - `AcousticEchoCanceler`·`NoiseSuppressor`·`AutomaticGainControl`은 추가하지 않고 기존 `VOICE_COMMUNICATION` 입력을 유지했습니다.
  - 저장된 마이크 볼륨·에코 값은 앱 시작·마이크 시작·슬라이더 조작 시 즉시 반영됩니다.
- **버전**: `versionName = "1.0.7"`, `versionCode = 8` (`업데이트 확인 (v1.0.7)`). 이전 버전과 같은 릴리스 서명 키로 서명되어 덮어쓰기 설치됩니다.

## v1.0.6 변경 사항
- **YouTube Data API v3 공식 임베드 필터 (`videoEmbeddable=true`)**: 왼쪽 사이드바 `설정 · 마이크` 다이얼로그에 **`YouTube Data API v3 키`** 입력란을 추가했습니다. Google Cloud Console에서 발급한 키를 붙여 넣고 **`키 저장`**을 누르면 이 기기 `SharedPreferences`에만 저장되며, 이후 검색은 `https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&videoEmbeddable=true&maxResults=25&regionCode=KR&relevanceLanguage=ko&q=...&key=...`로 임베드 허용 영상만 받아옵니다. **`키 삭제`**로 저장된 키를 지울 수 있습니다.
  - 키는 공개 저장소 코드·리소스·커밋·로그·토스트·오류 메시지 어디에도 넣지 않습니다(화면에는 `설정됨`/`설정 안 됨` 상태만 표시).
  - 키 오류(400/403)·쿼터 초과(403 quotaExceeded/dailyLimitExceeded)·요청 과다(429)는 종류별 안내 토스트를 띄우고 기존 InnerTube 검색으로 안전하게 폴백합니다.
  - 키가 비어 있으면 기존 검색 결과에 차단 기억 필터만 적용합니다.
- **임베드 차단 기억 + 자동 스킵**: 임베드 오류(**101/150/153**)가 난 영상 ID와 채널을 기기에 기억해
  - 다음 검색부터 실패한 영상 ID는 숨기고, 같은 채널에서 2회 이상 반복 실패한 채널은 제외, 1회 실패 채널은 맨 뒤로 후순위 배치합니다.
  - 재생 중 막힌 영상은 이전처럼 검은 `유튜브 웹 재생` 화면으로 자동 전환하지 않고, **현재 검색 결과의 다음 임베드 허용 후보로 자동 전환**합니다 (`임베드 차단 영상이라 다음 반주로 자동 전환했습니다` 토스트).
  - 자동 스킵은 사용자가 고른 곡당 **최대 5회**까지만 시도해 무한 루프를 막고, 후보가 없거나 한도에 도달하면 안내 오버레이를 보여 줍니다.
  - `설정 · 마이크`의 **`차단 목록 초기화`**로 기억된 차단 영상·채널을 지울 수 있습니다.
  - 수동 **`유튜브 웹 재생`** 버튼(플레이어 상단·오류 오버레이)과 **`브라우저`**·**`YouTube 앱`** 빠른 열기, 웹 재생에서 **`반주 플레이어로 전환`** 복귀는 그대로 유지합니다.
- **버전**: `versionName = "1.0.6"`, `versionCode = 7` (`업데이트 확인 (v1.0.6)`). 이전 버전과 같은 릴리스 서명 키로 서명되어 덮어쓰기 설치됩니다.

## v1.0.5 변경 사항
- **재생 방식 선택 · 외부 열기 (`공식 YouTube 앱` / `기본 브라우저`)**: Google이 앱 안 WebView에서의 YouTube 로그인을 차단(`"로그인할 수 없음 — 브라우저 또는 앱이 안전하지 않을 수 있습니다"`)하는 문제를 우회하지 않고, 대신 곡을 **공식 YouTube 앱** 또는 **기본 브라우저**로 열 수 있는 정식 재생 방식을 추가했습니다.
  - 사이드바의 기존 `YouTube 로그인` 버튼을 **`재생 방식 · 외부 열기`** 버튼으로 바꾸어, `앱 내 플레이어` · `공식 YouTube 앱` · `기본 브라우저` 중 **기본 재생 방식**을 고를 수 있습니다(Google WebView 로그인 제한 안내 포함). 선택한 방식은 `SharedPreferences`(`playback_mode`)에 저장되며, 저장값이 없으면 기존처럼 `앱 내 플레이어`로 동작합니다.
  - `설정 · 마이크` 다이얼로그에도 같은 **기본 재생 방식** 선택을 추가했습니다.
  - 플레이어 상단에 **`YouTube 앱`** · **`브라우저`** 빠른 열기 버튼을 추가해, `앱 내 플레이어` 모드에서도 지금 재생 중인 곡을 한 번에 밖에서 열 수 있습니다.
  - **`공식 YouTube 앱`** 모드: `https://www.youtube.com/watch?v=<videoId>`를 공식 YouTube 패키지(`com.google.android.youtube`)로 명시적 `ACTION_VIEW` 실행. 설치되어 있지 않으면 `공식 YouTube 앱이 설치되어 있지 않아 기본 브라우저로 엽니다` 안내 후 기본 브라우저로 대체합니다.
  - **`기본 브라우저`** 모드: `ACTION_VIEW` + `CATEGORY_BROWSABLE`로 열고, 공식 YouTube 앱이 가로채지 않도록 기본 브라우저 앱을 찾아 패키지를 지정합니다(못 찾으면 표준 `ACTION_VIEW`).
  - 외부 모드에서 고른 곡은 **`최근 부른 곡`**·`이전곡` 기록과 현재 곡 표시에 그대로 남고, `재생`/`처음부터` 버튼은 같은 곡을 다시 외부에서 엽니다.
  - 앱 안 WebView 로그인 세션을 외부로 옮기지 않으며, 광고 차단·YouTube 정책 우회 기능은 포함하지 않습니다. 로그인 상태는 공식 YouTube 앱·브라우저 자체 계정으로 유지됩니다.
- **버전**: `versionName = "1.0.5"`, `versionCode = 6` (`업데이트 확인 (v1.0.5)`). 이전 버전과 같은 릴리스 서명 키로 서명되어 덮어쓰기 설치됩니다.

## v1.0.4 변경 사항
- **YouTube 로그인 화면·터치 키보드 입력 수정**: 로그인 중에는 왼쪽 사이드바·오른쪽 검색/예약 패널·하단 재생/마이크 도크·예약 바를 자동으로 숨겨 플레이어 WebView를 화면 가득 키웁니다. 터치 키보드가 올라와도 Google 로그인 페이지가 잘리거나 사라지지 않고 스크롤·입력됩니다. 로그인 상태 배지와 상단 `반주 플레이어로 전환` 버튼은 항상 보이며, 누르면 이전 화면 배치(사이드바 접힘·화면 크게 보기·전체화면)를 그대로 복원합니다.
- **WebView 터치 포커스·키보드 입력**: `webPlayer`에 `focusable` / `focusableInTouchMode`를 설정하고 터치 시 `requestFocus()`로 포커스를 받도록 했습니다. `YouTube 로그인`을 열 때도 `requestFocus(View.FOCUS_DOWN)`로 포커스를 WebView로 옮깁니다.
- **버전**: `versionName = "1.0.4"`, `versionCode = 5` (`업데이트 확인 (v1.0.4)`). 이전 버전과 같은 릴리스 서명 키로 서명되어 덮어쓰기 설치됩니다.

## v1.0.3 변경 사항
- **YouTube 로그인 (본인 Google 계정 · YouTube Premium 공식 혜택)**: 왼쪽 사이드바 하단 `업데이트 확인` 위에 **`YouTube 로그인`** 버튼(`btnYouTubeLogin`)을 추가했습니다. 누르면 같은 플레이어 `webPlayer` WebView를 일반 모바일 Chrome UA의 웹 모드로 전환해 Google 공식 로그인 화면(`https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com`)을 엽니다. 로그인 완료 후에는 상단 **`반주 플레이어로 전환`** 버튼으로 노래방 화면으로 돌아오면 됩니다.
- **로그인 쿠키 영구 저장**: `CookieManager`에서 `setAcceptCookie(true)` · `setAcceptThirdPartyCookies(webPlayer, true)`를 설정하고, `onPause()` · `onStop()` · `onPageFinished()`에서 `CookieManager.flush()`로 쿠키를 디스크에 기록해 앱을 껐다 켜도 YouTube 로그인이 유지됩니다. 로그인 쿠키가 확인되면 버튼이 `YouTube 로그인됨 · 재로그인`으로 바뀝니다.
- **Google 인증 호스트 허용**: `accounts.google.com`, `myaccount.google.com`, `m.youtube.com`, `accounts.youtube.com`, `google.co.kr` 등 로그인 흐름에 필요한 Google 공식 도메인을 `WebPlayback.isWebPlaybackHost`에 추가했습니다.
- **광고 차단·유료(프리미엄) 기능 우회·주행 제한 우회 코드 없음**: YouTube 공식 로그인 페이지를 그대로 여는 것만 하며, 로그인 상태에서 YouTube가 제공하는 공식 혜택(Premium 광고 없는 시청 등)을 그대로 사용합니다.
- 이전 버전(v1.0.0~v1.0.2)과 같은 릴리스 서명 키로 서명되어 덮어쓰기 설치됩니다.

## v1.0.2 변경 사항
- **임베드 재생 제한(오류 101/150) 시 YouTube 모바일 웹 재생으로 자동 전환**: TJ·금영 공식 채널처럼 임베드가 막힌 영상은 오류로 멈추지 않고, 같은 플레이어 WebView에서 일반 YouTube 모바일 웹 페이지(`https://m.youtube.com/watch?v=<videoId>`)를 즉시 불러와 재생합니다. 플레이어 상단 배지에 `● 유튜브 웹 재생`으로 현재 모드를 표시하고, 상단 `반주 플레이어로 전환` 버튼으로 `player.html` 임베드 플레이어에 다시 시도할 수 있습니다.
- 웹 재생 중에도 `처음부터`(0초 재시작) · `이전곡` · `다음 곡/예약곡`(새 곡은 먼저 임베드로 시도 → 막히면 다시 웹으로 자동 전환) · 진행 바/재생 속도/반주 음량 · 자동 다음 곡이 동작합니다.
- 웹 재생 모드에서는 `m.youtube.com` · `youtube.com` · `googlevideo.com` 등 정상 재생에 필요한 이동만 앱 안에서 허용하고 `intent://` · `vnd.youtube://` 같은 외부 앱 실행 인텐트는 막습니다. 광고 차단·유료 기능 우회·주행 제한 우회 코드는 없습니다.
- **TJ/금영 구분 없는 `통합` 검색 기본 모드**: 기본 선택 칩이 `통합`으로 바뀌어 `"<검색어> 노래방"`(이미 `노래방`·`MR`·`TJ`·`금영`·`반주`·`karaoke` 등이 있으면 검색어 그대로) 하나로 TJ·금영·개인 MR·가사 영상이 한 번에 섞여 나옵니다. 기존 `TJ 노래방` · `금영` · `MR` · `팝송` 칩은 원할 때 눌러 좁혀 볼 수 있습니다.
- 이전 버전(v1.0.0~v1.0.1)과 같은 릴리스 서명 키로 서명되어 덮어쓰기 설치됩니다.

## v1.0.1 변경 사항
- **YouTube 오류 코드 153(Video player configuration error) 수정**: `player.html`을 `file://` 대신 `loadDataWithBaseURL("https://com.pickle.karaoke", …)`로 로드해 WebView가 임베드 요청에 `HTTP Referer`를 보내도록 했습니다.
- `player.html`에 `<meta name="referrer" content="strict-origin-when-cross-origin">`와 `playerVars`의 `origin` · `widget_referrer`(`https://com.pickle.karaoke`)를 추가했습니다.

## 기능

### 왼쪽 사이드바 (펼침 216dp / 접힘 64dp, 접기·펼치기 상태 저장)
- 브랜드: `피클 노래방` / `1920x1080 · YouTube`
- 메뉴: `노래방 화면` · `유튜브 검색` · `예약 목록 (N)` · `즐겨찾기 (N)` · `최근 부른 곡`
- 시스템: `설정 · 마이크` 다이얼로그(YouTube Data API v3 키 저장·삭제·`보기/숨기기`·`폰으로 키 보내기` / 임베드 차단 목록 초기화 / 기본 재생 방식) · `BT 마이크 연결됨/미연결` 상태 알약 · **`재생 방식 · 외부 열기` 버튼**(현재 기본 재생 모드 표시, `앱 내 플레이어` / `공식 YouTube 앱` / `기본 브라우저` 선택) · **`업데이트 확인 (v1.0.8)` 단일 알약**(사이드바 하단) · `전체화면 모드`

### 중앙 YouTube 노래방 플레이어
- `WebView` + YouTube IFrame Player API(`assets/player.html`)로 검색 결과 곡 재생, 진행 바(드래그 탐색), 남은 시간 표시 (`loadDataWithBaseURL("https://com.pickle.karaoke", …)` + `strict-origin-when-cross-origin` referrer + `origin`으로 오류 153 방지)
- 상단 **`YouTube 앱`** · **`브라우저`** · **`유튜브 웹 재생`** 빠른 열기 버튼으로 지금 재생 중인 곡을 언제든 앱 밖/모바일 웹에서 열기
- Row 1: `처음부터` · `이전곡` · `일시정지/재생` · `다음곡 (우선예약)` · `즐겨찾기` · `다음곡 자동재생` 토글
- Row 2(마이크 바): `마이크 켜짐/꺼짐` · `마이크 볼륨`(0~100%) · `에코 강도`(0~100%) · `마이크 테스트`
- Row 3: `재생 속도`(0.8x~1.2x) · `반주 음량`(0~100%) · `하울링 주의 안내`
- 하단 `바로 다음 예약곡` 바 + `예약곡 먼저 재생` 버튼
- 영상이 끝나면 예약 목록 1번 곡을 자동으로 이어 재생하고 `최근 부른 곡`에 저장
- 임베드 재생이 막힌 영상(YouTube 오류 101/150/153)은 **차단 기억에 기록하고 현재 검색 결과의 다음 임베드 허용 후보로 자동 스킵**(최대 5회)합니다. 후보가 없으면 `유튜브 웹 재생`·`YouTube에서 열기` 안내 오버레이를 보여 주고, `유튜브 웹 재생`을 직접 누르면 같은 플레이어 영역에서 `https://m.youtube.com/watch?v=<videoId>`로 열립니다.
- 그 밖의 오류(100, 기타)는 안내 오버레이 + `YouTube에서 열기` / `다음 예약곡 재생` 제공

### 실시간 블루투스 마이크 + 에코 DSP (`MicEchoEngine.kt` · `EchoProcessor.kt`)
- 스피커가 없는 블루투스 마이크 → 태블릿 스피커 출력
- `AudioRecord`(VOICE_COMMUNICATION) + `AudioManager` Bluetooth SCO(`startBluetoothSco` / Android 12+ `setCommunicationDevice`) + `AudioTrack`(가능하면 `PERFORMANCE_MODE_LOW_LATENCY`)
- 순수 Kotlin 순환 버퍼 에코 DSP: `gain`(제곱 커브 0..0.9) + `echoWet`(0..0.85) + `feedback`(wet×0.70, 상한 0.65), 딜레이 200ms, 출력·버퍼 모두 `clip(-1..1)`로 폭주 방지
- `RECORD_AUDIO`, `BLUETOOTH_CONNECT`(API 31+) 런타임 권한 미허용 시 크래시 없이 안내 후 요청

**솔직한 한계**: 일반 Bluetooth SCO 마이크는 약 **0.1~0.3초 지연**이 있고 일부 기기에서는 음질이 낮아질 수 있습니다. 스피커와 마이크가 가까우면 **하울링**이 생길 수 있으니 마이크 볼륨·에코 강도를 낮추세요.

### 오른쪽 패널: 유튜브 노래방 검색 + 예약 목록
- 검색어 입력 + `반주 자동 필터` 토글 + 칩(**`통합`**(기본) · `TJ 노래방` · `금영` · `MR` · `팝송`)
- `통합` 모드: 브랜드 접미사 없이 `"<검색어> 노래방"`(이미 노래방 신호가 있으면 검색어 그대로)으로 TJ·금영·MR·가사 영상을 한 번에 검색
- `반주 자동 필터` 켜짐: 노래방/반주 화이트리스트 신호가 있는 영상만 유지하고 비반주 영상(가사/Lyrics·커버·라이브·직캠·쇼츠·플레이리스트 등)을 제외한 뒤, TJ·금영 브랜드/번호 태그 → 반주기·MR·karaoke·instrumental → 기타 노래방 신호 순으로 안정 정렬합니다. 엄격 필터 결과가 0곡이면 기존 느슨한 필터로 폴백합니다.
- API 키를 `설정 · 마이크`에 저장하면 YouTube Data API v3 `search.list`(`videoEmbeddable=true`, `regionCode=KR`, `relevanceLanguage=ko`)로 임베드 허용 영상만 검색하고, 키가 없거나 API 오류(400/403/429)면 InnerTube `POST /youtubei/v1/search` → 필터 없이 → `youtube.com/results` HTML의 `ytInitialData` 순으로 폴백
- 검색 결과에는 임베드 차단 기억(실패 영상 ID 제외 · 반복 실패 채널 제외 · 1회 실패 채널 후순위)이 함께 적용됩니다
- 실패 시 안내 + `YouTube에서 열기 ›`(인앱 WebView `m.youtube.com` 검색 폴백 — 영상을 누르면 앱에서 재생)
- 검색 결과 카드: `바로 재생` / `+ 예약`
- 예약 목록: 순서 올리기(`위`) · 삭제(`X`) · `전체 비우기`
- `즐겨찾기` · `최근 부른 곡` 페이지도 SharedPreferences JSON으로 영구 저장

### 앱 내 업데이트
- 공개 저장소 `Jonghoon88/Pickle-karaoke`의 `releases/latest` 조회 → 버전 비교 → APK 스트리밍 다운로드 → 릴리스 본문 `SHA-256: <64 hex>`와 대조 → `FileProvider` + `REQUEST_INSTALL_PACKAGES`로 시스템 설치 화면 열기
- 같은 서명 키로 서명되어 기존 데이터(예약·즐겨찾기·설정)를 유지한 채 덮어쓰기 설치

## 빌드

로컬(Gradle 8.7 + JDK 17 + Android SDK 34):

```
JAVA_HOME=/workspace/.tool/jdk gradle :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --no-daemon
```

릴리스 서명은 저장소에 커밋하지 않는 `keystore.properties`(루트, `.gitignore` 처리)가 있을 때 적용됩니다.
`keystore.properties` 항목: `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.

## 설치

1. GitHub Releases `v1.0.8`에서 `PickleKaraoke-v1.0.8-dark.apk` 다운로드 → 태블릿에 설치(출처를 알 수 없는 앱 설치 허용)
2. 앱 실행 → 마이크를 쓰려면 `마이크` · `주변 기기(블루투스)` 권한 허용, 블루투스 마이크는 시스템 블루투스 설정에서 페어링
3. 로그인 상태로 광고 없이 보고 싶거나 앱 안에서 로그인이 막히면 사이드바 `재생 방식 · 외부 열기` → **`공식 YouTube 앱`** 또는 **`기본 브라우저`** 선택 (로그인은 그 앱/브라우저의 YouTube 계정으로 유지)
4. 원하면 사이드바 `설정 · 마이크` → **`YouTube Data API v3 키`**에 발급받은 키를 붙여 넣고 **`키 저장`**, 또는 **`폰으로 키 보내기`** → 휴대폰으로 QR을 찍어 키를 붙여넣고 **`전송`** (임베드 허용 영상만 검색)
5. 이후 업데이트는 사이드바 하단 `업데이트 확인 (v1.0.8)` → `다운로드 및 설치`

## 단위 테스트

`:app:testDebugUnitTest` — 예약 큐, 즐겨찾기/최근 곡, 검색어·자동 필터·`통합` 검색, YouTube 응답 파싱, YouTube Data API v3 클라이언트(URL·응답 파싱·키/쿼터/429 오류 분류·키 비노출), 임베드 차단 기억·자동 스킵 정책(`EmbedBlocklist`·`EmbedSkipPolicy`), 폰으로 키 보내기 서버·토큰·폼 HTML·IP 후보 선별(`KeyTransferServer`·`KeyTransferProtocol`·`KeyTransferNetwork`), QR 코드 생성·디코드 왕복(`QrCodeBitmap`), 마이크 제곱 볼륨 커브·에코 200ms/feedback 0.65 튜닝, 에코 DSP, `AppUpdater` 버전 비교·SHA-256·에셋 선택, 임베드 제한 시 웹 재생 수동 전환 정책(`WebPlayback`), YouTube 로그인·쿠키 유지 정책, 공식 YouTube 앱·기본 브라우저 외부 열기 정책(`ExternalPlayback`: 모드 저장·기본값·watchUrl·영상 ID 검증·매니페스트/레이아웃 계약), 레이아웃/매니페스트/에셋 계약을 JUnit으로 검증합니다.
