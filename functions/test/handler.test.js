const test = require("node:test");
const assert = require("node:assert/strict");
const { createHandler } = require("../lib/handler");

const ISBN = "9788937460449";
const THUMB = "https://search1.kakaocdn.net/thumb/R120x174.q85/?fname=a";

function book(overrides = {}) {
  return { title: "데미안", authors: ["헤르만 헤세"], publisher: "민음사", isbn: `8937460440 ${ISBN}`, thumbnail: THUMB, contents: "소개", ...overrides };
}

function setup({ answers = () => [book()], status = 200, limits, fail } = {}) {
  const calls = [];
  const failures = [];
  let time = 0;
  const handle = createHandler({
    readKey: () => "test-key",
    now: () => time,
    logFailure: (...entry) => failures.push(entry),
    limits,
    fetchFromKakao: async (url) => {
      const params = new URL(url).searchParams;
      calls.push(params.get("target"));
      if (fail) throw new Error(`boom ${url}`);
      return { ok: status === 200, status, json: async () => ({ documents: answers(params.get("target")) }) };
    },
  });
  async function send(body, { method = "POST", headers = {}, rawBytes = 10 } = {}) {
    const res = {
      status(code) { this.code = code; return this; },
      json(value) { this.body = value; return this; },
    };
    await handle(
      { method, body, rawBody: Buffer.alloc(rawBytes), ip: "1.1.1.1", headers: { "content-type": "application/json", ...headers } },
      res,
    );
    return res;
  }
  return { send, calls, failures, advance: (millis) => { time += millis; } };
}

test("ISBN이 맞으면 표지와 소개를 돌려준다", async () => {
  const { send, calls } = setup();
  const res = await send({ isbn: ISBN });
  assert.deepEqual(res.body, { thumbnailUrl: THUMB, contents: "소개" });
  assert.deepEqual(calls, ["isbn"]);
});

test("다른 ISBN의 결과는 쓰지 않는다", async () => {
  const { send } = setup({ answers: () => [book({ isbn: "9788932917245" })] });
  assert.deepEqual((await send({ isbn: ISBN })).body, { thumbnailUrl: null, contents: null });
});

test("ISBN에 표지가 없으면 제목과 저자가 맞는 책을 쓴다", async () => {
  const { send, calls } = setup({ answers: (target) => [book(target === "isbn" ? { thumbnail: "" } : {})] });
  assert.equal((await send({ isbn: ISBN, title: "데미안", author: "헤르만 헤세", publisher: "(주)민음사" })).body.thumbnailUrl, THUMB);
  assert.deepEqual(calls, ["isbn", "title"]);
});

for (const [name, query] of [
  ["저자가 다르면", { title: "데미안", author: "다른 사람", publisher: "민음사" }],
  ["권차가 다르면", { title: "데미안 (하)", author: "헤르만 헤세", publisher: "민음사" }],
  ["출판사가 다르면", { title: "데미안", author: "헤르만 헤세", publisher: "문예출판사" }],
  ["출판사를 모르면", { title: "데미안", author: "헤르만 헤세" }],
  ["기호가 달라 다른 책이면", { title: "데미안++", author: "헤르만 헤세", publisher: "민음사" }],
  ["저자 글에 역할 표기가 남으면", { title: "데미안", author: "저자 : 헤르만 헤세;", publisher: "민음사" }],
]) {
  test(`${name} 표지를 쓰지 않는다`, async () => {
    const { send } = setup();
    assert.equal((await send(query)).body.thumbnailUrl, null);
  });
}

test("허용하지 않은 표지 주소는 버린다", async () => {
  for (const thumbnail of ["http://search1.kakaocdn.net/a", "https://search1.kakaocdn.net.evil.com/a", ""]) {
    const { send } = setup({ answers: () => [book({ thumbnail })] });
    assert.equal((await send({ isbn: ISBN })).body.thumbnailUrl, null);
  }
});

test("잘못된 요청은 카카오를 부르지 않는다", async () => {
  const { send, calls } = setup();
  assert.equal((await send({ isbn: ISBN }, { method: "GET" })).code, 405);
  assert.equal((await send({ isbn: ISBN }, { headers: { "content-type": "text/plain" } })).code, 415);
  assert.equal((await send({ isbn: ISBN }, { rawBytes: 5000 })).code, 413);
  for (const body of [null, {}, { isbn: "123" }, { title: "데미안" }, { isbn: 1 }, { title: "a".repeat(301), author: "b" }]) {
    assert.equal((await send(body)).code, 400);
  }
  assert.deepEqual(calls, []);
});

test("같은 요청은 캐시에서 답하고 시간이 지나면 다시 부른다", async () => {
  const { send, calls, advance } = setup();
  await Promise.all([send({ isbn: ISBN }), send({ isbn: ISBN })]);
  await send({ isbn: ISBN });
  assert.equal(calls.length, 1);
  advance(7 * 60 * 60 * 1000);
  await send({ isbn: ISBN });
  assert.equal(calls.length, 2);
});

test("실패는 캐시하지 않고 검색어 없이 기록한다", async () => {
  for (const options of [{ status: 500 }, { status: 401 }, { fail: true }]) {
    const { send, calls, failures } = setup(options);
    assert.equal((await send({ isbn: ISBN })).code, 502);
    await send({ isbn: ISBN });
    assert.equal(calls.length, 2);
    assert.ok(!JSON.stringify(failures).includes(ISBN));
  }
  assert.equal((await setup({ status: 429 }).send({ isbn: ISBN })).code, 429);
});

test("주소별 호출 제한은 X-Forwarded-For의 마지막 값으로 센다", async () => {
  const { send, advance } = setup({ limits: { perMinute: 2 } });
  const from = (spoofed) => ({ headers: { "x-forwarded-for": `${spoofed}, 2.2.2.2` } });
  await send({ isbn: ISBN }, from("a"));
  await send({ isbn: ISBN }, from("b"));
  assert.equal((await send({ isbn: ISBN }, from("c"))).code, 429);
  advance(60 * 1000);
  assert.equal((await send({ isbn: ISBN }, from("d"))).code, 200);
});

test("하루 카카오 호출 상한을 넘으면 부르지 않는다", async () => {
  const { send, calls } = setup({ limits: { perDay: 1 } });
  await send({ isbn: ISBN });
  assert.equal((await send({ isbn: "9788932917245" })).code, 429);
  assert.equal(calls.length, 1);
});
