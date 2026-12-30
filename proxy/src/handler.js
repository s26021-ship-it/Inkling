import { addressKey, failure, json, readText } from './http.js';
import { readQuery } from './match.js';
import { findCover, UpstreamError } from './cover.js';
import { readSearch, searchLibrary } from './library.js';
import { isSameSecret, issueSession, sessionId, verifyIntegrity } from './session.js';

const BODY_MAX_BYTES = 4096;
// 인증 토큰은 길어 따로 둔다.
const SESSION_BODY_MAX_BYTES = 16 * 1024;
// 카카오는 일간 쿼터 30,000건의 절반, 도서관은 공식 한도를 몰라 낮게 둔다.
export const DAILY_LIMITS = { kakao: 15000, library: 10000 };

const INTEGRITY_TOKEN = /^[A-Za-z0-9_.=+/-]{100,}$/;

const ROUTES = {
  '/session': { limiter: 'SESSION_LIMIT', maxBytes: SESSION_BODY_MAX_BYTES, run: session },
  '/library': { limiter: 'LIBRARY_LIMIT', maxBytes: BODY_MAX_BYTES, run: library, isProtected: true },
  '/cover': { limiter: 'COVER_LIMIT', maxBytes: BODY_MAX_BYTES, run: cover, isProtected: true },
};

const FOUND_TTL_MILLIS = 6 * 60 * 60 * 1000;
const EMPTY_TTL_MILLIS = 10 * 60 * 1000;
const CACHE_MAX_ENTRIES = 500;

export function createHandler({ fetch, now, takeDaily }) {
  // Worker 인스턴스마다 따로이고 언제든 비지만, 같은 책을 되풀이해 묻는 호출은 줄인다.
  const covers = new Map();

  return async function handle(request, env) {
    const route = ROUTES[new URL(request.url).pathname];
    if (!route) return failure(404, 'not_found');
    // 검색어가 요청 주소 로그에 남지 않도록 POST 본문으로만 받는다.
    if (request.method !== 'POST') return failure(405, 'method_not_allowed');
    if (!(request.headers.get('content-type') ?? '').startsWith('application/json')) {
      return failure(415, 'unsupported_media_type');
    }
    try {
      const address = addressKey(request.headers.get('cf-connecting-ip'));
      if (!(await env[route.limiter].limit({ key: address })).success) {
        return failure(429, 'too_many_requests');
      }
      if (route.isProtected && env.REQUIRE_INTEGRITY !== 'false') {
        const token = (request.headers.get('authorization') ?? '').replace(/^Bearer /, '');
        const sid = await sessionId(token, env.SESSION_SECRET, now);
        if (!sid) return failure(401, 'unauthorized');
        if (!(await env[route.limiter].limit({ key: sid })).success) return failure(429, 'too_many_requests');
      }
      const text = await readText(request.body, route.maxBytes);
      if (text === null) return failure(413, 'too_large');
      let body;
      try {
        body = JSON.parse(text);
      } catch {
        return failure(400, 'bad_request');
      }
      return await route.run(body, env, { fetch, now, covers, takeDaily: (name) => takeDaily(env, name, DAILY_LIMITS[name]) });
    } catch (error) {
      // 처리하지 못한 오류도 내용을 남기지 않는다. 세지 못하면 상위 API를 부르지 않는다.
      return failure(error instanceof UpstreamError && error.status === 429 ? 429 : 502, 'lookup_failed');
    }
  };
}

async function session(body, env, { fetch, now }) {
  const { integrityToken, requestHash, debugToken } = body ?? {};
  if (!env.SESSION_SECRET) return failure(503, 'not_configured');
  // debug 빌드는 Play에서 설치한 앱이 아니라 따로 정한 값으로 통과한다.
  if (typeof debugToken === 'string' && env.DEBUG_TOKEN && (await isSameSecret(debugToken, env.DEBUG_TOKEN))) {
    return json(200, await issueSession(env.SESSION_SECRET, now));
  }
  if (typeof integrityToken !== 'string' || typeof requestHash !== 'string') return failure(400, 'bad_request');
  // Google 할당량을 쓰기 전에 형식이 아닌 값을 거른다.
  if (!INTEGRITY_TOKEN.test(integrityToken) || requestHash.length > 500) return failure(400, 'bad_request');
  if (!env.GOOGLE_SERVICE_ACCOUNT) return failure(503, 'not_configured');
  const trusted = await verifyIntegrity(integrityToken, requestHash, env.GOOGLE_SERVICE_ACCOUNT, { fetch, now });
  return trusted ? json(200, await issueSession(env.SESSION_SECRET, now)) : failure(403, 'untrusted');
}

async function library(body, env, { fetch, takeDaily }) {
  const search = readSearch(body);
  if (!search) return failure(400, 'bad_request');
  if (!(await takeDaily('library'))) return failure(429, 'too_many_requests');
  return searchLibrary(search, { fetch, key: env.NL_API_KEY });
}

async function cover(body, env, { fetch, now, covers, takeDaily }) {
  const query = readQuery(body);
  if (!query) return failure(400, 'bad_request');
  const key = JSON.stringify([query.isbn, query.title, query.author, query.publisher]);
  const cached = covers.get(key);
  if (cached && cached.expiresAt > now()) return json(200, cached.answer);
  const answer = await findCover(query, { fetch, key: env.KAKAO_REST_KEY, takeDaily: () => takeDaily('kakao') });
  const ttl = answer.thumbnailUrl ? FOUND_TTL_MILLIS : EMPTY_TTL_MILLIS;
  covers.delete(key);
  covers.set(key, { answer, expiresAt: now() + ttl });
  if (covers.size > CACHE_MAX_ENTRIES) covers.delete(covers.keys().next().value);
  return json(200, answer);
}
