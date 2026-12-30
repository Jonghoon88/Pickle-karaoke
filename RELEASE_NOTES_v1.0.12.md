# 피클 노래방 (Pickle Karaoke) v1.0.12

SHA-256: b397a2654b383752e030ec8d7056fe554e4c64c4d62e7e82e83d3c3cf6589594

## 설치 파일
- `PickleKaraoke-v1.0.12-dark.apk` (5,000,856 bytes)
- 버전: `versionName = "1.0.12"`, `versionCode = 13`

## 실차 버그 수정 (v1.0.11 → v1.0.12)

### 공식 반주 채널 통째 차단 — `눈을` 검색 결과 0건
- **증상**: 차량에서 `눈을`을 검색했을 때 `검색 결과 (0) · 원본 50개에서 필터 · 차단 기억 48개 숨김`으로 결과가 모두 사라졌습니다.
- **원인**: `EmbedBlocklist`의 `REPEAT_THRESHOLD = 2` + `isChannelRepeated()` 때문에 `TJ노래방 공식 유튜브채널`·`금영 노래방 공식 유튜브 채널` 같은 공식 반주 채널에서 임베드 오류(101/150/153)가 2곡만 나도 `channelFails`에 채널 실패 횟수가 쌓여 **그 채널의 모든 곡이 통째로 숨겨지고** 있었습니다.
- **수정 (`EmbedBlocklist.kt`)**:
  - **공식 반주 채널 통차단 완전 해제**: `SearchQuery.isOfficialChannel(...)`(TJ·금영·KY·태진·은성반주기 등 공식 반주 채널 판별 재사용)에 해당하는 곡은
    - `isChannelRepeated(song)` → 항상 `false` (채널 통째 제외 금지)
    - `isChannelKnown(song)` → 항상 `false` (후순위 배치 금지)
    - `recordFailure(blocklist, song)` → 개별 `videoId`만 추가하고 공식 채널의 `channelFails` 카운트는 올리지 않음(기존 공식 채널 키도 정리)
  - **기존 저장 데이터 자동 정리**: `fromJson`에서 이미 기기에 저장된 공식 채널 제목 키(`t:...`)를 걸러내고, `apply`·`countHidden`·`repeatedChannelCount`에서도 공식 채널 키를 무시합니다. → **`차단 목록 초기화`를 누르지 않고 덮어쓰기 업데이트만 해도** 숨겨져 있던 공식 채널 곡이 즉시 살아나며, **이미 실패한 개별 `videoId` 차단은 그대로 유지**됩니다.
  - **일반 채널 정책은 유지**: 공식 반주 채널이 아닌 일반 채널은 기존처럼 2회 이상 실패 시 제외, 1회 실패 시 목록 맨 뒤 후순위 배치입니다.
  - **호출부 일관성**: `EmbedSkipPolicy.nextCandidate()`도 `EmbedBlocklist.isChannelRepeated(song)`을 그대로 사용하므로 공식 채널 곡을 건너뛰지 않습니다. `EmbedSkipPolicy.kt` 코드 변경은 필요 없었습니다.
- **단위 테스트 추가 (`EmbedBlocklistTest.kt`)**:
  - `TJ노래방 공식 유튜브채널`·`금영 노래방 공식 유튜브 채널`·`KY Karaoke`·`태진 노래방`·`은성반주기` 채널이 2회 이상 `recordFailure`되어도 `channelFails`가 비어 있고 `isChannelRepeated`·`isChannelKnown`이 항상 `false`인지 검증
  - 같은 공식 채널의 다른 영상은 `apply()`·`nextCandidate()`에 순서 그대로 남고, 실패한 `videoId` 2개만 제외되며 `countHidden`이 그 2개만 세는지 검증
  - v1.0.11 이하에서 저장된 옛 `channelFails` JSON(공식 채널 키 포함)을 `fromJson`한 뒤 공식 채널 곡이 즉시 살아나고 실패한 개별 `videoId`·일반 채널 차단은 유지되는지 검증
  - `fromJson`을 거치지 않은 인메모리 블록리스트에 남은 공식 채널 키도 무시·정리되는지 검증
  - 기존 일반 채널 정책 테스트(`TJ노래방`을 일반 채널 예시로 쓰던 부분)는 공식 채널이 아닌 일반 채널 이름으로 갱신

## 버전 · 테스트
- `versionName = "1.0.12"`, `versionCode = 13`, UI 표기 `업데이트 확인 (v1.0.12)`.
- 단위 테스트 **301개 전부 통과**(기존 297개 + 신규 4개, 실패 0).

## 서명
- v1.0.0~v1.0.11과 **동일한 릴리스 서명 키**로 서명되어, 기존 곡 목록·설정·API 키·차단 기억(개별 videoId)을 유지한 채 덮어쓰기 설치됩니다.
- 서명 인증서 지문: `695e3c3e48e25b3f3e1142d654cc19f008083f154acbcc2294a7939fea5fbfe7`

## 업데이트 방법
- 앱 사이드바 하단 `업데이트 확인 (v1.0.12)` → `다운로드 및 설치` (SHA-256 검증 후 덮어쓰기 설치)
- 또는 GitHub Releases `v1.0.12`에서 `PickleKaraoke-v1.0.12-dark.apk`를 내려받아 설치
- 별도 조치 불필요: 기존 차단 목록 초기화 없이 덮어쓰기만 하면 공식 채널 곡이 즉시 복구됩니다.

이 앱은 일반 안드로이드 태블릿용이며 차량 주행 제한 우회·차량 연동 기능을 포함하지 않습니다.
