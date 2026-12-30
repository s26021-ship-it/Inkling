import { DurableObject } from 'cloudflare:workers';
import { createHandler } from './handler.js';

// 하루(UTC) 호출 수. Worker의 메모리는 유지되지 않아 여기에 센다.
export class DailyCounter extends DurableObject {
  async take(limit) {
    const today = Math.floor(Date.now() / 86_400_000);
    const saved = await this.ctx.storage.get('count');
    const count = saved?.day === today ? saved.count : 0;
    if (count >= limit) return false;
    await this.ctx.storage.put('count', { day: today, count: count + 1 });
    return true;
  }
}

const handle = createHandler({
  fetch: (url, options) => fetch(url, options),
  now: () => Date.now(),
  takeDaily: (env, name, limit) => env.COUNTER.get(env.COUNTER.idFromName(name)).take(limit),
});

export default { fetch: handle };
