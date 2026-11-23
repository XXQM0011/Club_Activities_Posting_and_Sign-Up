// 极简测试框架：零依赖，只用 Node 内置能力。
// 设计要点：Node 在本机沙箱里可能无法 spawn 子进程，所以只能用 fetch，不引第三方库。
import { writeFileSync, mkdirSync } from 'node:fs';
import { dirname } from 'node:path';

export class AssertionError extends Error {
  constructor(message) {
    super(message);
    this.name = 'AssertionError';
  }
}

/* ---------------- 断言 ---------------- */

export function fail(msg) {
  throw new AssertionError(msg);
}

export function ok(cond, msg) {
  if (!cond) throw new AssertionError(msg || '期望为真，实际为假');
}

export function notOk(cond, msg) {
  if (cond) throw new AssertionError(msg || '期望为假，实际为真');
}

export function eq(actual, expected, msg) {
  if (actual !== expected) {
    throw new AssertionError(
      `${msg ? msg + '：' : ''}期望 ${JSON.stringify(expected)}，实际 ${JSON.stringify(actual)}`
    );
  }
}

export function deepEq(actual, expected, msg) {
  const a = JSON.stringify(actual);
  const b = JSON.stringify(expected);
  if (a !== b) throw new AssertionError(`${msg ? msg + '：' : ''}期望 ${b}，实际 ${a}`);
}

export function gte(actual, min, msg) {
  if (!(actual >= min)) {
    throw new AssertionError(`${msg ? msg + '：' : ''}期望 >= ${min}，实际 ${JSON.stringify(actual)}`);
  }
}

export function lte(actual, max, msg) {
  if (!(actual <= max)) {
    throw new AssertionError(`${msg ? msg + '：' : ''}期望 <= ${max}，实际 ${JSON.stringify(actual)}`);
  }
}

export function inRange(actual, min, max, msg) {
  if (!(actual >= min && actual <= max)) {
    throw new AssertionError(
      `${msg ? msg + '：' : ''}期望落在 [${min}, ${max}]，实际 ${JSON.stringify(actual)}`
    );
  }
}

export function includes(haystack, needle, msg) {
  const text = typeof haystack === 'string' ? haystack : JSON.stringify(haystack);
  if (!text.includes(needle)) {
    throw new AssertionError(`${msg ? msg + '：' : ''}期望包含 ${JSON.stringify(needle)}，实际 ${text}`);
  }
}

export function isArray(v, msg) {
  if (!Array.isArray(v)) throw new AssertionError(`${msg ? msg + '：' : ''}期望数组，实际 ${typeof v}`);
}

export function notNull(v, msg) {
  if (v === null || v === undefined) throw new AssertionError(`${msg ? msg + '：' : ''}期望非空，实际为空`);
}

/* ---------------- 套件与用例注册 ---------------- */

const suites = [];
let currentSuite = null;

export function describe(title, fn) {
  currentSuite = { title, cases: [] };
  suites.push(currentSuite);
  fn();
  currentSuite = null;
}

/**
 * 注册一条用例。
 * @param {string} id     用例编号，如 TC-AUTH-01
 * @param {string} title  用例标题
 * @param {() => Promise<void>} fn 用例体
 */
export function it(id, title, fn) {
  if (!currentSuite) throw new Error(`用例 ${id} 必须写在 describe 内`);
  currentSuite.cases.push({ id, title, fn });
}

/* ---------------- 执行 ---------------- */

/**
 * 顺序执行全部用例，返回统计与明细。
 * @param {{stopOnFail?: boolean, grep?: string, log?: (line:string)=>void}} opts
 */
export async function run(opts = {}) {
  const log = opts.log ?? ((line) => process.stdout.write(line + '\n'));
  const results = [];
  const startedAt = Date.now();
  let pass = 0;
  let skip = 0;
  let failCount = 0;

  for (const suite of suites) {
    const cases = opts.grep
      ? suite.cases.filter((c) => c.id.includes(opts.grep) || c.title.includes(opts.grep))
      : suite.cases;
    if (cases.length === 0) continue;

    log(`\n── ${suite.title} (${cases.length} 条) ──`);
    for (const c of cases) {
      const t0 = Date.now();
      try {
        await c.fn();
        const ms = Date.now() - t0;
        pass++;
        results.push({ id: c.id, title: c.title, suite: suite.title, status: 'PASS', ms });
        log(`  [PASS] ${c.id} ${c.title} (${ms}ms)`);
      } catch (e) {
        const ms = Date.now() - t0;
        if (e && e.name === 'SkipError') {
          skip++;
          results.push({ id: c.id, title: c.title, suite: suite.title, status: 'SKIP', ms, error: e.message });
          log(`  [SKIP] ${c.id} ${c.title} —— ${e.message}`);
          continue;
        }
        failCount++;
        const msg = e && e.message ? e.message : String(e);
        results.push({ id: c.id, title: c.title, suite: suite.title, status: 'FAIL', ms, error: msg });
        log(`  [FAIL] ${c.id} ${c.title} (${ms}ms)`);
        log(`         ${msg.split('\n')[0]}`);
        if (opts.stopOnFail) {
          log('\n已启用 stopOnFail，提前结束。');
          return finish(results, pass, failCount, skip, startedAt, log);
        }
      }
    }
  }
  return finish(results, pass, failCount, skip, startedAt, log);
}

export class SkipError extends Error {
  constructor(msg) {
    super(msg);
    this.name = 'SkipError';
  }
}

export function skip(msg) {
  throw new SkipError(msg);
}

function finish(results, pass, failCount, skipCount, startedAt, log) {
  const total = results.length;
  const ms = Date.now() - startedAt;
  const rate = total ? ((pass / (total - skipCount || 1)) * 100).toFixed(1) : '0.0';
  log('');
  log('═'.repeat(64));
  log(`总计 ${total} 条：通过 ${pass}，失败 ${failCount}，跳过 ${skipCount}，通过率 ${rate}%`);
  log(`耗时 ${(ms / 1000).toFixed(2)}s`);
  log('═'.repeat(64));

  if (failCount > 0) {
    log('\n失败用例清单：');
    results
      .filter((r) => r.status === 'FAIL')
      .forEach((r) => log(`  ${r.id}  ${r.title}\n      ${r.error}`));
  }

  return { total, pass, failCount, skipCount, rate, ms, results };
}

/**
 * 把结果写成 JSON，便于并入测试报告。
 */
export function saveReport(result, filePath) {
  if (!filePath) return;
  mkdirSync(dirname(filePath), { recursive: true });
  writeFileSync(filePath, JSON.stringify(result, null, 2), 'utf8');
}
