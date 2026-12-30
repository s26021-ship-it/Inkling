# Inkling

책에서 마음에 남은 문장을 사진으로 찍어 모으는 Android 앱입니다. Jetpack Compose로 만듭니다.

## 현재 상태

개발 초기 단계입니다. 실행하면 처음 한 번은 시작하기 화면이 나오고 이어서 홈이 열립니다. 그다음부터는 바로 홈이 열립니다. 화면은 Navigation 3로 연결돼 있으며, 홈과 책장 목록에는 하단 탭 3개(오늘, 밑줄 긋기, 책장)가 있습니다. 촬영 화면에서는 CameraX 카메라와 ML Kit 한국어 글자 인식이 동작하고, 사진 고르기와 직접 입력도 할 수 있습니다.

기록(책, 문장 등)은 기기 안의 Room DB에 저장해 앱을 껐다 켜도 남습니다. 저장하지 않고 작성 중이던 문장, 직접 등록한 책 정보, 감상은 따로 보관해 다시 열었을 때 이어 쓸 수 있습니다. DataStore에는 시작 화면과 알림 안내를 봤는지, 알림 켬과 시간, 알림 권한을 설명할 수 있었던 적, 문장 글꼴을 남깁니다. debug 빌드는 DB를 처음 만들 때 견본 데이터를 넣고, 출시 빌드는 빈 상태로 시작합니다.

다음 기능도 동작합니다.

