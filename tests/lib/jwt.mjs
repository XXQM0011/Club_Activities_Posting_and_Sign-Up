// 自己实现最小 JWT 工具，用于构造「过期」「签名被篡改」的 token。
// 不引第三方库；密钥取自 application.yml 的 club.jwt.secret。
// 注意：实测后端签发的是 HS384（不是 HS256），jjwt 的 signWith(key) 按密钥长度自动选算法。
import { createHmac } from 'node:crypto';

const DEFAULT_SECRET = 'club-platform-jwt-secret-key-2026-please-change-in-production';
const ALG = 'HS384';

const b64url = (buf) =>
  Buffer.from(buf).toString('base64').replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');

function sign(input, secret) {
  return b64url(createHmac('sha384', secret).update(input).digest());
}

/**
 * 生成一个 token。
 * @param {{userId?:number, username?:string, roles?:string[], perms?:string[], expOffsetSec?:number, secret?:string}} o
 */
export function makeToken(o = {}) {
  const {
    userId = 1,
    username = 'admin',
    roles = ['ADMIN'],
    perms = [],
    expOffsetSec = 3600,
    secret = DEFAULT_SECRET,
  } = o;
  const now = Math.floor(Date.now() / 1000);
  const header = b64url(JSON.stringify({ alg: ALG, typ: 'JWT' }));
  const payload = b64url(
    JSON.stringify({
      sub: String(userId),
      username,
      roles,
      perms,
      iat: now,
      exp: now + expOffsetSec,
    })
  );
  const body = `${header}.${payload}`;
  return `${body}.${sign(body, secret)}`;
}

/** 已过期 1 小时的 token */
export function expiredToken(userId = 1, username = 'admin') {
  return makeToken({ userId, username, expOffsetSec: -3600 });
}

/** 签名末段被改坏的 token（结构合法、验签失败） */
export function tamperedToken(token) {
  const parts = token.split('.');
  const sig = parts[2];
  // 翻转最后一个字符，保证长度不变但内容不同
  const last = sig.slice(-1);
  const swapped = last === 'A' ? 'B' : 'A';
  parts[2] = sig.slice(0, -1) + swapped;
  return parts.join('.');
}

/** 用错误密钥签发的 token（等同伪造） */
export function forgedToken(userId = 1, username = 'admin') {
  return makeToken({ userId, username, secret: 'some-other-secret-key-that-is-long-enough-123456' });
}
