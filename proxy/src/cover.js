import { hasIsbn, isSameBook, thumbnailOf, contentsOf } from './match.js';

const KAKAO_URL = 'https://dapi.kakao.com/v3/search/book';
const KAKAO_TIMEOUT_MILLIS = 5000;

export class UpstreamError extends Error {
  constructor(status) {
    super('upstream request failed');
    this.status = status;
  }
}

export async function findCover({ isbn, title, author, publisher }, { fetch, key, takeDaily }) {
  async function searchKakao(query, target, size) {
    if (!(await takeDaily())) throw new UpstreamError(429);
    const url = `${KAKAO_URL}?${new URLSearchParams({ query, target, size: String(size) })}`;
    let body;
    try {
      const response = await fetch(url, {
        headers: { Authorization: `KakaoAK ${key}` },
        redirect: 'manual',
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

  let thumbnailUrl = null;
  let contents = null;
  if (isbn) {
    const match = (await searchKakao(isbn, 'isbn', 5)).find((document) => hasIsbn(document, isbn));
    if (match) {
      thumbnailUrl = thumbnailOf(match);
      contents = contentsOf(match);
    }
  }
  // 역할 표기가 남은 저자는 어차피 맞지 않으므로 호출을 아낀다.
  if (!thumbnailUrl && title && author && publisher && !/[;:]/.test(author)) {
    const matches = (await searchKakao(title, 'title', 50))
      .filter((document) => isSameBook(document, title, author, publisher));
    const match = matches.find(thumbnailOf) ?? matches[0];
    if (match) {
      thumbnailUrl = thumbnailOf(match);
      contents = contents ?? contentsOf(match);
    }
  }
  return { thumbnailUrl, contents };
}