- 도서관 API를 이용한 책 검색과 표지 저장(프록시 주소를 넣어 빌드해야 합니다. [프록시](#프록시) 참고)
- 도서관에 표지가 없는 책의 표지와 소개를 카카오 책 검색에서 채우기(같은 프록시를 씁니다)
- 설정한 시간에 보내는 매일 알림(정확한 알람이 아니라 조금 늦을 수 있습니다)
- 백업 파일 만들기와 가져오기(책, 문장, 오늘의 문장 기록을 담습니다. 가져올 때 이미 있는 기록은 고치지 않습니다)

가입 없이 쓰고 기록을 내 기기에 두도록 로그인과 기록 서버는 두지 않습니다. 서버는 도서관 검색과 표지·책 소개를 중계하는 프록시 하나뿐입니다([`docs/PRODUCT_BRIEF.md`](docs/PRODUCT_BRIEF.md)).

카메라 권한은 촬영 화면에 들어갈 때 묻고, 촬영한 사진은 파일로 남기지 않습니다. 알림 권한은 알림을 받겠다고 누를 때 묻습니다. 기기를 다시 켠 뒤 알림을 다시 예약하려고 부팅 완료 권한을 선언합니다. 라이브러리가 요구하는 권한(인터넷, 네트워크 상태, 절전 해제, 포그라운드 서비스)과 앱 시작 시 초기화(WorkManager, ML Kit, OkHttp)는 이미 적용됩니다.

공통 컴포넌트는 `ui/component/`의 `ComponentCatalog.kt`, `BookCatalog.kt`, `QuoteCatalog.kt` Preview에서 볼 수 있습니다. 책 문장 글꼴은 본명조(Noto Serif KR, 기본값), 본고딕(Noto Sans KR), 나눔명조, 고운바탕, 고운돋움, 나눔손글씨 펜 6종 중 하나를 설정("내 정보")에서 고릅니다. 글꼴의 OFL 라이선스 문서는 `app/src/main/assets/licenses/`에 있습니다. 작업 현황과 다음 할 일은 [`docs/HANDOFF.md`](docs/HANDOFF.md)에 정리합니다.

## 디자인

화면 디자인은 Figma 파일 "Inkling v3"를 기준으로 합니다.

별도의 PRD 파일은 없습니다. 제품 조건은 [`docs/HANDOFF.md`](docs/HANDOFF.md)의 "공통 조건 원문"에, 제품 의도는 [`docs/PRODUCT_BRIEF.md`](docs/PRODUCT_BRIEF.md)에 있습니다. 앱의 주요 흐름은 다음과 같습니다.

- 마음에 남은 문장을 사진으로 찍어 모으기
- 모은 기록을 책장에서 보기
- 문장을 공유 카드로 만들기
- 위젯으로 보기

## UI 기초 작업

화면 구현에 앞서 다음 작업을 진행했습니다.

| 이슈 | 내용 |
|---|---|
| [#1](https://github.com/s26021-ship-it/Inkling/issues/1) | 프로젝트 초기 설정과 README 작성 |
| [#2](https://github.com/s26021-ship-it/Inkling/issues/2) | 글꼴 적용: Playfair Display, Noto Serif KR, Noto Sans KR |
| [#3](https://github.com/s26021-ship-it/Inkling/issues/3) | 디자인 토큰 적용 |
| [#4](https://github.com/s26021-ship-it/Inkling/issues/4) | 아이콘 적용 |

디자인은 라이트 테마 고정을 기준으로 합니다. `InklingTheme`은 시스템 다크 모드와 동적 색상(dynamic color)을 따르지 않으며, 토큰은 `InklingTheme.colors`·`typography`·`spacing`·`shapes`·`shadows`로 씁니다. 아이콘은 `ui/theme/InklingIcons.kt`로 씁니다. `ui/theme/ThemeCatalog.kt`의 Preview에서 토큰과 아이콘 목록을 볼 수 있습니다.

## 기술 스택

| 영역 | 사용 기술 |
|---|---|
| 언어 | Kotlin 2.5.0 |
| UI | Jetpack Compose (BOM 2026.12.00), Material 3 |
| 화면 이동·상태 | Navigation 3, Lifecycle (ViewModel) |
| 의존성 주입 | Koin |
| 로컬 저장 | Room, DataStore (Preferences) |
| 네트워크·직렬화 | OkHttp, kotlinx.serialization |
| 이미지 | Coil |
| 카메라·문자 인식 | CameraX, ML Kit 텍스트 인식 (한국어) |
| 위젯·백그라운드 | Glance, WorkManager |
| 비동기 | Kotlin Coroutines |
| 테스트 | JUnit 4, AndroidX Test, Espresso, Compose UI Test, MockWebServer, Koin Test, Coroutines Test, Room Testing |
| 빌드 | Gradle 9.6.0 (Kotlin DSL), Android Gradle Plugin 9.5.3, KSP, Room Gradle 플러그인, Version Catalog |

라이브러리 버전은 [`gradle/libs.versions.toml`](gradle/libs.versions.toml)에서 관리합니다. 라이브러리 비교, 패키지·DB 구조 초안, 데이터 규칙은 [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)를 참고합니다.

## 시작하기

### 요구사항

- Android Studio: Android Gradle Plugin 9.5.3을 지원하는 버전
- JDK: Gradle daemon은 JDK 25 toolchain을 사용합니다([`gradle/gradle-daemon-jvm.properties`](gradle/gradle-daemon-jvm.properties)). 앱의 Java source/target 호환 버전은 11입니다.
- Android SDK: `compileSdk` 37.1, `targetSdk` 37, `minSdk` 34 (Android 14 이상 기기 또는 에뮬레이터)

### 빌드와 실행

터미널에서 빌드하려면 먼저 Java(`JAVA_HOME`)와 Android SDK 경로(`local.properties`의 `sdk.dir` 또는 `ANDROID_HOME`)를 설정해야 합니다.

```bash
git clone https://github.com/s26021-ship-it/Inkling.git
cd Inkling
./gradlew assembleDebug
```

Windows의 cmd나 PowerShell에서는 `./gradlew` 대신 `.\gradlew.bat`을 사용합니다.

Android SDK 경로는 `local.properties`의 `sdk.dir`로 지정합니다. Android Studio에서 프로젝트를 열면 자동으로 만들어지며, 이 파일은 저장소에 커밋하지 않습니다. 앱 실행은 Android Studio에서 `app` 구성을 선택해 기기나 에뮬레이터에 설치합니다.

### 프록시

도서관 인증키와 카카오 키를 앱에 넣지 않으려고 [`proxy/`](proxy/README.md)의 Cloudflare Worker를 거칩니다. 아래 값은 환경 변수나 Git에서 뺀 `local.properties`에 넣으며, 환경 변수가 있으면 우선합니다.

| 이름 | 쓰임 |
|---|---|
| `PROXY_URL` | Worker 기준 주소. release는 https만 씁니다. 비면 책 검색이 "쓸 수 없음"이고 약관은 "준비 중"입니다 |
| `PLAY_CLOUD_PROJECT_NUMBER` | Play Integrity용. 없으면 인증을 건너뜁니다 |
| `PROXY_DEBUG_TOKEN` | debug 빌드가 인증 대신 쓰는 값 |
| `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` | 넷 다 있으면 release를 서명합니다 |

검색어, ISBN, 표지가 없는 책의 제목·저자·출판사가 프록시를 거쳐 도서관과 카카오로 전달됩니다. 도서관 API에서 확인한 동작은 [`docs/API_NOTES.md`](docs/API_NOTES.md)에 있습니다.

## 프로젝트 구조

단일 모듈(`:app`)이며 패키지와 `applicationId`는 `com.project.inkling`입니다.

```
Inkling/
├── app/
│   ├── build.gradle.kts
│   ├── schemas/                      # Room DB 스키마
│   └── src/
│       ├── main/
│       │   ├── java/com/project/inkling/
│       │   │   ├── MainActivity.kt   # 앱 진입점
│       │   │   ├── InklingApplication.kt # Koin 시작
│       │   │   ├── data/backup/      # 백업 파일 만들기와 가져오기
│       │   │   ├── data/cover/       # 책 표지 받기와 저장
│       │   │   ├── data/db/          # Room DB, DAO, Entity
│       │   │   ├── data/draft/       # 작성 중인 내용 저장
│       │   │   ├── data/proxy/       # 프록시 주소와 앱 인증 세션
│       │   │   ├── data/repository/  # Repository 인터페이스와 Room·메모리 구현
│       │   │   ├── data/search/      # 도서관 API 검색과 검색 캐시
│       │   │   ├── data/settings/    # DataStore를 쓰는 설정 저장
│       │   │   ├── di/               # Koin 모듈
│       │   │   ├── domain/           # 모델과 규칙
│       │   │   ├── notification/     # 매일 알림 예약과 보내기
│       │   │   ├── ui/component/     # 공통 컴포넌트와 Preview 카탈로그
│       │   │   ├── ui/format/        # 모델을 화면 값으로 바꾸는 함수
│       │   │   ├── ui/navigation/    # 화면 이동
│       │   │   ├── ui/permission/    # 알림 권한 요청
│       │   │   ├── ui/theme/         # 색·글꼴·간격·모서리·그림자 토큰, 아이콘, 테마
│       │   │   ├── ui/<기능>/        # start, home, bookshelf, capture, quote, share, settings 화면
│       │   │   └── widget/           # Glance 위젯
│       │   ├── res/                  # 리소스
│       │   └── AndroidManifest.xml
│       ├── debug/                    # 견본 데이터와 Preview
│       ├── release/                  # 빈 시작 데이터
│       ├── test/, testDebug/, testRelease/ # 단위 테스트
│       └── androidTest/              # 계측 테스트
├── docs/
│   ├── API_NOTES.md                  # 도서관 API 확인 기록
│   ├── ARCHITECTURE.md               # 라이브러리 비교, 패키지·DB 구조, 데이터 규칙
│   ├── HANDOFF.md                    # 현재 상태, 다음 할 일, 공통 조건 원문
│   ├── PRODUCT_BRIEF.md              # 제품 의도
│   └── UI_SCREENS.md                 # 화면 50개의 컴포넌트·이동·비교 상태
├── proxy/                            # Cloudflare Worker(검색·표지 중계, 약관 페이지)
├── gradle/libs.versions.toml
├── build.gradle.kts
└── settings.gradle.kts
```

## 테스트와 검사

| 목적 | 명령 |
|---|---|
| 단위 테스트 | `./gradlew testDebugUnitTest` |
| 출시 빌드의 단위 테스트(빈 상태로 시작하는지 확인) | `./gradlew testReleaseUnitTest -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false` |
| 프록시 테스트 | `proxy/`에서 `npm test` |
| Lint | `./gradlew lintDebug` |
| 계측 테스트 (기기 또는 에뮬레이터 필요) | `./gradlew connectedDebugAndroidTest` |

현재 테스트는 글꼴·텍스트 스타일 단위 테스트(`TypeTest`), 디자인 토큰 단위 테스트(`TokenTest`, `ShadowTest`), 아이콘 단위 테스트(`IconTest`), 컴포넌트 단위 테스트, 모델·Repository·Koin 구성 단위 테스트와 계측 테스트(배치, 줄바꿈, 접근성 의미, 토스트, 시트·다이얼로그, 책·문장 컴포넌트, 색 고르기)가 있고, 기능별 화면·ViewModel·화면 이동 테스트도 있습니다. DB, 작성 중인 내용, 백업, 도서관 검색, 표지, 알림, 위젯 테스트도 있습니다.

## 라이선스

라이선스는 아직 정해지지 않았습니다.
