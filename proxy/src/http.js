export const json = (status, body) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' },
  });

export const failure = (status, error) => json(status, { error });

// content-length는 보낸 쪽이 꾸밀 수 있어 읽으면서 센다. 넘으면 null.
export async function readText(stream, maxBytes) {
  if (!stream) return '';
  const chunks = [];
  let size = 0;
  for await (const chunk of stream) {
    size += chunk.byteLength;
    if (size > maxBytes) return null;
    chunks.push(chunk);
  }
  return new Blob(chunks).text();
}

// IPv6는 한 사람이 /64를 통째로 받으므로 앞 네 마디로 묶는다.
export function addressKey(address) {
  if (!address) return 'unknown';
  if (!address.includes(':')) return address;
  const [head, tail] = address.split('::');
  const groups = head ? head.split(':') : [];
  if (tail !== undefined) {
    const rest = tail ? tail.split(':') : [];
    while (groups.length + rest.length < 8) groups.push('0');
    groups.push(...rest);
  }
  return groups.slice(0, 4).join(':');
}
