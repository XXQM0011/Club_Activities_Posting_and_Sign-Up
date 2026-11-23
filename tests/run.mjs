#!/usr/bin/env node
// 测试入口：跑全部套件，或按参数挑套件/用例。
//
// 用法：
//   node tests/run.mjs                     跑全部
//   node tests/run.mjs auth activity        只跑名字含 auth / activity 的套件
//   node tests/run.mjs --grep TC-AUTH-01    只跑编号含该串的用例
//   node tests/run.mjs --base http://127.0.0.1:8088   换目标地址
//   node tests/run.mjs --json out.json      额外把结果存成 JSON
//   node tests/run.mjs --stop               首个失败即停
import { parseArgs } from 'node:util';
import { run, saveReport } from './lib/harness.mjs';

const { values, positionals } = parseArgs({
  allowPositionals: true,
  options: {
    base: { type: 'string', default: process.env.API_BASE || 'http://127.0.0.1:8090' },
    grep: { type: 'string' },
    json: { type: 'string' },
    stop: { type: 'boolean', default: false },
    'list-suites': { type: 'boolean', default: false },
  },
});

// 套件清单：文件名前缀即加载顺序。新增套件在下面加一行即可。
const SUITE_FILES = [
  ['auth', './suites/01-auth.test.mjs'],
  ['activity', './suites/02-activity.test.mjs'],
  ['signup', './suites/03-signup.test.mjs'],
  ['checkin', './suites/04-checkin.test.mjs'],
  ['comment', './suites/05-comment.test.mjs'],
  ['club', './suites/06-club.test.mjs'],
  ['user', './suites/07-user.test.mjs'],
  ['notice', './suites/08-notice.test.mjs'],
  ['file', './suites/09-file.test.mjs'],
  ['stat', './suites/10-stat.test.mjs'],
  ['security', './suites/11-security.test.mjs'],
  ['concurrency', './suites/12-concurrency.test.mjs'],
  ['performance', './suites/13-performance.test.mjs'],
];

const wanted = positionals.length ? positionals : null;

if (values['list-suites']) {
  SUITE_FILES.forEach(([name, file]) => console.log(`${name.padEnd(14)} ${file}`));
  process.exit(0);
}

process.env.API_BASE = values.base;

// 预检：后端必须活着，否则所有用例只会刷一堆 fetch failed。
const healthUrl = values.base.replace(/\/+$/, '') + '/api/health';
try {
  const res = await fetch(healthUrl, { signal: AbortSignal.timeout(5000) });
  const body = await res.json();
  if (body?.code !== 200) throw new Error(`health 返回 ${JSON.stringify(body)}`);
  console.log(`目标服务：${values.base}  (status=${body.data?.status}, app=${body.data?.application})`);
} catch (e) {
  console.error(`无法连接后端 ${healthUrl}`);
  console.error(`  ${e.message}`);
  console.error('请先启动后端，例如：');
  console.error('  java -jar backend/target/club-platform.jar --server.port=8090 \\');
  console.error('    "--spring.datasource.url=jdbc:mysql://127.0.0.1:3306/club_platform_test?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"');
  process.exit(1);
}

const targets = wanted
  ? SUITE_FILES.filter(([name]) => wanted.some((w) => name.includes(w.toLowerCase())))
  : SUITE_FILES;

if (targets.length === 0) {
  console.error(`没有匹配的套件：${wanted.join(', ')}`);
  SUITE_FILES.forEach(([n]) => console.error('  ' + n));
  process.exit(1);
}

for (const [, file] of targets) {
  await import(new URL(file, import.meta.url).href);
}

const result = await run({ grep: values.grep, stopOnFail: values.stop });
saveReport(result, values.json);
process.exit(result.failCount > 0 ? 1 : 0);
