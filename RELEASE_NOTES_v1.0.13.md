# 피클 노래방 (Pickle Karaoke) v1.0.13

SHA-256: 05bebd2c53d01429b1216fcd7a6ba484115423b8c263b05e6e293ab6073bc131

## 설치 파일
- `PickleKaraoke-v1.0.13-dark.apk` (5,004,188 bytes)
- 버전: `versionName = "1.0.13"`, `versionCode = 14`

## 실차 버그 수정 (v1.0.12 → v1.0.13)

### 영상 하단 진행 바가 가사를 가리던 문제 — 진행 바를 영상 밖으로 분리
- **증상**: 차량에서 `감기 - 이기찬 (KY.9145) / KY Karaoke` 재생 중 `00:34 — 흰색 시크바 — 03:23` 진행 바 오버레이가 YouTube iframe 위에 겹쳐 그려져 아래쪽 가사(`웃으면서`)를 가렸습니다.
- **원인**: `activity_main.xml`에서 `playerProgress`가 `playerCard` FrameLayout 안의 `layout_gravity="bottom"` 오버레이로 배치되어 영상(WebView) 위를 덮고 있었습니다.
- **수정 (`activity_main.xml`, `bg_progress_row.xml`)**:
  - `playerProgress`를 `playerCard` 안에서 제거하고 `centerColumn`의 `playerCard` 바로 아래·`dock` 바로 위에 **높이 28dp 슬림 줄**(`layout_marginTop 4dp`, 전용 배경 `bg_progress_row`)로 배치했습니다.
  - `tvPos`·`seekProgress`(높이 `match_parent`)·`tvDur` 구성은 유지하고 영상 위에는 어떤 오버레이도 남기지 않았습니다.
  - `화면 크게 보기`(전체화면)·YouTube 로그인 모드에서는 `TheaterLayout.progressVisible(login, expanded)` 계약 그대로 진행 바 줄이 `GONE`이 되어 영상 카드가 화면 전체를 채웁니다.
  - 영상 상단/모서리의 `▶ YouTube` 배지·곡 태그(`금영 9145`) 배지는 종전 위치 그대로이며 가사와 겹치지 않습니다.

### 하단 컨트롤 도크 · `바로 다음 예약곡` 바 세로 간격 컴팩트화
BYD 15.6" 가로 화면에서 `0.8x / 0.9x / 1.0x / 1.1x / 1.2x`·`반주 음량` 줄과 `바로 다음 예약곡` 바가 잘리지 않고 한눈에 들어오도록 축소했습니다.

| 항목 | v1.0.12 | v1.0.13 |
| --- | --- | --- |
| `playerProgress` | 카드 안 오버레이 | 카드 아래 독립 줄 28dp (+ marginTop 4dp) |
| `dock` marginTop / 상하 패딩 | 8dp / 8dp | 6dp / 5dp (좌우 8dp 유지) |
| Row 1 재생 버튼 높이 | 40dp | 36dp |
| Row 2 marginTop / 버튼 높이 / 슬라이더 | 6dp / 38dp / 28dp | 4dp / 34dp / 24dp |
| Row 3 marginTop / 칩·하울링 높이 / 슬라이더 | 6dp / 30·32dp / 28dp | 4dp / 26dp / 24dp |
| `nextBar` marginTop / 상하 패딩 / 버튼 | 8dp / 8dp / 40dp | 6dp / 5dp / 36dp |
| 제목·부제 marginTop | 1dp | 0dp |

- 진행 바 줄(4+28dp)이 새로 들어가도 고정 크롬 세로 예산은 약 212dp → 약 208dp로 오히려 줄어 영상 카드가 줄지 않습니다.

### 임베드 제한 곡 검색 단계 완전 필터링 (`YouTubeDataApi.kt`)
- **증상**: `search.list`에 `videoEmbeddable=true`를 넣어도 실제 재생 시 `101/150`(임베드 제한)으로 막히는 영상이 검색 결과에 섞여 나왔습니다.
- **수정**:
  - 검색 결과 최대 50개 ID를 `videos.list?part=contentDetails,status&id=<콤마 연결 ID>&key=...` **배치 1회 호출(쿼터 1유닛 추가)**로 확인합니다.
  - 다음 영상은 검색 결과에서 **제외**합니다.
    - `status.embeddable == false`
    - `status.privacyStatus != "public"` (unlisted / private 등)
    - `contentDetails.regionRestriction.blocked`에 `KR` 포함
    - `contentDetails.regionRestriction.allowed`가 존재하는데 `KR` 미포함
    - `videos.list` 응답에서 아예 빠진 ID
  - `videos.list` 호출 자체가 네트워크·일시 오류(비정상 HTTP 포함)로 실패하면 기존 `search.list` 결과를 그대로 사용합니다.
  - 이미 기기에 저장된 개별 실패 `videoId` 차단 기억(`EmbedBlocklist`)과 v1.0.12의 공식 반주 채널 통차단 해제 정책은 그대로 유지됩니다.
- **한계**: `embeddable=true`·`KR` 허용인데도 저작권(150) 사유로 특정 외부 플레이어에서만 막히는 곡은 YouTube 정책상 드물게 남을 수 있으며, 이 경우 기존처럼 재생 중 오류 감지 → 차단 기억 → 자동 스킵(최대 5회)으로 처리됩니다.

## 버전 · 테스트
- `versionName = "1.0.13"`, `versionCode = 14`, UI 표기 `업데이트 확인 (v1.0.13)`.
- 단위 테스트 **309개 전부 통과**(기존 301개 + 신규 8개, 실패 0 · 오류 0 · 건너뜀 0).
  - 진행 바 분리·슬림 높이(28~34dp)·플레이어 카드 오버레이 제거·도크/`nextBar` 컴팩트 수치·세로 예산 감소 계약 테스트 (`TheaterLayoutTest`)
  - `videos.list` 배치 URL·응답 파싱·지역/공개/임베드 판정·정상 영상 순서 유지·`videos.list` 실패 시 원본 유지·`search()` 연결 계약 테스트 (`YouTubeDataApiTest`)

## 서명
- v1.0.0~v1.0.12와 **동일한 릴리스 서명 키**로 서명되어, 기존 곡 목록·설정·API 키·차단 기억을 유지한 채 덮어쓰기 설치됩니다.
- 서명 인증서 지문: `695e3c3e48e25b3f3e1142d654cc19f008083f154acbcc2294a7939fea5fbfe7`

## 업데이트 방법
- 앱 사이드바 하단 `업데이트 확인 (v1.0.13)` → `다운로드 및 설치` (SHA-256 검증 후 덮어쓰기 설치)
- 또는 GitHub Releases `v1.0.13`에서 `PickleKaraoke-v1.0.13-dark.apk`를 내려받아 설치

이 앱은 일반 안드로이드 태블릿용이며 차량 주행 제한 우회·차량 연동 기능을 포함하지 않습니다.
