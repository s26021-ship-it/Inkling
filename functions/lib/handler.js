const { readQuery, hasIsbn, isSameBook, thumbnailOf, contentsOf } = require("./match");

const KAKAO_URL = "https://dapi.kakao.com/v3/search/book";
const KAKAO_TIMEOUT_MILLIS = 5000;
const BODY_MAX_BYTES = 4096;
const FOUND_TTL_MILLIS = 6 * 60 * 60 * 1000;
const EMPTY_TTL_MILLIS = 10 * 60 * 1000;
const CACHE_MAX_ENTRIES = 500;
const MINUTE_MILLIS = 60 * 1000;
const DAY_MILLIS = 24 * 60 * MINUTE_MILLIS;
// 통신사는 여러 사람이 한 주소를 함께 쓰므로 넉넉히 둔다.
const REQUESTS_PER_ADDRESS_PER_MINUTE = 120;
// 여기의 하루는 UTC라 카카오의 하루와 어긋날 수 있어 일간 쿼터 30,000건의 절반으로 둔다.
const KAKAO_CALLS_PER_DAY = 15000;

class UpstreamError extends Error {
  constructor(status) {
    super("kakao request failed");
    this.status = status;
  }
}

function createHandler({ readKey, fetchFromKakao, now, logFailure, limits = {} }) {
  const perMinute = limits.perMinute ?? REQUESTS_PER_ADDRESS_PER_MINUTE;
  const perDay = limits.perDay ?? KAKAO_CALLS_PER_DAY;
  const cache = new Map();
  const running = new Map();
  let minute = { start: 0, counts: new Map() };
  let day = { start: 0, count: 0 };

  function isOverAddressLimit(address) {
    const start = Math.floor(now() / MINUTE_MILLIS);
    if (minute.start !== start) minute = { start, counts: new Map() };
    const count = (minute.counts.get(address) ?? 0) + 1;
    minute.counts.set(address, count);
    return count > perMinute;
  }

  async function searchKakao(query, target, size) {
    const start = Math.floor(now() / DAY_MILLIS);
    if (day.start !== start) day = { start, count: 0 };
    if (day.count >= perDay) throw new UpstreamError(429);
    day.count += 1;

    const url = `${KAKAO_URL}?${new URLSearchParams({ query, target, size: String(size) })}`;
    let response;
    let body;
    try {
      response = await fetchFromKakao(url, {
        headers: { Authorization: `KakaoAK ${readKey()}` },
        signal: AbortSignal.timeout(KAKAO_TIMEOUT_MILLIS),
      });
      if (!response.ok) throw new UpstreamError(response.status);
      body = await response.json();
    } catch (error) {
      // 원래 예외에는 검색어가 든 주소가 있을 수 있어 넘기지 않는다.
      throw error instanceof UpstreamError ? error : new UpstreamError(0);
    }
    if (!Array.isArray(body?.documents)) throw new UpstreamError(0);
    return body.documents;
  }

  async function find({ isbn, title, author, publisher }) {
    let thumbnailUrl = null;
    let contents = null;
    if (isbn) {
      const match = (await searchKakao(isbn, "isbn", 5)).find((document) => hasIsbn(document, isbn));
      if (match) {
        thumbnailUrl = thumbnailOf(match);
        contents = contentsOf(match);
      }
    }
    // 역할 표기가 남은 저자는 어차피 맞지 않으므로 호출을 아낀다.
    if (!thumbnailUrl && title && author && publisher && !/[;:]/.test(author)) {
      const matches = (await searchKakao(title, "title", 50))
        .filter((document) => isSameBook(document, title, author, publisher));
      const match = matches.find(thumbnailOf) ?? matches[0];
      if (match) {
        thumbnailUrl = thumbnailOf(match);
        contents = contents ?? contentsOf(match);
      }
    }
    return { thumbnailUrl, contents };
  }

  function findCached(query) {
    const key = JSON.stringify([query.isbn, query.title, query.author, query.publisher]);
    const cached = cache.get(key);
    if (cached && cached.expiresAt > now()) return Promise.resolve(cached.answer);
    if (running.has(key)) return running.get(key);

    const request = find(query)
      .then((answer) => {
        const ttl = answer.thumbnailUrl ? FOUND_TTL_MILLIS : EMPTY_TTL_MILLIS;
        cache.delete(key);
        cache.set(key, { answer, expiresAt: now() + ttl });
        if (cache.size > CACHE_MAX_ENTRIES) cache.delete(cache.keys().next().value);
        return answer;
      })
      .finally(() => running.delete(key));
    running.set(key, request);
    return request;
  }

  return async function handle(req, res) {
    // 검색어가 요청 주소 로그에 남지 않도록 POST 본문으로만 받는다.
    if (req.method !== "POST") return res.status(405).json({ error: "method_not_allowed" });
    if (!String(req.headers["content-type"] ?? "").startsWith("application/json")) {
      return res.status(415).json({ error: "unsupported_media_type" });
    }
    // 앞의 값은 보낸 쪽이 꾸밀 수 있어 마지막 값을 쓴다.
    const address = String(req.headers["x-forwarded-for"] ?? "").split(",").pop().trim() || req.ip || "unknown";
    if (isOverAddressLimit(address)) return res.status(429).json({ error: "too_many_requests" });
    if ((req.rawBody?.length ?? 0) > BODY_MAX_BYTES) return res.status(413).json({ error: "too_large" });
    const query = readQuery(req.body);
    if (!query) return res.status(400).json({ error: "bad_request" });

    try {
      return res.status(200).json(await findCached(query));
    } catch (error) {
      const status = error instanceof UpstreamError ? error.status : 0;
      logFailure("kakao_failed", status);
      return res.status(status === 429 ? 429 : 502).json({ error: "lookup_failed" });
    }
  };
}

module.exports = { createHandler };
