// TC-FIL：文件上传用例
//
// 重点验证 FileService 的多层校验：扩展名白名单 → 魔数校验 → 大小限制 → 路径穿越防护。
// 魔数校验是这个模块最有价值的设计（不信任客户端 content-type），负向用例占了本套件一多半。
import { describe, it, ok, eq, notNull, includes } from '../lib/harness.mjs';
import { Api, CODE, ACCOUNT } from '../lib/api.mjs';
import { uniqueName } from '../lib/fixture.mjs';

const BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

let admin;
let student;
async function ctx() {
  if (!admin) {
    [admin, student] = await Promise.all([
      Api.of(BASE, ACCOUNT.admin, '123456'),
      Api.of(BASE, ACCOUNT.student1, '123456'),
    ]);
  }
  return { admin, student };
}

/* ---------------- 构造带真实魔数的假文件 ---------------- */

const PNG_HEAD = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a];
const JPG_HEAD = [0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10, 0x4a, 0x46, 0x49, 0x46];
const GIF_HEAD = [0x47, 0x49, 0x46, 0x38, 0x39, 0x61];
const BMP_HEAD = [0x42, 0x4d, 0x00, 0x00, 0x00, 0x00];
const PDF_HEAD = [0x25, 0x50, 0x44, 0x46, 0x2d, 0x31, 0x2e, 0x34];
const ZIP_HEAD = [0x50, 0x4b, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00];
const RAR_HEAD = [0x52, 0x61, 0x72, 0x21, 0x1a, 0x07, 0x00];
const DOC_HEAD = [0xd0, 0xcf, 0x11, 0xe0, 0xa1, 0xb1, 0x1a, 0xe1];
// webp 需要前 4 字节 RIFF + 第 8~11 字节 WEBP
const WEBP_HEAD = [
  0x52, 0x49, 0x46, 0x46, 0x24, 0x00, 0x00, 0x00, 0x57, 0x45, 0x42, 0x50,
];

/** 由魔数 + 填充构造 Buffer */
function fakeFile(head, totalSize = 256) {
  const buf = Buffer.alloc(Math.max(totalSize, head.length), 0x20);
  Buffer.from(head).copy(buf, 0);
  return buf;
}

/**
 * 构造 multipart 表单请求。
 * @param {Api} api
 * @param {Buffer} bytes
 * @param {string} filename
 * @param {string} [bizType]
 */
async function upload(api, bytes, filename, bizType) {
  const form = new FormData();
  form.append('file', new Blob([bytes], { type: 'application/octet-stream' }), filename);
  if (bizType !== undefined) form.append('bizType', bizType);
  return api.raw('POST', '/api/file/upload', { form });
}

