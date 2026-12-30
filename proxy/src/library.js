import { failure, readText } from './http.js';

const LIBRARY_URL = 'https://www.nl.go.kr/seoji/SearchApi.do';
// 앱이 10초에 끊으므로 그보다 먼저 답한다.
const TIMEOUT_MILLIS = 8000;
const ANSWER_MAX_BYTES = 2 * 1024 * 1024;
const QUERY_MAX_LENGTH = 100;
const PAGE_MAX = 500;
const FIELDS = ['title', 'author', 'isbn'];

// 요청 형식이 아니면 null. 도서관에 넘기는 값은 이 셋뿐이다.
export function readSearch(body) {
  const { field, query, page } = body ?? {};
  if (!FIELDS.includes(field)) return null;
  if (typeof query !== 'string' || !query.trim() || query.length > QUERY_MAX_LENGTH) return null;
  if (!Number.isInteger(page) || page < 1 || page > PAGE_MAX) return null;
  return { field, query, page };
}

export async function searchLibrary({ field, query, page }, { fetch, key }) {
  const url = `${LIBRARY_URL}?${new URLSearchParams({
    cert_key: key, result_style: 'json', page_no: String(page), page_size: '20', [field]: query,
  })}`;
  try {
    const response = await fetch(url, { redirect: 'manual', signal: AbortSignal.timeout(TIMEOUT_MILLIS) });
    // 앱은 5xx만 다시 보낸다.
    if (!response.ok) return failure(response.status >= 500 ? 502 : 424, 'library_failed');
    const text = await readText(response.body, ANSWER_MAX_BYTES);
    if (text === null || text.includes(key)) return failure(424, 'library_failed');
    return new Response(text, {
      status: 200,
      headers: { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' },
    });
  } catch (error) {
    // 예외에는 키가 든 주소가 있을 수 있어 남기지 않는다.
    return failure(error.name === 'TimeoutError' ? 504 : 502, 'library_failed');
  }
}
