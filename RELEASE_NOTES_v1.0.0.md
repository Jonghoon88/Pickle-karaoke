# 피클 노래방 (Pickle Karaoke) v1.0.0

안드로이드 태블릿 가로 모드(1920×1080 기준, 반응형)용 **YouTube 노래방 앱** 첫 릴리스입니다.

## 설치 파일
- `PickleKaraoke-v1.0.0-dark.apk` (4,705,460 bytes)

SHA-256: 8aab428f687a64e9946d4e18e35862531316db8670e11438c827f16bcb4c4d34

## 이 릴리스에 포함된 것
- **피클 노래방 v1.0.0** (`com.pickle.karaoke`, versionCode 1, minSdk 26 / targetSdk 34, 가로 모드, 피클 매트 다크 팔레트)
- **왼쪽 사이드바** (펼침 216dp / 접힘 64dp): `노래방 화면` · `유튜브 검색` · `예약 목록 (N)` · `즐겨찾기 (N)` · `최근 부른 곡` / 시스템: `설정 · 마이크` · `BT 마이크 연결됨/미연결` · **`업데이트 확인 (v1.0.0)`(하단에 하나만)** · `전체화면 모드`
- **중앙 YouTube 플레이어**: WebView + YouTube IFrame Player API, 진행 바 탐색, Row 1 재생 컨트롤(`처음부터` · `이전곡` · `일시정지/재생` · `다음곡 (우선예약)` · `즐겨찾기` · `다음곡 자동재생`), Row 2 마이크 바(`마이크 켜짐/꺼짐` · `마이크 볼륨` · `에코 강도` · `마이크 테스트`), Row 3(`재생 속도 0.8x~1.2x` · `반주 음량` · `하울링 주의 안내`), 하단 `바로 다음 예약곡` 바 + `예약곡 먼저 재생`
- **영상 종료 시 예약 목록 1번 곡 자동 이어 재생** + `최근 부른 곡` 저장
- **실시간 블루투스 마이크 + 에코 DSP**: `AudioRecord`(VOICE_COMMUNICATION) + Bluetooth SCO(`startBluetoothSco` / Android 12+ `setCommunicationDevice`) + `AudioTrack`(저지연 모드 선호) · 순수 Kotlin 순환 버퍼 에코/딜레이 DSP(`gain` + `echoWet` + `feedback`, 클리핑 방지)
- **유튜브 노래방 검색(API 키 불필요)**: InnerTube 검색 → HTML `ytInitialData` 폴백, `반주 자동 필터` 토글 + `TJ 노래방` · `금영` · `MR` · `팝송` 칩, 실패 시 인앱 WebView YouTube 검색 폴백
- **예약 목록 · 즐겨찾기 · 최근 부른 곡** SharedPreferences JSON 영구 저장
- **앱 내 업데이트**: 공개 저장소 `Jonghoon88/Pickle-karaoke` 최신 릴리스 → APK 다운로드 → SHA-256 검증 → `FileProvider` + `REQUEST_INSTALL_PACKAGES` 덮어쓰기 설치

## 서명
- 같은 릴리스 서명 키로 서명된 새 버전은 기존 곡 목록·설정을 유지한 채 덮어쓰기 설치됩니다.
- 서명 인증서 SHA-256: `695e3c3e48e25b3f3e1142d654cc19f008083f154acbcc2294a7939fea5fbfe7`

## 실기(안드로이드 태블릿)에서 확인할 것
- YouTube 임베드 재생이 막힌 영상은 안내 오버레이(`YouTube에서 열기` / `다음 예약곡 재생`)가 뜨는지
- 블루투스 마이크 SCO 연결 · 약 0.1~0.3초 지연 · 하울링 여부
- `업데이트 확인 (v1.0.0)` 버튼의 덮어쓰기 설치 흐름

이 앱은 일반 안드로이드 태블릿용이며 차량 주행 제한 우회·차량 연동 기능을 포함하지 않습니다.