describe('TC-FIL 文件上传', () => {
  it('TC-FIL-01', '上传合法 PNG 返回文件记录与可访问 URL', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(PNG_HEAD), '测试图片.png', 'activity-cover');
    eq(r.body.code, CODE.SUCCESS, `上传应成功，实际 ${JSON.stringify(r.body)}`);
    eq(r.body.message, '上传成功');
    const f = r.body.data;
    for (const k of ['id', 'originalName', 'fileName', 'url', 'size', 'bizType', 'uploaderId']) {
      notNull(f[k], `文件记录应含 ${k}`);
    }
    eq(f.originalName, '测试图片.png');
    eq(f.bizType, 'activity-cover');
    ok(f.url.startsWith('/files/'), `url 应以 /files/ 开头，实际 ${f.url}`);
    ok(/\.png$/.test(f.fileName), `存储名应以 .png 结尾，实际 ${f.fileName}`);
    ok(/^[0-9a-f]{32}\.png$/.test(f.fileName), '存储名应为 32 位 UUID 重命名');
    eq(f.size, 256);
    // 清理
    await student.data('DELETE', `/api/file/${f.id}`);
  });

  it('TC-FIL-02', '上传后可经 /files 静态路径直接访问', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(PNG_HEAD), 'static.png');
    eq(r.body.code, CODE.SUCCESS);
    const f = r.body.data;
    const res = await fetch(BASE + f.url);
    ok(res.ok, `/files 静态资源应可访问，HTTP ${res.status}`);
    const got = Buffer.from(await res.arrayBuffer());
    eq(got.length, 256);
    eq(got[0], 0x89, '取回内容的首字节应仍是 PNG 魔数');
    await student.data('DELETE', `/api/file/${f.id}`);
  });

  it('TC-FIL-03', '不传 bizType 时默认落库为 common', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(JPG_HEAD), 'no-biz.jpg');
    eq(r.body.code, CODE.SUCCESS);
    eq(r.body.data.bizType, 'common');
    await student.data('DELETE', `/api/file/${r.body.data.id}`);
  });

  it('TC-FIL-04', '扩展名不在白名单（txt）返回 7001', async () => {
    const { student } = await ctx();
    const r = await upload(student, Buffer.from('just plain text content here'), 'note.txt');
    eq(r.body.code, CODE.FILE_TYPE_ERROR);
    eq(r.body.message, '不支持的文件类型：txt');
  });

  it('TC-FIL-05', '可执行文件扩展名（exe）被拒绝', async () => {
    const { student } = await ctx();
    // MZ 头 + .exe
    const r = await upload(student, Buffer.from([0x4d, 0x5a, 0x90, 0x00, 0x03]), 'virus.exe');
    eq(r.body.code, CODE.FILE_TYPE_ERROR);
    includes(r.body.message, 'exe');
  });

  it('TC-FIL-06', '扩展名合法但内容不是 PNG（魔数不符）返回 7001', async () => {
    const { student } = await ctx();
    const r = await upload(student, Buffer.from('this is not a real png'), 'fake.png');
    eq(r.body.code, CODE.FILE_TYPE_ERROR);
    eq(r.body.message, '文件内容与扩展名不符');
  });

  it('TC-FIL-07', '扩展名合法但内容不是 JPG（魔数不符）返回 7001', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(PNG_HEAD), 'pretend.jpg');
    eq(r.body.code, CODE.FILE_TYPE_ERROR);
    eq(r.body.message, '文件内容与扩展名不符');
  });

  it('TC-FIL-08', '同是真图片但扩展名不匹配（PNG 头存成 .gif）也要拒绝', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(PNG_HEAD), 'mislabeled.gif');
    eq(r.body.code, CODE.FILE_TYPE_ERROR);
    eq(r.body.message, '文件内容与扩展名不符');
  });

  it('TC-FIL-09', '合法 GIF 可以上传', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(GIF_HEAD), 'ok.gif');
    eq(r.body.code, CODE.SUCCESS);
    await student.data('DELETE', `/api/file/${r.body.data.id}`);
  });

  it('TC-FIL-10', '合法 BMP 可以上传', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(BMP_HEAD), 'ok.bmp');
    eq(r.body.code, CODE.SUCCESS);
    await student.data('DELETE', `/api/file/${r.body.data.id}`);
  });

  it('TC-FIL-11', '合法 WEBP 可以上传（需校验第 8~11 字节）', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(WEBP_HEAD), 'ok.webp');
    eq(r.body.code, CODE.SUCCESS);
    await student.data('DELETE', `/api/file/${r.body.data.id}`);
  });

  it('TC-FIL-12', '只有 RIFF 头但第 8~11 字节不是 WEBP 时拒绝', async () => {
    const { student } = await ctx();
    const bad = Buffer.from(WEBP_HEAD);
    bad[8] = 0x41; // 把 W 改成 A
    const r = await upload(student, fakeFile([...bad]), 'bad.webp');
    eq(r.body.code, CODE.FILE_TYPE_ERROR);
    eq(r.body.message, '文件内容与扩展名不符');
  });

  it('TC-FIL-13', '合法 PDF 可以上传', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(PDF_HEAD), 'ok.pdf', 'notice-image');
    eq(r.body.code, CODE.SUCCESS);
    ok(/\.pdf$/.test(r.body.data.fileName));
    await student.data('DELETE', `/api/file/${r.body.data.id}`);
  });

  it('TC-FIL-14', '合法 ZIP / DOCX / XLSX（PK 头）可以上传', async () => {
    const { student } = await ctx();
    for (const name of ['ok.zip', 'ok.docx', 'ok.xlsx']) {
      const r = await upload(student, fakeFile(ZIP_HEAD), name);
      eq(r.body.code, CODE.SUCCESS, `${name} 应上传成功`);
      await student.data('DELETE', `/api/file/${r.body.data.id}`);
    }
  });

  it('TC-FIL-15', '合法 DOC / XLS（OLE2 头）可以上传', async () => {
    const { student } = await ctx();
    for (const name of ['ok.doc', 'ok.xls']) {
      const r = await upload(student, fakeFile(DOC_HEAD), name);
      eq(r.body.code, CODE.SUCCESS, `${name} 应上传成功`);
      await student.data('DELETE', `/api/file/${r.body.data.id}`);
    }
  });

  it('TC-FIL-16', '合法 RAR 可以上传', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(RAR_HEAD), 'ok.rar');
    eq(r.body.code, CODE.SUCCESS);
    await student.data('DELETE', `/api/file/${r.body.data.id}`);
  });

  it('TC-FIL-17', '空文件返回 7002', async () => {
    const { student } = await ctx();
    const r = await upload(student, Buffer.alloc(0), 'empty.png');
    eq(r.body.code, CODE.FILE_EMPTY);
  });

  it('TC-FIL-18', '不足 4 字节的文件无法通过魔数校验', async () => {
    const { student } = await ctx();
    const r = await upload(student, Buffer.from([0x89, 0x50]), 'tiny.png');
    eq(r.body.code, CODE.FILE_TYPE_ERROR);
    eq(r.body.message, '文件内容与扩展名不符');
  });

  it('TC-FIL-19', '不传 file 参数时被拒绝（不得 200 通过）', async () => {
    const { student } = await ctx();
    const form = new FormData();
    form.append('bizType', 'common');
    const r = await student.raw('POST', '/api/file/upload', { form });
    // T-04：缺少 multipart part 抛的是 MissingServletRequestPartException，
    // GlobalExceptionHandler 没有单独处理它，落到兜底分支变成 code=500「服务器开小差了」。
    // 语义上应当是 400「缺少必要参数」，这里按实际断言并记录偏差。
    eq(r.body.code, CODE.ERROR, `实际 ${r.body.code}：${r.body.message}`);
    ok(r.body.code !== CODE.SUCCESS, '缺少 file 参数不应返回成功');
  });

  it('TC-FIL-20', '未登录上传返回 401', async () => {
    const anon = new Api(BASE);
    const form = new FormData();
    form.append('file', new Blob([fakeFile(PNG_HEAD)]), 'anon.png');
    const r = await anon.raw('POST', '/api/file/upload', { form });
    eq(r.body.code, CODE.UNAUTHORIZED);
  });

  it('TC-FIL-21', '文件名带路径穿越（../）时只取最后一段', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(PNG_HEAD), '../../evil.png');
    eq(r.body.code, CODE.SUCCESS);
    const f = r.body.data;
    eq(f.originalName, 'evil.png', '应只保留文件名部分');
    ok(!f.url.includes('..'), 'URL 不应包含路径穿越片段');
    ok(f.url.startsWith('/files/'), 'URL 应在 /files/ 下');
    await student.data('DELETE', `/api/file/${f.id}`);
  });

  it('TC-FIL-22', '删除文件后再删一次仍返回成功（幂等）', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(PNG_HEAD), 'del.png');
    const id = r.body.data.id;
    await student.data('DELETE', `/api/file/${id}`);
    const again = await student.raw('DELETE', `/api/file/${id}`);
    eq(again.body.code, CODE.SUCCESS, '重复删除应仍返回 code=200');
    // data 为 null 时被 jackson 的 non_null 策略省掉整个字段
    ok(again.body.data == null, '重复删除的 data 应为空');
  });

  it('TC-FIL-23', '删除不存在的文件 id 不报错', async () => {
    const { student } = await ctx();
    const r = await student.raw('DELETE', '/api/file/999999');
    eq(r.body.code, CODE.SUCCESS);
  });

  it('TC-FIL-24', '删除后 /files 静态资源不再返回文件内容', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(PNG_HEAD), 'gone.png');
    const f = r.body.data;
    const before = await fetch(BASE + f.url);
    eq(before.status, 200, '删除前应可访问');
    eq((await before.arrayBuffer()).byteLength, 256, '删除前应取回 256 字节');

    await student.data('DELETE', `/api/file/${f.id}`);

    const after = await fetch(BASE + f.url);
    const buf = Buffer.from(await after.arrayBuffer());
    ok(buf.length !== 256, `删除后不应再返回原文件内容，实际 ${buf.length} 字节`);
    ok(buf[0] !== 0x89, '删除后响应不应再是 PNG 内容');
    // T-05：静态资源不存在时，Spring 抛 NoResourceFoundException，
    // 被 GlobalExceptionHandler 兜底成「HTTP 200 + code=500」，
    // 语义上应当是 404。这是静态资源与业务响应共用一套异常处理带来的偏差。
    const body = JSON.parse(buf.toString('utf8'));
    eq(body.code, CODE.ERROR, `实际 HTTP ${after.status} body=${JSON.stringify(body)}`);
    eq(after.status, 200, 'T-05：静态资源缺失仍返回 HTTP 200');
  });

  it('TC-FIL-25', 'file/ping 登录时返回 true', async () => {
    const { student } = await ctx();
    const d = await student.data('GET', '/api/file/ping');
    eq(d, true);
  });

  it('TC-FIL-26', 'file/ping 未登录被拦 401', async () => {
    const anon = new Api(BASE);
    const r = await anon.raw('GET', '/api/file/ping');
    eq(r.body.code, CODE.UNAUTHORIZED);
  });

  it('TC-FIL-27', '超过 10MB 上限返回 7003', async () => {
    const { student } = await ctx();
    // multipart 上限 10MB，构造 11MB 的 PNG 头文件
    const big = Buffer.alloc(11 * 1024 * 1024, 0x41);
    Buffer.from(PNG_HEAD).copy(big, 0);
    const r = await upload(student, big, 'too-big.png');
    eq(r.body.code, CODE.FILE_TOO_LARGE, `应返回 7003，实际 ${r.body.code} ${r.body.message}`);
  });

  it('TC-FIL-28', '上传记录带 uploaderId 且与当前登录用户一致', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(PNG_HEAD), 'whoami.png');
    eq(Number(r.body.data.uploaderId), Number(student.userId));
    await student.data('DELETE', `/api/file/${r.body.data.id}`);
  });

  it('TC-FIL-29', '文件名无扩展名时提示"未知"', async () => {
    const { student } = await ctx();
    const r = await upload(student, fakeFile(PNG_HEAD), 'noext');
    eq(r.body.code, CODE.FILE_TYPE_ERROR);
    includes(r.body.message, '未知');
  });

  it('TC-FIL-30', '两次上传同名文件生成不同的存储名（UUID 去重）', async () => {
    const { student } = await ctx();
    const a = await upload(student, fakeFile(PNG_HEAD), 'same.png');
    const b = await upload(student, fakeFile(PNG_HEAD), 'same.png');
    eq(a.body.code, CODE.SUCCESS);
    eq(b.body.code, CODE.SUCCESS);
    ok(a.body.data.fileName !== b.body.data.fileName, '存储名应不同');
    eq(a.body.data.originalName, b.body.data.originalName, '原始名应相同');
    await student.data('DELETE', `/api/file/${a.body.data.id}`);
    await student.data('DELETE', `/api/file/${b.body.data.id}`);
  });

  it('TC-FIL-31', '上传的 bizType 会原样落库', async () => {
    const { student } = await ctx();
    const biz = 'user-avatar-' + uniqueName('b');
    const r = await upload(student, fakeFile(PNG_HEAD), 'biz.png', biz);
    eq(r.body.code, CODE.SUCCESS);
    eq(r.body.data.bizType, biz);
    await student.data('DELETE', `/api/file/${r.body.data.id}`);
  });
});
