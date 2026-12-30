const encoder = new TextEncoder();
const PACKAGE_NAME = 'com.project.inkling';
const SESSION_SECONDS = 60 * 60;
const INTEGRITY_MAX_AGE_MILLIS = 5 * 60 * 1000;
const GOOGLE_TIMEOUT_MILLIS = 4000;
const TOKEN_URL = 'https://oauth2.googleapis.com/token';
const DECODE_URL = `https://playintegrity.googleapis.com/v1/${PACKAGE_NAME}:decodeIntegrityToken`;

const base64url = (bytes) =>
  btoa(String.fromCharCode(...new Uint8Array(bytes))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const fromBase64 = (text) => Uint8Array.from(atob(text), (c) => c.charCodeAt(0));

async function hmacKey(secret) {
  return crypto.subtle.importKey('raw', encoder.encode(secret), { name: 'HMAC', hash: 'SHA-256' }, false, ['sign', 'verify']);
}

export async function issueSession(secret, now) {
  // sid는 토큰 하나를 여러 주소에서 나눠 쓰는 것을 세기 위한 값이다.
  const payload = `${Math.floor(now() / 1000) + SESSION_SECONDS}.${crypto.randomUUID()}`;
  const signature = await crypto.subtle.sign('HMAC', await hmacKey(secret), encoder.encode(payload));
  return { token: `${payload}.${base64url(signature)}`, expiresInSeconds: SESSION_SECONDS };
}

// 유효하면 sid, 아니면 null.
export async function sessionId(token, secret, now) {
  const [expires, sid, signature] = String(token).split('.');
  if (!secret || !/^[0-9]+$/.test(expires) || !sid || !signature) return null;
  if (Number(expires) * 1000 <= now()) return null;
  let bytes;
  try {
    bytes = fromBase64(signature.replace(/-/g, '+').replace(/_/g, '/'));
  } catch {
    return null;
  }
  const payload = encoder.encode(`${expires}.${sid}`);
  return (await crypto.subtle.verify('HMAC', await hmacKey(secret), bytes, payload)) ? sid : null;
}

// 값의 앞부분이 맞는지 시간으로 알 수 없게 해시끼리 비교한다.
export async function isSameSecret(given, expected) {
  const [a, b] = await Promise.all(
    [given, expected].map((text) => crypto.subtle.digest('SHA-256', encoder.encode(text))),
  );
  const other = new Uint8Array(b);
  return new Uint8Array(a).reduce((difference, byte, index) => difference | (byte ^ other[index]), 0) === 0;
}

// 요청마다 새로 받지 않도록 만료 1분 전까지 다시 쓴다. 값만 두고 진행 중인 요청은 나누지 않는다.
let cachedAccess = null;

async function accessToken(serviceAccount, { fetch, now }) {
  const { client_email: issuer, private_key: pem } = JSON.parse(serviceAccount);
  if (cachedAccess?.account === serviceAccount && now() < cachedAccess.until) return cachedAccess.token;
  const seconds = Math.floor(now() / 1000);
  const part = (value) => base64url(encoder.encode(JSON.stringify(value)));
  const unsigned = `${part({ alg: 'RS256', typ: 'JWT' })}.${part({
    iss: issuer, aud: TOKEN_URL, iat: seconds, exp: seconds + 600,
    scope: 'https://www.googleapis.com/auth/playintegrity',
  })}`;
  const key = await crypto.subtle.importKey(
    'pkcs8', fromBase64(pem.replace(/-----[^-]+-----|\s/g, '')),
    { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['sign'],
  );
  const signature = await crypto.subtle.sign('RSASSA-PKCS1-v1_5', key, encoder.encode(unsigned));
  const response = await fetch(TOKEN_URL, {
    method: 'POST',
    signal: AbortSignal.timeout(GOOGLE_TIMEOUT_MILLIS),
    body: new URLSearchParams({
      grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
      assertion: `${unsigned}.${base64url(signature)}`,
    }),
  });
  if (!response.ok) throw new Error('token request failed');
  const token = (await response.json()).access_token;
  cachedAccess = { account: serviceAccount, token, until: now() + 9 * 60 * 1000 };
  return token;
}

// Play에서 설치한 우리 앱이 정상 기기에서 방금 보낸 것만 통과한다.
export function isTrusted(payload, requestHash, now) {
  const request = payload?.requestDetails;
  return (
    request?.requestPackageName === PACKAGE_NAME &&
    request.requestHash === requestHash &&
    Math.abs(now() - Number(request.timestampMillis)) <= INTEGRITY_MAX_AGE_MILLIS &&
    payload.appIntegrity?.appRecognitionVerdict === 'PLAY_RECOGNIZED' &&
    (payload.deviceIntegrity?.deviceRecognitionVerdict ?? []).includes('MEETS_DEVICE_INTEGRITY')
  );
}

export async function verifyIntegrity(integrityToken, requestHash, serviceAccount, deps) {
  // 제한 시간은 토큰을 받은 뒤부터 센다.
  const authorization = `Bearer ${await accessToken(serviceAccount, deps)}`;
  const response = await deps.fetch(DECODE_URL, {
    method: 'POST',
    signal: AbortSignal.timeout(GOOGLE_TIMEOUT_MILLIS),
    headers: {
      Authorization: authorization,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ integrity_token: integrityToken }),
  });
  // Google 쪽 장애와 한도 초과는 앱을 믿지 않는 것과 다르게 알린다.
  if (response.status >= 500 || response.status === 429) throw new Error('integrity check unavailable');
  if (!response.ok) return false;
  return isTrusted((await response.json()).tokenPayloadExternal, requestHash, deps.now);
}
