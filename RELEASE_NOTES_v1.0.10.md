# 피클 노래방 (Pickle Karaoke) v1.0.10

SHA-256: 9458817608ee6396c2d42accc4d8ae9843969cdeaeabad065a44eb24bea6f76e

## 설치 파일
- `PickleKaraoke-v1.0.10-dark.apk` (4,999,332 bytes)
- 버전: `versionName = "1.0.10"`, `versionCode = 11`

## 실차 피드백 반영 (v1.0.9 → v1.0.10)

### 1) 마이크 켜짐 상태 양방향 동기화 — 단일 진실 소스(single source of truth)
- **원인**: 마이크 UI 갱신이 메인 버튼(`toggleMic`)·테스트 버튼(`toggleMicTest`)·권한 콜백·엔진 이벤트 콜백(`handleMicEvent`)·설정 다이얼로그(`refreshSettingsDialog`)에 흩어져 각자 다른 시점에 다른 위젯만 갱신했습니다. 게다가 `MicEchoEngine.captureLoop()`이 읽기 오류·예외로 스스로 끝나면 `isRunning`이 `true`로 남아 화면이 실제 엔진 상태와 어긋날 수 있었습니다.
- **수정**:
  - `MicUiState`(순수 Kotlin)가 `MicEchoEngine.isRunning`·`KaraokeStore.micVolume`·`KaraokeStore.echoStrength`로부터 스냅샷(버튼 문구·초록 활성 불·테스트 버튼 문구·다이얼로그 상태 문구·슬라이더 수치)을 만듭니다.
  - `syncMicUi()` 하나가 메인 하단 바(`마이크 켜짐/꺼짐` 버튼의 초록 활성 배경·글자색·문구, `마이크 테스트`/`테스트 중지`)와 `설정 · 마이크` 다이얼로그(상태 문구, `마이크 테스트 시작/중지`, 볼륨·에코 슬라이더와 수치)를 **함께** 다시 그립니다.
  - 메인 버튼·`마이크 테스트`·다이얼로그 테스트 버튼이 모두 `setMicEnabled(on, viaTest)` 한 경로를 쓰고, 엔진 이벤트(`started`/`stopped`/`error:`)·권한 결과·`onResume`·`updateAllUi` 어디서 상태가 바뀌든 `syncMicUi()`를 부릅니다.
  - 500ms 안전망 폴링(`micStatePoll` → `reconcileMicUi()`)이 마지막으로 그린 값과 엔진·저장값이 달라지면 자동으로 다시 맞춥니다(화면이 꺼져 갈 때 `onPause`에서 중지).
  - `MicEchoEngine.captureLoop()`의 `finally`에서 비정상 종료 시 `isRunning=false`로 내리고 `error:`/`stopped`를 알립니다.
- 결과: `설정 · 마이크`에서 마이크를 켜면 메인 바 `마이크 켜짐` 버튼 불이 즉시 초록으로 들어오고, 반대로 메인 바에서 켜고 꺼도 설정 화면 상태가 즉시 같이 바뀝니다.

### 2) 메인 바 `마이크 볼륨` · `에코 강도` 실시간 엔진 연동 + 설정 화면 양방향 동기화
- **원인**: 메인 바 슬라이더는 `KaraokeStore`·`MicEchoEngine` 손잡이 값을 바꿨지만 화면마다 갱신 경로가 따로였고, `설정 · 마이크`에는 볼륨/에코를 조절할 슬라이더 자체가 없었습니다.
- **수정**:
  - `설정 · 마이크`에 `마이크 볼륨`·`에코 강도` 슬라이더(`seekDlgMicVol`/`seekDlgEcho`, 0~100, 수치 표시)를 추가했습니다.
  - 메인 바와 설정 화면의 슬라이더 모두 공용 변경 경로 `onMicVolumeChanged`/`onEchoStrengthChanged`를 씁니다: 즉시 `KaraokeStore`에 저장 → `applyMicParams()`로 실행 중인 `MicEchoEngine`(`micGain`·`echoWet`, 캡처 루프가 매 버퍼마다 읽음)에 반영 → `syncMicUi()`로 양쪽 슬라이더·수치를 한 번에 맞춥니다(한쪽을 움직이면 반대쪽도 즉시 따라움직임, 무한 콜백 없음).
  - 앱 시작(`loadStoredState`)·엔진 재시작(`startMicEngine`) 때 저장값이 엔진 초기값으로 들어갑니다. v1.0.7 제곱 커브(`0..0.9`, 0% = 무음)·`200ms` 에코 딜레이·`wet 0..0.85`·`feedback = wet×0.70(상한 0.65)` 튜닝은 그대로 유지했습니다.

