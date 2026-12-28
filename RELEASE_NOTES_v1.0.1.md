# 피클 노래방 (Pickle Karaoke) v1.0.1

## YouTube 오류 코드 153 수정

YouTube IFrame Player API가 임베드 페이지의 HTTP Referer / origin을 검사하면서, v1.0.0에서 노래 재생 시 `오류 코드 153 (Video player configuration error)`이 발생하던 문제를 수정했습니다.

## 설치 파일
- `PickleKaraoke-v1.0.1-dark.apk` (4,705,788 bytes)

SHA-256: f9451fefaed0dcfe33f3ec0b2e44f55bfe756820d7f71c5c88021d5b43c49c0a

## 변경 사항
- **플레이어 로드 방식 수정** (`MainActivity.kt`): `player.html`을 `file:///android_asset/player.html`이 아니라 앱 assets에서 UTF-8로 읽어 `loadDataWithBaseURL("https://com.pickle.karaoke", …)`로 로드합니다. 이제 WebView가 YouTube 임베드 요청에 `HTTP Referer: https://com.pickle.karaoke/`를 보냅니다.
- **YouTube IFrame 설정 보강** (`assets/player.html`): `<meta name="referrer" content="strict-origin-when-cross-origin">` 추가, `YT.Player` `playerVars`에 `'origin': 'https://com.pickle.karaoke'`, `'widget_referrer': 'https://com.pickle.karaoke'` 추가.
- **WebView 내비게이션 보호** (`shouldOverrideUrlLoading`): `https://com.pickle.karaoke` 기준 주소와 YouTube iframe(서브프레임)은 WebView가 그대로 로드하도록 허용하고, 플레이어 밖으로의 이동은 계속 차단합니다.
- **버전 업**: `versionName = "1.0.1"`, `versionCode = 2`. UI의 `업데이트 확인 (v1.0.1)` 표기를 갱신했습니다.
- **회귀 방지 단위 테스트 추가** (`EmbedReferrerContractTest`): referrer 메타 태그 · `origin`/`widget_referrer` · `loadDataWithBaseURL("https://com.pickle.karaoke"` · `file://` 로드 제거를 검증합니다.

## 서명
- v1.0.0과 **동일한 릴리스 서명 키**로 서명되어, 기존 곡 목록·설정을 유지한 채 덮어쓰기 설치됩니다.
- 서명 인증서 SHA-256: `695e3c3e48e25b3f3e1142d654cc19f008083f154acbcc2294a7939fea5fbfe7`

## 업데이트 방법
- 앱 사이드바 하단 `업데이트 확인 (v1.0.1)` → `다운로드 및 설치`
- 또는 GitHub Releases `v1.0.1`에서 `PickleKaraoke-v1.0.1-dark.apk`를 내려받아 설치

이 앱은 일반 안드로이드 태블릿용이며 차량 주행 제한 우회·차량 연동 기능을 포함하지 않습니다.
