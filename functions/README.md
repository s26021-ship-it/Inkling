# 표지·책 소개 프록시

도서관에 표지가 없는 책의 표지와 책 소개를 카카오 책 검색에서 찾아 돌려주는 Firebase Cloud Functions(2세대) 함수 `bookCover`입니다. 카카오 키는 앱에 넣지 않고 이 함수의 시크릿 `KAKAO_REST_KEY`로만 읽습니다.

## 요청과 응답

`POST`, `Content-Type: application/json`. `isbn`(ISBN13)이나, `title`과 `author` 둘 다가 필요합니다.

```json
{ "isbn": "9788937460449", "title": "데미안", "author": "헤르만 헤세", "publisher": "민음사" }
```

```json
{ "thumbnailUrl": "https://search1.kakaocdn.net/...", "contents": "..." }
```

찾지 못한 값은 `null`입니다. 쪽수는 돌려주지 않습니다. ISBN이 같은 책을 먼저 쓰고, 없거나 표지가 비면 제목, 저자, 출판사가 모두 맞는 책만 씁니다(출판사를 보내지 않으면 제목으로 찾지 않습니다).

| 상태 | 뜻 |
|---|---|
| 400, 405, 413, 415 | 요청 형식이 다름 |
| 429 | 호출 제한 |
| 502 | 카카오 호출 실패 |

## 캐시와 호출 제한

- 표지를 찾은 답은 6시간, 못 찾은 답은 10분, 최대 500건을 메모리에 둡니다. 실패는 두지 않습니다.
- 주소 하나에 분당 120번, 카카오 호출은 하루(UTC) 15,000번까지입니다.
- 메모리에만 세므로 인스턴스가 새로 뜨면 0부터입니다. 마지막 방어선은 카카오 일간 쿼터입니다.
- 앱만 호출하게 막는 App Check는 아직 없습니다. 출시 전에 추가합니다.
- 로그에는 오류 종류와 카카오의 상태 코드만 남깁니다.

## 로컬 실행

Node 22 이상이 필요합니다. 아래 명령은 `functions/`에서 실행합니다. 로그인과 Firebase 프로젝트는 필요 없습니다.

```bash
npm install
```

`functions/.secret.local`(저장소에 올리지 않음)에 `KAKAO_REST_KEY=<키>` 한 줄을 둡니다. `local.properties`에 키가 있으면 값을 화면에 내지 않고 옮길 수 있습니다.

```bash
grep '^KAKAO_REST_KEY=' ../local.properties > .secret.local
```

```bash
npm test
```

```bash
npm run serve
```

주소는 `http://127.0.0.1:5001/demo-inkling/asia-northeast3/bookCover`입니다.

앱에서 확인하려면 `local.properties`에 아래 줄을 넣고 debug 빌드를 다시 만듭니다. `10.0.2.2`는 Android 에뮬레이터에서 본 내 컴퓨터입니다. 평문 통신은 debug 빌드에서 이 주소에만 허용합니다.

```
COVER_PROXY_URL=http://10.0.2.2:5001/demo-inkling/asia-northeast3/bookCover
```

`local.properties`를 고치지 않고 `COVER_PROXY_URL` 환경 변수로 넘겨도 됩니다. 환경 변수가 있으면 우선합니다.

## 배포

프로젝트 생성, Blaze 요금제 전환, 로그인은 직접 합니다. 프로젝트 ID와 배포 주소는 저장소에 올리지 않습니다. 저장소 루트에서 실행합니다.

```bash
npx --prefix functions firebase login
```

```bash
npx --prefix functions firebase functions:secrets:set KAKAO_REST_KEY --project <프로젝트 ID>
```

```bash
npx --prefix functions firebase deploy --only functions --project <프로젝트 ID>
```

배포 직후 본인 함수 주소를 `URL`에 넣고 아래를 실행해 호출 제한이 주소별로 걸리는지 확인합니다(`{}`는 카카오를 부르지 않습니다). 60초 안에 429가 섞여야 정상이고, 그 직후 다른 네트워크에서 1번 호출하면 400이어야 합니다.

```bash
for i in $(seq 1 250); do curl -4 -s -o /dev/null -w '%{http_code}\n' -X POST "$URL" -H 'Content-Type: application/json' -H "X-Forwarded-For: 10.0.$i.1" -d '{}'; done | sort | uniq -c
```

배포 뒤 출력된 주소를 `local.properties`의 `COVER_PROXY_URL`에 넣습니다(release는 `https`만 씁니다). 예산 알림도 함께 설정합니다. 알림은 지출을 막지 않습니다.
