# 프록시 (Cloudflare Workers)

도서관 인증키와 카카오 키를 앱에 넣지 않으려고 두는 Worker `inkling-proxy`입니다. 이용약관(`/terms`)과 개인정보 처리방침(`/privacy`) 페이지도 `public/`에서 함께 제공합니다.

## 요청

모두 `POST`, `Content-Type: application/json`입니다. 검색어가 주소 로그에 남지 않게 본문으로만 받습니다.

| 주소 | 본문 | 응답 |
|---|---|---|
| `/session` | `integrityToken`, `requestHash`(debug 빌드는 `debugToken`) | `token`, `expiresInSeconds`(1시간) |
| `/library` | `field`(title, author, isbn), `query`(100자), `page`(1~500) | 국립중앙도서관 JSON 그대로 |
| `/cover` | `isbn` 또는 `title`과 `author`(, `publisher`) | `thumbnailUrl`, `contents`(없으면 null) |

`REQUIRE_INTEGRITY`가 `"false"`가 아니면 `/library`와 `/cover`는 `Authorization: Bearer <token>`이 필요합니다(401).

그 밖의 상태: 400·404·405·413·415(요청 형식), 403(인증 실패), 424(도서관이 거절), 429(호출 제한), 502·504(상위 API 실패), 503(인증 설정 없음).

## 호출 제한

- 주소별 분당: 검색 120, 표지 120, 세션 10(검색과 표지는 세션별로도 120) (Workers Rate Limiting, 위치별 근사치)
- 하루(UTC) 합계: 카카오 15,000, 도서관 10,000 (Durable Object `DailyCounter`)
- 로그와 추적은 켜지 않습니다.

## 시크릿

| 이름 | 쓰임 |
|---|---|
| `KAKAO_REST_KEY`, `NL_API_KEY` | 상위 API 키 |
| `SESSION_SECRET` | 세션 토큰 서명(임의의 긴 문자열) |
| `GOOGLE_SERVICE_ACCOUNT` | Play Integrity 확인용 서비스 계정 JSON |
| `DEBUG_TOKEN` | debug 빌드용. 앱의 `PROXY_DEBUG_TOKEN`과 같은 값. 32바이트 이상 난수를 쓰고, 앱을 공개할 때는 지웁니다 |

배포된 Worker에는 `npx wrangler secret put <이름>`으로, 로컬에는 `.dev.vars`(저장소에 올리지 않음)에 둡니다.

## 실행과 배포

이 폴더에서 실행합니다.

```bash
npm install
```

```bash
npm test
```

```bash
npm run serve
```

로컬 주소는 `http://127.0.0.1:8787`이고 Android 에뮬레이터에서는 `http://10.0.2.2:8787`입니다.

```bash
npm run deploy
```

배포 주소는 저장소에 적지 않고 `local.properties`의 `PROXY_URL`에 넣습니다.

## 앱 인증 켜기

1. Play Console의 앱 무결성에서 Google Cloud 프로젝트를 연결하고 Play Integrity API를 켭니다.
2. 서비스 계정 키를 `GOOGLE_SERVICE_ACCOUNT`에, 임의 값을 `SESSION_SECRET`에 넣습니다.
3. 앱 `local.properties`에 `PLAY_CLOUD_PROJECT_NUMBER`를 넣고 내부 테스트에 올립니다.
4. Play에서 설치한 앱으로 검색을 확인한 뒤 `wrangler.jsonc`의 `REQUIRE_INTEGRITY`를 `"true"`로 바꿔 다시 배포합니다.
