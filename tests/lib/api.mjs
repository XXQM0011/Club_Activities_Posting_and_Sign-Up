// HTTP 客户端封装：统一拼 URL、带 token、统一解析 Result<T>、记录耗时。
// 注意：本机沙箱可能禁止 Node spawn 子进程，所以这里只用内置 fetch，不依赖 axios 之类。

export const DEFAULT_BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

export class Api {
  /**
   * @param {string} base 形如 http://127.0.0.1:8090（不带 /api）
   */
  constructor(base = DEFAULT_BASE) {
    this.base = base.replace(/\/+$/, '');
    this.token = null;
    /** 最近一次请求的响应（供用例断言 HTTP 层细节） */
    this.last = null;
  }

  static async of(base, username, password) {
    const api = new Api(base);
    await api.login(username, password);
    return api;
  }

  url(path) {
    if (path.startsWith('http')) return path;
    return this.base + (path.startsWith('/') ? path : '/' + path);
  }

  headers(extra = {}) {
    const h = { Accept: 'application/json', ...extra };
    if (this.token && !h.Authorization) h.Authorization = `Bearer ${this.token}`;
    return h;
  }

  /**
   * 底层请求，永不抛异常（除非网络彻底不通）。
   * @returns {Promise<{status:number, body:any, text:string, headers:Headers, ms:number}>}
   */
  async raw(method, path, { body, headers, token, form } = {}) {
    const t0 = Date.now();
    const h = this.headers(headers);
    if (token !== undefined) {
      if (token === null) delete h.Authorization;
      else h.Authorization = token.startsWith('Bearer ') ? token : `Bearer ${token}`;
    }
    let payload;
    if (form) {
      payload = form; // 交给 fetch 自己设 Content-Type（含 boundary）
    } else if (body !== undefined) {
      h['Content-Type'] = h['Content-Type'] || 'application/json';
      payload = typeof body === 'string' ? body : JSON.stringify(body);
    }
    const res = await fetch(this.url(path), { method, headers: h, body: payload });
    const text = await res.text();
    let parsed = null;
    try {
      parsed = text ? JSON.parse(text) : null;
    } catch {
      parsed = null;
    }
    const out = { status: res.status, body: parsed, text, headers: res.headers, ms: Date.now() - t0 };
    this.last = out;
    return out;
  }

  get(path, opts) {
    return this.raw('GET', path, opts);
  }
  post(path, body, opts) {
    return this.raw('POST', path, { ...opts, body });
  }
  put(path, body, opts) {
    return this.raw('PUT', path, { ...opts, body });
  }
  del(path, opts) {
    return this.raw('DELETE', path, opts);
  }

  /**
   * 请求并强制要求业务成功（code=200），返回 data。
   * 失败时抛出带上下文的错误，方便定位。
   */
  async data(method, path, opts) {
    const r = await this.raw(method, path, opts);
    if (r.body == null) {
      throw new Error(`${method} ${path} 返回非 JSON（HTTP ${r.status}）：${r.text.slice(0, 200)}`);
    }
    if (r.body.code !== 200) {
      throw new Error(
        `${method} ${path} 业务码 ${r.body.code}（${r.body.message || '无消息'}），期望 200`
      );
    }
    return r.body.data;
  }

  /**
   * 请求并断言业务失败，返回 {code, message}，用于负向用例。
   */
  async err(method, path, opts) {
    const r = await this.raw(method, path, opts);
    if (r.body == null) {
      throw new Error(`${method} ${path} 返回非 JSON（HTTP ${r.status}）：${r.text.slice(0, 200)}`);
    }
    if (r.body.code === 200) {
      throw new Error(`${method} ${path} 期望失败，实际成功（data=${JSON.stringify(r.body.data)}）`);
    }
    return { code: r.body.code, message: r.body.message, httpStatus: r.status, raw: r };
  }

  async login(username, password = '123456') {
    const d = await this.data('POST', '/api/auth/login', { body: { username, password }, token: null });
    this.token = d.token;
    this.userId = d.userId;
    this.username = d.username;
    this.roles = d.roles || [];
    this.permissions = d.permissions || [];
    return d;
  }
}

/* ---------------- 业务语义常量（与后端 ResultCode 对齐） ---------------- */

export const CODE = {
  SUCCESS: 200,
  BAD_REQUEST: 400,
  UNAUTHORIZED: 401,
  FORBIDDEN: 403,
  NOT_FOUND: 404,
  METHOD_NOT_ALLOWED: 405,
  CONFLICT: 409,
  ERROR: 500,
  LOGIN_FAILED: 1001,
  ACCOUNT_DISABLED: 1002,
  TOKEN_INVALID: 1003,
  USERNAME_EXISTS: 1004,
  STUDENT_NO_EXISTS: 1005,
  OLD_PASSWORD_ERROR: 1006,
  ACTIVITY_NOT_FOUND: 2001,
  ACTIVITY_STATUS_ERROR: 2002,
  ACTIVITY_FULL: 2003,
  ACTIVITY_SIGNUP_CLOSED: 2004,
  ACTIVITY_ALREADY_SIGNUP: 2005,
  ACTIVITY_NOT_AUDIT_TARGET: 2006,
  ACTIVITY_TIME_CONFLICT: 2007,
  SIGNUP_NOT_FOUND: 3001,
  SIGNUP_STATUS_ERROR: 3002,
  NOT_SIGNUP_USER: 3003,
  NOT_CLUB_LEADER: 3004,
  CHECKIN_CODE_ERROR: 4001,
  CHECKIN_TIME_ERROR: 4002,
  CHECKIN_NOT_SIGNED_UP: 4003,
  CHECKIN_ALREADY: 4004,
  COMMENT_NOT_ALLOWED: 5001,
  COMMENT_ALREADY: 5002,
  CLUB_NOT_FOUND: 6001,
  CATEGORY_IN_USE: 6002,
  FILE_TYPE_ERROR: 7001,
  FILE_EMPTY: 7002,
  FILE_TOO_LARGE: 7003,
};

export const ACTIVITY_STATUS = {
  DRAFT: 0,
  PENDING: 1,
  REJECTED: 2,
  SIGNUP_OPEN: 3,
  ONGOING: 4,
  FINISHED: 5,
  CANCELLED: 6,
  DENIED: 7,
};

export const SIGNUP_STATUS = {
  PENDING: 0,
  APPROVED: 1,
  CANCELLED: 2,
  WAITLIST: 3,
  REJECTED: 4,
};

/** 种子数据里可登录的账号（03_mock.sql 造的 stuNNN 密码未知，不可用） */
export const ACCOUNT = {
  admin: 'admin',
  leader1: 'leader1', // 李明，计算机协会 / 青年志愿者协会 / 创业俱乐部
  leader2: 'leader2', // 王芳，篮球社
  leader3: 'leader3', // 陈晨，摄影协会
  student1: 'student1',
  student2: 'student2',
  student3: 'student3',
  student4: 'student4',
  student5: 'student5',
  student6: 'student6',
};
