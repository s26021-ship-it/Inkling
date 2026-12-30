import test from 'node:test';
import assert from 'node:assert/strict';
import { createHandler } from '../src/handler.js';
import { addressKey } from '../src/http.js';
import { issueSession, isTrusted } from '../src/session.js';

const ISBN = '9788937460449';
const THUMB = 'https://search1.kakaocdn.net/thumb/R120x174.q85/?fname=a';
const KEY = 'library-key';

const book = (overrides = {}) => ({
  title: '데미안', authors: ['헤르만 헤세'], publisher: '민음사', isbn: `8937460440 ${ISBN}`,
  thumbnail: THUMB, contents: '소개', ...overrides,
});

function setup({ answers = () => [book()], status = 200, fail, libraryText = '{"docs":[]}', env = {}, allow = true, daily = true } = {}) {
  const calls = [];
  const limiter = { limit: async () => ({ success: allow }) };
  const handle = createHandler({
    now: () => 0,
    takeDaily: async () => daily,
    fetch: async (url, options) => {
      calls.push({ url: new URL(url), options });
      if (fail) throw fail;
      const isLibrary = String(url).includes('nl.go.kr');
      const text = isLibrary ? libraryText : JSON.stringify({ documents: answers(new URL(url).searchParams.get('target')) });
      return new Response(text, { status });
    },
  });
  const fullEnv = {
    REQUIRE_INTEGRITY: 'false', NL_API_KEY: KEY, KAKAO_REST_KEY: 'kakao-key',
    LIBRARY_LIMIT: limiter, COVER_LIMIT: limiter, SESSION_LIMIT: limiter, ...env,
  };
  async function send(path, body, { method = 'POST', headers = {} } = {}) {
    const response = await handle(
      new Request(`https://proxy.test${path}`, {
        method,
        headers: { 'content-type': 'application/json', ...headers },
        body: method === 'GET' ? undefined : typeof body === 'string' ? body : JSON.stringify(body),
      }),
      fullEnv,
    );
    return { code: response.status, text: await response.text() };
  }
  return { send, calls };
}

const search = { field: 'title', query: '데미안', page: 1 };

test('표지와 소개를 돌려준다', async () => {
  const { send } = setup();
  assert.deepEqual(JSON.parse((await send('/cover', { isbn: ISBN })).text), { thumbnailUrl: THUMB, contents: '소개' });
});

test('ISBN에 표지가 없으면 제목, 저자, 출판사가 맞는 책을 쓴다', async () => {
  const { send } = setup({ answers: (target) => [book(target === 'isbn' ? { thumbnail: '' } : {})] });
  const answer = await send('/cover', { isbn: ISBN, title: '데미안', author: '헤르만 헤세', publisher: '(주)민음사' });
  assert.equal(JSON.parse(answer.text).thumbnailUrl, THUMB);
});

test('같은 표지는 다시 묻지 않는다', async () => {
  const { send, calls } = setup();
  await send('/cover', { isbn: ISBN });
  await send('/cover', { isbn: ISBN });
  assert.equal(calls.length, 1);
});

test('다른 책이면 표지를 쓰지 않는다', async () => {
  for (const query of [
    { title: '데미안', author: '다른 사람', publisher: '민음사' },
    { title: '데미안 (하)', author: '헤르만 헤세', publisher: '민음사' },
    { title: '데미안', author: '헤르만 헤세', publisher: '문예출판사' },
    { title: '데미안', author: '헤르만 헤세' },
    { title: '데미안++', author: '헤르만 헤세', publisher: '민음사' },
  ]) {
    assert.equal(JSON.parse((await setup().send('/cover', query)).text).thumbnailUrl, null);
  }
});

test('허용하지 않은 표지 주소는 버린다', async () => {
  for (const thumbnail of ['http://search1.kakaocdn.net/a', 'https://search1.kakaocdn.net.evil.com/a', '']) {
    const { send } = setup({ answers: () => [book({ thumbnail })] });
    assert.equal(JSON.parse((await send('/cover', { isbn: ISBN })).text).thumbnailUrl, null);
  }
});