### 3) 영상 화면 한 번 탭 → 일시정지 / 다시 탭 → 재생
- `player.html`에 YouTube iframe 위를 덮는 투명 탭 레이어(`#tap-layer`, `z-index: 20`)를 추가하고, 단일 탭(`click`)을 `AndroidBridge.onPlayerTap()`으로 전달합니다.
- `MainActivity.onVideoTapped()`가 `VideoTap.shouldToggle(...)`로 곡·플레이어 준비·모드(임베드/오류 아님/외부 재생 아님)를 확인한 뒤 `togglePlayPause()`로 일시정지↔재생을 토글하고, 영상 중앙에 반투명 `▶ 재생`/`⏸ 일시정지` 피드백(`tvTapFeedback`, `bg_tap_feedback`)을 0.6초 보여 줍니다.
- 일반 화면과 `화면 크게 보기`(전체화면) 모두 같은 WebView·같은 브리지를 쓰므로 동일하게 동작합니다. `화면 복원` 플로팅 버튼·진행 바 SeekBar·하단 도크는 WebView 위의 Android 뷰라 탭 레이어와 겹치지 않습니다.

### 4) 플레이어 상단 불필요 버튼 3개 제거
- 플레이어 상단 헤더에서 `YouTube 앱`(`btnQuickYouTubeApp`)·`브라우저`(`btnQuickBrowser`)·`유튜브 웹 재생`(`btnQuickWeb`) 버튼을 레이아웃·바인딩·리스너까지 완전히 삭제하고 **`화면 크게 보기` (`화면 복원`) 버튼만** 남겼습니다.
- `설정 · 마이크`의 `YouTube Data API v3 키`·`폰으로 키 보내기`·임베드 필터, 오류 오버레이의 `유튜브 웹 재생`/`YouTube에서 열기`, 사이드바 `재생 방식 · 외부 열기`는 그대로 유지했습니다.

## 버전 · 테스트
- `versionName = "1.0.10"`, `versionCode = 11`, UI 표기 `업데이트 확인 (v1.0.10)`.
- 단위 테스트 **288개 전부 통과**(기존 271개 + 신규 17개, `MicSyncContractTest` 10개 · `TapToggleContractTest` 7개).
  - 마이크 스냅샷 문구·수치·클램프, `syncMicUi`/`reconcileMicUi`/`micStatePoll` 계약, 모든 이벤트 경로의 동기화 호출, `setMicEnabled` 단일 경로, 캡처 루프 `finally` 상태 정리
  - 설정 다이얼로그 슬라이더 존재·공용 핸들러 연결·양방향 동기화, 메인/설정 슬라이더의 실시간 저장·엔진 반영 경로
  - `VideoTap` 정책, `player.html` 탭 레이어·브리지, `onPlayerTap`/`onVideoTapped`/피드백, `tvTapFeedback` 레이아웃(터치 비가로챔), `화면 복원` 버튼 우선순위
  - 상단 3버튼 제거 계약(레이아웃·MainActivity에 `btnQuick*` 부재, `btnExpandPlayer`만 유지)

## 서명
- v1.0.0~v1.0.9와 **동일한 릴리스 서명 키**로 서명되어, 기존 곡 목록·설정·API 키를 유지한 채 덮어쓰기 설치됩니다.
- 서명 인증서 지문: `695e3c3e48e25b3f3e1142d654cc19f008083f154acbcc2294a7939fea5fbfe7`

## 업데이트 방법
- 앱 사이드바 하단 `업데이트 확인 (v1.0.10)` → `다운로드 및 설치` (SHA-256 검증 후 덮어쓰기 설치)
- 또는 GitHub Releases `v1.0.10`에서 `PickleKaraoke-v1.0.10-dark.apk`를 내려받아 설치

이 앱은 일반 안드로이드 태블릿용이며 차량 주행 제한 우회·차량 연동 기능을 포함하지 않습니다.
