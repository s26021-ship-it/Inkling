# 구조와 라이브러리

기능 구현 전에 정한 라이브러리, 패키지 구조, DB 구조입니다. 아래 DB 구조와 패키지 그림은 그때의 초안이라 실제 코드와 다를 수 있습니다. 기록 DB, 도서관 검색, 표지 저장, 알림, 백업 파일은 구현돼 있으며, DB의 현재 구조는 `app/schemas`에 있습니다. 도서관 API의 실제 응답은 [`API_NOTES.md`](API_NOTES.md)에 정리했습니다.

## 전제

- 자체 서버와 로그인이 없습니다. 기기 DB가 유일한 원본입니다.
- 단일 모듈 `:app`을 유지합니다.
- 의존 방향은 화면(Compose) → ViewModel → Repository → DB·API 한쪽뿐입니다. 위젯과 알림은 Repository를 직접 씁니다.
- 화면은 DB를 관찰하고, 화면끼리는 ID만 넘깁니다.

## 라이브러리

| 용도 | 선택 | 다운로드 증가 | 설치 크기 증가 | 선택 이유 |
|---|---|---:|---:|---|
| DB | Room 2.8.5 | 52KB | 105KB | WorkManager가 Room 2를 쓴다. Room 3을 넣으면 두 버전이 함께 들어간다 |
| 설정 | DataStore 1.3.0 | 84KB | 168KB | 작은 설정값 저장 |
| 통신 | OkHttp 5.5.1 | 155KB | 251KB | 요청 취소와 시간 제한을 직접 다룬다 |
| JSON | kotlinx.serialization 1.13.0 | 10KB | 26KB | 화면 이동 경로의 직렬화에도 쓴다 |
| 표지 | Coil 3.7.0 | 218KB | 379KB | Compose를 지원하고 OkHttp를 함께 쓴다 |
| 촬영 | CameraX 1.7.0 | 452KB | 919KB | Compose 미리보기를 지원한다 |
| 글자 인식 | ML Kit 한국어 16.0.1 | 6,304KB | 13,620KB | 모델이 앱에 들어 있어 인터넷 없이 인식한다 |
| 화면 이동 | Navigation 3 1.2.2 | 164KB | 330KB | 뒤로 가기 목록을 앱이 직접 다룬다 |
| 예약 작업 | WorkManager 2.12.0 | 110KB | 236KB | Glance도 사용한다 |
| 위젯 | Glance 1.2.0 | 166KB | 391KB | Compose 방식으로 위젯을 만든다 |
| 의존성 주입 | Koin 4.2.2 | 9KB | 34KB | 코드 생성이 없다 |
| 전체 | | 7,605KB | 16,072KB | 겹치는 의존성이 있어 합계와 다르다 |

측정 조건: 2026-12-23, 빈 Compose 앱에 라이브러리를 하나씩 넣어 R8로 줄인 릴리스 APK를 비교했습니다. arm64 기준이고 기능을 최소로만 호출했으므로 실제 앱에서는 더 커질 수 있습니다. 다운로드 크기는 파일별로 압축해 계산한 어림값입니다.

선택한 라이브러리는 Kotlin 2.5.0, AGP 9.5.3, compileSdk 37.1에서 모두 함께 빌드되는 것을 확인했습니다. KSP(2.3.16)는 Room만 씁니다.

### 쓰지 않는 것

| 후보 | 호환성(Kotlin 2.5.0) | KSP | 다운로드 증가 | 설치 크기 증가 | 쓰지 않는 이유 |
|---|---|---|---:|---:|---|
| Retrofit 3.0.0 | 빌드됨 | 안 씀 | 180KB(OkHttp 포함) | 302KB(OkHttp 포함) | API 주소가 하나뿐이라 인터페이스 선언의 이점이 작다. OkHttp만 쓸 때보다 약 25KB 크다 |
| Hilt 2.61 | 빌드 실패 | 씀 | 측정 못 함 | 측정 못 함 | 지원하는 Kotlin 메타데이터가 2.4.0까지다 |
| Room 3.0.3 | 빌드됨 | 씀 | 68KB | 133KB | WorkManager의 Room 2와 겹친다 |
| Navigation Compose 2.10.2 | 빌드됨 | 안 씀 | 168KB | 328KB | 크기가 거의 같고, 뒤로 가기 목록을 직접 다루는 쪽을 골랐다 |

### 알아 둘 점