test('잘못된 요청은 상위 API를 부르지 않는다', async () => {
  const { send, calls } = setup();
  assert.equal((await send('/other', {})).code, 404);
  assert.equal((await send('/cover', {}, { method: 'GET' })).code, 405);
  assert.equal((await send('/cover', {}, { headers: { 'content-type': 'text/plain' } })).code, 415);
  assert.equal((await send('/cover', 'x'.repeat(5000))).code, 413);
  assert.equal((await send('/cover', 'not json')).code, 400);
  for (const body of [null, {}, { isbn: '123' }, { title: '데미안' }]) assert.equal((await send('/cover', body)).code, 400);
  for (const body of [null, { ...search, field: 'cert_key' }, { ...search, query: ' ' }, { ...search, page: 0 }, { ...search, page: '1' }]) {
    assert.equal((await send('/library', body)).code, 400);
  }
  assert.equal(calls.length, 0);
});

test('도서관에는 정한 값만 보내고 리다이렉트를 따르지 않는다', async () => {
  const { send, calls } = setup();
  const answer = await send('/library', { ...search, page_size: 500 });
  assert.equal(answer.text, '{"docs":[]}');
  assert.equal(calls[0].url.searchParams.get('page_size'), '20');
  assert.equal(calls[0].url.searchParams.get('cert_key'), KEY);
  assert.equal(calls[0].options.redirect, 'manual');
});

test('도서관 실패는 키와 검색어 없이 답한다', async () => {
  const timeout = Object.assign(new Error('t'), { name: 'TimeoutError' });
  for (const [options, code] of [
    [{ status: 500 }, 502], [{ status: 403 }, 424], [{ status: 302 }, 424], [{ fail: new Error(KEY) }, 502],
    [{ fail: timeout }, 504], [{ libraryText: `{"echo":"${KEY}"}` }, 424], [{ daily: false }, 429], [{ allow: false }, 429],
  ]) {
    const answer = await setup(options).send('/library', search);
    assert.equal(answer.code, code);
    assert.ok(!answer.text.includes(KEY) && !answer.text.includes('데미안'));
  }
});

test('카카오 실패와 하루 상한', async () => {
  assert.equal((await setup({ status: 500 }).send('/cover', { isbn: ISBN })).code, 502);
  assert.equal((await setup({ status: 429 }).send('/cover', { isbn: ISBN })).code, 429);
  const limited = setup({ daily: false });
  assert.equal((await limited.send('/cover', { isbn: ISBN })).code, 429);
  assert.equal(limited.calls.length, 0);
});

test('인증을 켜면 유효한 토큰만 통과한다', async () => {
  const env = { REQUIRE_INTEGRITY: 'true', SESSION_SECRET: 's', DEBUG_TOKEN: 'debug' };
  const { send } = setup({ env });
  assert.equal((await send('/library', search)).code, 401);
  const { token } = JSON.parse((await send('/session', { debugToken: 'debug' })).text);
  assert.equal((await send('/library', search, { headers: { authorization: `Bearer ${token}` } })).code, 200);
  const expired = await issueSession('s', () => -7_200_000);
  assert.equal((await send('/library', search, { headers: { authorization: `Bearer ${expired.token}` } })).code, 401);
  const forged = await issueSession('other', () => 0);
  assert.equal((await send('/library', search, { headers: { authorization: `Bearer ${forged.token}` } })).code, 401);
  assert.equal((await send('/session', { debugToken: 'wrong' })).code, 400);
  assert.equal((await send('/session', { integrityToken: 'junk', requestHash: 'h' })).code, 400);
});

test('Play가 확인한 우리 앱만 믿는다', () => {
  const payload = {
    requestDetails: { requestPackageName: 'com.project.inkling', requestHash: 'h', timestampMillis: '0' },
    appIntegrity: { appRecognitionVerdict: 'PLAY_RECOGNIZED' },
    deviceIntegrity: { deviceRecognitionVerdict: ['MEETS_DEVICE_INTEGRITY'] },
  };
  assert.ok(isTrusted(payload, 'h', () => 0));
  assert.ok(!isTrusted(payload, 'x', () => 0));
  assert.ok(!isTrusted(payload, 'h', () => 600_000));
  assert.ok(!isTrusted({ ...payload, appIntegrity: { appRecognitionVerdict: 'UNRECOGNIZED_VERSION' } }, 'h', () => 0));
  assert.ok(!isTrusted({ ...payload, deviceIntegrity: {} }, 'h', () => 0));
});

test('IPv6는 /64로 묶는다', () => {
  assert.equal(addressKey('2001:db8:1:2:3:4:5:6'), '2001:db8:1:2');
  assert.equal(addressKey('2001:db8::1'), '2001:db8:0:0');
  assert.equal(addressKey('1.2.3.4'), '1.2.3.4');
});
