const logger = require("firebase-functions/logger");
const { defineSecret } = require("firebase-functions/params");
const { onRequest } = require("firebase-functions/v2/https");
const { createHandler } = require("./lib/handler");

const kakaoRestKey = defineSecret("KAKAO_REST_KEY");

// 캐시와 호출 수를 메모리에 두므로 인스턴스는 하나만 띄운다.
exports.bookCover = onRequest(
  {
    region: "asia-northeast3",
    secrets: [kakaoRestKey],
    maxInstances: 1,
    timeoutSeconds: 15,
    // 본문 크기 검사 전에 프레임워크가 본문을 읽으므로 동시 처리 수를 줄이고 메모리를 둔다.
    memory: "512MiB",
    concurrency: 20,
  },
  createHandler({
    readKey: () => kakaoRestKey.value(),
    fetchFromKakao: (url, options) => fetch(url, options),
    now: () => Date.now(),
    logFailure: (kind, status) => logger.warn(kind, { status }),
  }),
);