- Kotlin 2.2.10에서는 Coil 3.7.0과 kotlinx.serialization 1.13.0이 컴파일되지 않아 Kotlin을 2.5.0으로 올렸습니다.
- Coil 3.7.0은 compileSdk 37.1 이상을 요구합니다.
- ML Kit은 사진과 인식 결과를 Google로 보내지 않습니다([약관](https://developers.google.com/ml-kit/terms)). 대신 진단과 사용 분석을 위해 기기 정보, 앱 정보, 설치 단위 식별자, 성능 지표를 보냅니다([공식 고지](https://developers.google.com/ml-kit/android-data-disclosure)). Play 스토어의 데이터 보안 양식에 신고하고 개인정보 처리방침에도 적어야 합니다.
- 출시 빌드에서 ML Kit 등록 클래스의 기본 생성자가 지워지지 않도록 `rules.keep`에 규칙을 뒀습니다. 글자 인식 기능은 출시 빌드로도 확인해야 합니다.
- CameraX가 가져오는 Guava 33.2.1에는 알려진 취약점(CVE-2026-102554)이 있어 `app/build.gradle.kts`의 의존성 제약으로 33.7.2로 올렸습니다. CameraX를 올리면 제약이 더 필요한지 다시 확인합니다.
- 촬영과 글자 인식 코드는 `ui/capture/`에 있습니다. 사진은 파일로 남기지 않아 `data/ocr/`는 만들지 않았습니다.

## 패키지 구조

```
com.project.inkling
├── data/
│   ├── db/            # 기록 DB와 임시 DB, 엔티티, DAO, 마이그레이션
│   ├── library/       # 도서관 API 요청, 응답 해석, 오류 구분
│   ├── cover/         # 표지 받기와 저장
│   ├── ocr/           # 사진 회전·축소, 글자 인식
│   ├── settings/      # DataStore
│   ├── backup/        # 백업 파일 만들기·가져오기, 모든 기록 지우기
│   └── repository/    # 화면이 쓰는 데이터 창구
├── domain/            # 검색 결과 합치기, ISBN 검사, 오늘의 문장 고르기, 읽은 기간 계산
├── ui/
│   ├── theme/         # 기존 토큰과 아이콘
│   ├── component/     # 두 번 이상 쓰는 UI
│   ├── navigation/    # 화면 경로와 뒤로 가기 목록
│   └── start, home, bookshelf, capture, quote, share, settings/
├── widget/
├── notification/
└── di/                # Koin 모듈
```

- `domain`에는 Android에 의존하지 않는 규칙만 둡니다. Repository가 DB 엔티티를 `domain` 모델로 바꿉니다. 한 줄 전달용 클래스는 만들지 않습니다.
- 현재 시각, 날짜, 네트워크, 글자 인식은 인터페이스로 받아 테스트에서 바꿉니다.
- 폴더는 해당 기능을 구현할 때 만듭니다. 지금 `data/`에는 `backup/`, `cover/`, `db/`, `draft/`, `repository/`, `search/`, `settings/`가 있고, 그 밖에 `domain/`, `di/`, `notification/`, `widget/`과 `ui/` 아래의 화면 폴더, `ui/navigation/`, `ui/permission/`이 있습니다.
- 화면 이동은 Navigation 3이며 홈과 책장 두 뒤로 가기 목록을 `ui/navigation/AppNavigator`가 바꿉니다. 화면마다 `AppKey.id`로 ViewModel과 저장 상태가 따로 있습니다. 전환 움직임은 없습니다.
- 책과 문장은 Room(`inkling.db`)에 저장합니다. 메모리 구현(`InMemory…`)은 설정 저장의 바탕과 테스트에 씁니다. 인증키 없이 빌드하면 책 검색은 "쓸 수 없음"을 돌려줍니다.
- ViewModel은 화면 폴더의 `ui/<기능>/<기능>Module.kt`에 등록하고, `di/AppModules.kt`에서 모읍니다.

## DB 구조

자동 백업 범위와 쓰임이 달라 파일을 셋으로 나눕니다.

| 파일 | 내용 | 자동 백업 |
|---|---|---|
| `inkling.db` | Book, Quote, DailyPick | 포함 |
| `draft.db` | 작성 중인 내용(Draft) | 제외 |
| `cache.db` | 검색 결과(SearchCache) | 제외 |

백업 규칙은 포함할 파일만 적는 방식으로 씁니다. `inkling.db`와 `inkling.db-wal`만 넣으면 설정, 사진, 표지 파일, `draft.db`, `cache.db`, ML Kit이 만드는 파일은 저절로 빠집니다. 클라우드 백업과 기기 간 이동은 규칙이 따로라 둘 다 같은 범위로 적습니다. DB를 만들 때 방금 저장한 문장까지 복원되는지 확인합니다.

### Book

| 칸 | 형식 | 설명 |
|---|---|---|
| id | TEXT, 기본 키 | UUID. 직접 등록은 화면에 들어올 때, 검색 결과는 책마다 하나씩 미리 정해 중복 저장을 막는다 |
| title, author | TEXT | API에 저자가 없으면 빈 문자열로 저장하고 화면에서 저자가 없다고 알린다 |
| publisher, isbn13, description | TEXT, 비어 있을 수 있음 | API 값이 없을 수 있다 |
| publishYear, pageCount | INTEGER, 비어 있을 수 있음 | API 값의 형식이 다르면 비운다. publishYear는 출판예정일의 연도를 쓰는 안이며 #9에서 확인한다 |
| source | TEXT | LIBRARY, MANUAL |
| coverUrl, coverFile | TEXT, 비어 있을 수 있음 | coverFile은 파일 이름만 저장한다. 복원 뒤 파일이 없으면 coverUrl로 다시 받고, 그것도 없으면 이미지 없음 표지(회색 바탕과 그림 아이콘)를 보여 준다. coverColor가 있으면 둘 다 비운다 |
| coverColor | TEXT, 비어 있을 수 있음 | 사용자가 고른 표지 색(`#RRGGBB`). 직접 등록하거나 "색 표지로 바꾸기"를 골랐을 때만 있다 |
| status | TEXT | WANT, READING, FINISHED, STOPPED |
| rating | INTEGER, 비어 있을 수 있음 | 0.5 단위를 1~10으로 저장 |
| startDate, endDate | TEXT, 비어 있을 수 있음 | `YYYY-MM-DD`, 시간대 없음 |
| review | TEXT, 비어 있을 수 있음 | |
| reviewedAt | INTEGER, 비어 있을 수 있음 | UTC 밀리초 |
| createdAt, updatedAt | INTEGER | UTC 밀리초 |

### Quote

| 칸 | 형식 | 설명 |
|---|---|---|
| id | TEXT, 기본 키 | UUID. 화면에 들어올 때 문장마다 하나씩 정해 중복 저장을 막는다 |
| bookId | TEXT, 외래 키 | 책을 지우면 함께 지운다 |
| text | TEXT | |
| page | INTEGER, 비어 있을 수 있음 | |
| thought | TEXT, 비어 있을 수 있음 | |
| thoughtAt | INTEGER, 비어 있을 수 있음 | 생각을 남긴 때, UTC 밀리초. 생각 글이 바뀔 때만 고치고, 생각을 비우면 함께 비운다 |
| createdAt, updatedAt | INTEGER | UTC 밀리초 |
| deletedAt | INTEGER, 비어 있을 수 있음 | 값이 있으면 모든 목록과 통계에서 뺀다 |

여러 문장을 한 번에 저장하면 createdAt이 같습니다. 고른 순서대로 보여 주려면 저장 순서를 함께 남겨야 하며, 메모리 구현은 늘어나는 번호를 씁니다. DB를 만들 때 칸을 정합니다.

### DailyPick

| 칸 | 형식 | 설명 |
|---|---|---|
| date | TEXT, 기본 키 | `YYYY-MM-DD`. 하루에 한 문장 |
| quoteId | TEXT, 외래 키 | 문장을 완전히 지우면 함께 지우고 다시 고른다 |

### Draft와 SearchCache

- Draft: 화면 종류(문장 저장, 직접 입력, 직접 등록, 감상)를 키로, 작성 중인 내용을 JSON으로 저장합니다. 감상만 책마다 따로 쓰므로 책 ID도 키에 넣습니다. 문장 저장과 직접 입력에서 고른 책은 키가 아니라 내용에 넣어, 책을 바꾸거나 추가하고 돌아와도 쓰던 내용이 남게 합니다. 미리 정한 책 ID와 문장 ID도 함께 저장합니다. 저장하거나 버리면 지웁니다.
- SearchCache: 검색 종류(제목, 저자, ISBN), 정리한 검색어, 쪽 번호를 키로 씁니다. 요청 주소와 인증키는 저장하지 않습니다. OkHttp의 디스크 캐시는 주소를 저장하므로 쓰지 않습니다.

### 인덱스

| 대상 | 쓰는 곳 |
|---|---|
| Book.isbn13 | 검색 결과의 "책장에 있음" 표시, 같은 책 확인 |
| Book.status | 책장 필터 |
| Quote(bookId, createdAt) | 책 상세의 문장 목록, 책별 문장 수 |
| Quote.createdAt | 모은 문장 전체 |
| DailyPick.quoteId | 보여 준 적 있는 문장 확인, 외래 키 |

`isbn13`은 중복을 막지 않습니다. 같은 책이 있을 때 알려 주는 화면이 따로 있기 때문입니다.

### 저장과 삭제

- Book과 Quote는 `REPLACE`로 저장하지 않습니다. 기존 행을 지웠다가 넣는 방식이라 딸린 문장과 이력이 함께 지워집니다. `@Upsert`나 `@Update`를 씁니다.
- 책을 먼저 저장하고 표지는 뒤에 받습니다. 표지를 못 받아도 책 저장은 성공입니다.
- 여러 문장 저장과 백업 가져오기도 각각 한 트랜잭션으로 처리해 일부만 저장되지 않게 합니다.
- 책 삭제는 `inkling.db`의 한 트랜잭션으로 책, 문장, DailyPick을 함께 지웁니다. 표지 파일, 그 책의 감상 Draft, "마지막에 고른 책"은 그 뒤에 정리하고, 실패해 남은 것은 다음 실행 때 지웁니다. 문장 저장과 직접 입력의 Draft에서 그 책을 골라 뒀다면 책 선택만 비우고 쓰던 내용은 남깁니다.
- 문장 삭제는 `deletedAt`을 기록하고 5초 뒤에 완전히 지웁니다. 5초 안에 취소하면 `deletedAt`을 비웁니다. 기기 접근성 설정으로 토스트가 더 오래 보이면 지우는 시점도 그만큼 늦춥니다. 토스트가 떠 있는 동안 지워지지 않도록 2초를 더 기다립니다. 되돌리기는 화면이 아니라 앱 화면 전체에 하나뿐인 `DeletedQuoteViewModel`이 맡아, 토스트가 다른 화면까지 따라갑니다. (사용자 답변, 2026-12-26) 토스트가 되돌리기 없이 닫히거나, 다음 문장을 지우거나, 책 상세에서 다른 독서 상태를 고르거나, 책이나 모든 기록을 지우거나, 이 ViewModel이 끝나면 바로 지웁니다. 표시 시간이 "제한 없음"이면 이때만 지웁니다. 화면을 벗어나도 계속되도록 앱 범위에서 처리하고, 앱이 꺼져 남은 것은 다음 실행 때 지웁니다. 지울 때 `deletedAt`이 아직 있는지 다시 확인합니다.

### 동작 규칙

- 오늘의 문장: 기기 시간대 기준으로 오늘보다 전에 저장한 문장에서 고릅니다. 보여 준 적 없는 문장이 먼저이고, 없으면 가장 오래전에 보여 준 문장입니다. 순서가 같으면 날짜와 ID로 정하고, 예전 문장이 없으면 오늘 모은 문장을 씁니다.
- 앱, 위젯, 알림은 모두 DailyPick의 같은 문장을 씁니다. "다른 문장"은 앱 화면의 카드만 바꾸고 DailyPick은 바꾸지 않습니다.
- 오늘의 문장을 삭제하면 다음 문장을 바로 보여 줍니다. (사용자 답변, 2026-12-26) 5초 동안 DailyPick은 바꾸지 않아 취소하면 원래 문장이 돌아오고, 완전히 지워지면 보여 주던 문장이 DailyPick이 됩니다. 두 문장이 달라지지 않도록 완전히 지울 때와 같은 방법으로 미리 고릅니다. 오늘의 문장을 아직 고르지 않았으면 숨기기 전에 고릅니다.
- 읽은 기간: 시작일과 끝난 날을 모두 셉니다. 끝난 날이 시작일보다 빠르면 저장을 막습니다.
- 올해 읽은 책: `status`가 FINISHED이고 `endDate`가 올해인 책의 수입니다.
- 검색 캐시: 정상 결과는 24시간, 빈 결과는 10분 동안 씁니다. 검색어 200개까지 두고 오류는 저장하지 않습니다.
- 설정(DataStore): 시작 화면 봄, 알림 켬, 알림 시간, 알림 안내 봄, 문장 글꼴(`quote_font`)을 DataStore(`settings`)에 저장합니다. 마지막에 고른 책은 메모리에만 둡니다. `res/xml`의 백업 규칙은 `inkling.db`와 `inkling.db-wal`만 적어 이 파일은 백업되지 않습니다.

### 마이그레이션

- 구조를 바꿀 때마다 마이그레이션과 테스트를 함께 씁니다. 기존 데이터를 지우는 방식은 쓰지 않습니다.
- Room 스키마 파일(`app/schemas`)을 저장소에 남겨 이전 버전에서 올라오는 과정을 검사합니다.

## 확인이 더 필요한 것

- 도서관 API의 실제 응답 형식과 빈 값 비율(#9). Book의 칸과 SearchCache 구조가 바뀔 수 있습니다.
- API 이용약관은 실행 결과의 앞, 뒤, 중간에 다른 내용을 넣지 못하게 합니다(제4조). 제목·저자 결과를 합쳐 정렬하고 "책장에 있음"을 표시해도 되는지 도서관에 확인해야 합니다.
- API 이용약관은 "국립중앙도서관 OpenAPI"를 사용한 결과임을 밝히게 합니다(제6조). 검색 화면의 출처 문구를 이에 맞춰야 합니다.
- 앱에 인증키를 넣어 배포해도 되는지, 표지, 검색 결과, 책 소개를 기기에 저장해도 되는지는 약관에 적혀 있지 않습니다.
