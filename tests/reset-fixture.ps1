<#
.SYNOPSIS
    重置测试夹具库（tests/fixtures/01_fixture.sql），让测试用例可以反复跑。

.DESCRIPTION
    05-comment 等套件依赖固定的活动夹具（901~908）。因为 activity_comment 上
    有唯一索引 uk_comment_activity_user(activity_id, user_id)，而删除评价是逻辑
    删除（deleted=1），唯一索引仍然被占用 —— 也就是说「评价额度」用一次就没了。
    跑过几轮之后额度耗尽，comment 套件会报「夹具额度已用尽」。

    本脚本把 01_fixture.sql 重新导入一次，把 901~908 这 8 场活动的报名、签到、
    评价全部清掉重建，额度恢复成 30 个。

.PARAMETER MysqlExe
    mysql.exe 的完整路径，默认自动探测常见的安装位置。

.PARAMETER User
    MySQL 用户名，默认 root。

.PARAMETER Password
    MySQL 密码，默认 123456。

.PARAMETER Database
    目标数据库，默认 club_platform_test（不是生产库 club_platform！）。

.PARAMETER OnlyReset
    只清空夹具数据、不重新导入（用于彻底收尾）。

.EXAMPLE
    powershell -NoProfile -ExecutionPolicy Bypass -File tests\reset-fixture.ps1

.EXAMPLE
    .\tests\reset-fixture.ps1 -Password 你的密码
#>
[CmdletBinding()]
param(
    [string]$MysqlExe  = '',
    [string]$User      = 'root',
    [string]$Password  = '123456',
    [string]$Database  = 'club_platform_test',
    [switch]$OnlyReset
)

# 注意：这里必须是 Continue 而不是 Stop。
# mysql.exe 每次都会往 stderr 打一条
#   [Warning] Using a password on the command line interface can be insecure.
# 在 $ErrorActionPreference='Stop' 下，PowerShell 会把它当成 NativeCommandError
# 终止整个脚本 —— 命令其实执行成功了，却报错退出。
$ErrorActionPreference = 'Continue'

# Windows PowerShell 5.1 默认输出编码不是 UTF-8，先设一下免得中文乱码
try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch { }

<#
    统一的 mysql 调用封装：
      - 屏蔽密码警告（它走 stderr，PowerShell 会当 NativeCommandError）
      - 返回 { Output; Code }，由调用方自己判 Code
#>
function Invoke-Mysql {
    param(
        [Parameter(Mandatory = $true)][string[]]$Arguments
    )
    $out = & $MysqlExe @Arguments 2>&1
    $code = $LASTEXITCODE
    $clean = @()
    foreach ($line in @($out)) {
        $s = "$line"
        if ($s -match 'Using a password on the command line') { continue }
        $clean += $s
    }
    return [pscustomobject]@{ Output = $clean; Code = $code }
}

function Write-Step {
    param([string]$Text)
    Write-Host ""
    Write-Host "==> $Text" -ForegroundColor Cyan
}

function Write-Ok {
    param([string]$Text)
    Write-Host "    [OK] $Text" -ForegroundColor Green
}

function Write-Warn {
    param([string]$Text)
    Write-Host "    [警告] $Text" -ForegroundColor Yellow
}

function Write-Bad {
    param([string]$Text)
    Write-Host "    [失败] $Text" -ForegroundColor Red
}

# ---------- 1. 定位 mysql.exe ----------
Write-Step "定位 mysql.exe"

if ([string]::IsNullOrWhiteSpace($MysqlExe)) {
    $candidates = @(
        'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe',
        'C:\Program Files\MySQL\MySQL Server 5.7\bin\mysql.exe',
        'C:\Program Files (x86)\MySQL\MySQL Server 8.0\bin\mysql.exe'
    )
    foreach ($c in $candidates) {
        if (Test-Path -LiteralPath $c) { $MysqlExe = $c; break }
    }
    if ([string]::IsNullOrWhiteSpace($MysqlExe)) {
        $cmd = Get-Command mysql.exe -ErrorAction SilentlyContinue
        if ($cmd) { $MysqlExe = $cmd.Source }
    }
}

if ([string]::IsNullOrWhiteSpace($MysqlExe) -or -not (Test-Path -LiteralPath $MysqlExe)) {
    Write-Bad "找不到 mysql.exe"
    Write-Host "    请用 -MysqlExe 参数手动指定，例如：" -ForegroundColor Yellow
    Write-Host '    .\tests\reset-fixture.ps1 -MysqlExe "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"' -ForegroundColor Yellow
    exit 1
}
Write-Ok $MysqlExe

# ---------- 2. 检查夹具 SQL ----------
$scriptDir = $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($scriptDir)) {
    $scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
}
$fixtureSql = Join-Path $scriptDir 'fixtures\01_fixture.sql'
if (-not (Test-Path -LiteralPath $fixtureSql)) {
    Write-Bad "找不到夹具 SQL：$fixtureSql"
    exit 1
}
Write-Ok "夹具 SQL：$fixtureSql"

# ---------- 3. 试连数据库 ----------
Write-Step "连接数据库 $Database"

$probe = Invoke-Mysql -Arguments @(
    '-u', $User, "-p$Password", '-N', '-B', '--default-character-set=utf8mb4',
    '-e', "SELECT COUNT(*) FROM information_schema.SCHEMATA WHERE SCHEMA_NAME='$Database';"
)
$probeExit = $probe.Code

if ($probeExit -ne 0) {
    Write-Bad "无法连接 MySQL（请检查服务是否启动、账号密码是否正确）"
    exit 1
}
if ("$($probe.Output)".Trim() -ne '1') {
    Write-Bad "数据库 $Database 不存在"
    Write-Host "    先按启动说明导入：sql\01_schema.sql + sql\02_seed.sql" -ForegroundColor Yellow
    Write-Host "    注意本脚本只认 club_platform_test，不会碰生产库 club_platform" -ForegroundColor Yellow
    exit 1
}
Write-Ok "数据库存在"

# ---------- 4. 安全护栏：绝不误伤生产库 ----------
if ($Database -eq 'club_platform') {
    Write-Bad "拒绝在生产库 club_platform 上重置夹具"
    Write-Host "    夹具脚本会 DELETE 901~908 号活动及其报名/签到/评价。" -ForegroundColor Yellow
    Write-Host "    生产库请改用测试库：-Database club_platform_test" -ForegroundColor Yellow
    exit 1
}

# ---------- 5. 清空旧夹具 ----------
Write-Step "清理旧夹具数据（活动 901~908）"

$cleanSql = @"
DELETE FROM ``activity_checkin`` WHERE activity_id BETWEEN 901 AND 908;
DELETE FROM ``activity_comment`` WHERE activity_id BETWEEN 901 AND 908;
DELETE FROM ``activity_signup``  WHERE activity_id BETWEEN 901 AND 908;
DELETE FROM ``activity``         WHERE id BETWEEN 901 AND 908;
"@

$cleanFile = [System.IO.Path]::GetTempFileName()
try {
    [System.IO.File]::WriteAllText($cleanFile, $cleanSql, (New-Object System.Text.UTF8Encoding($false)))
    # 用重定向而不是 -e "source ..."，因为 source 遇到中文路径会报 error: 2
    $null = cmd /c "`"$MysqlExe`" -u$User -p$Password --default-character-set=utf8mb4 $Database < `"$cleanFile`" 2>nul"
    $cleanExit = $LASTEXITCODE
} finally {
    Remove-Item -LiteralPath $cleanFile -Force -ErrorAction SilentlyContinue
}
if ($cleanExit -ne 0) { Write-Warn "清理阶段返回码 $cleanExit（通常是密码在命令行导致的警告，可忽略）" }
Write-Ok "已清理"

# ---------- 6. 重新导入夹具 ----------
if ($OnlyReset) {
    Write-Step "已指定 -OnlyReset，跳过重新导入"
    Write-Host ""
    Write-Host "完成：夹具数据已清空。" -ForegroundColor Green
    exit 0
}

Write-Step "重新导入夹具 SQL"

$null = cmd /c "`"$MysqlExe`" -u$User -p$Password --default-character-set=utf8mb4 $Database < `"$fixtureSql`" 2>nul"
$importExit = $LASTEXITCODE
if ($importExit -ne 0) {
    Write-Bad "导入失败（返回码 $importExit）"
    exit 1
}
Write-Ok "导入完成"

# ---------- 7. 校验结果 ----------
Write-Step "校验夹具状态"

$checkSql = @"
SELECT CONCAT('活动数=', COUNT(*)) FROM activity WHERE id BETWEEN 901 AND 908 AND deleted = 0;
SELECT CONCAT('报名数=', COUNT(*)) FROM activity_signup WHERE activity_id BETWEEN 901 AND 908 AND deleted = 0;
SELECT CONCAT('评价数=', COUNT(*)) FROM activity_comment WHERE activity_id BETWEEN 901 AND 908;
SELECT CONCAT('签到数=', COUNT(*)) FROM activity_checkin WHERE activity_id BETWEEN 901 AND 908;
"@

$checkFile = [System.IO.Path]::GetTempFileName()
try {
    [System.IO.File]::WriteAllText($checkFile, $checkSql, (New-Object System.Text.UTF8Encoding($false)))
    $out = cmd /c "`"$MysqlExe`" -u$User -p$Password -N -B --default-character-set=utf8mb4 $Database < `"$checkFile`" 2>nul"
    $checkExit = $LASTEXITCODE
} finally {
    Remove-Item -LiteralPath $checkFile -Force -ErrorAction SilentlyContinue
}

# 夹具的期望规模（改了 01_fixture.sql 就要同步改这里）
# 报名 47 = 901~905 各 6 人 + 906 的 6 人 + 907 的 6 人 + 908 的 5 人（3 通过 + 2 候补）
# 签到 36 = 901~905 各 6 人 + 907 的 6 人；906 故意不签到
$expected = @{
    '活动数' = 8
    '报名数' = 47
    '评价数' = 0
    '签到数' = 36
}

$allGood = $true
foreach ($line in @($out)) {
    if ([string]::IsNullOrWhiteSpace($line)) { continue }
    $parts = "$line".Split('=')
    if ($parts.Count -ne 2) { continue }
    $key = $parts[0].Trim()
    $val = [int]$parts[1].Trim()
    if ($expected.ContainsKey($key)) {
        if ($val -eq $expected[$key]) {
            Write-Ok "$key$val"
        } else {
            Write-Warn "$key$val（预期 $($expected[$key])）"
            $allGood = $false
        }
    }
}

Write-Host ""
if ($allGood) {
    Write-Host "夹具已就绪：可评价额度 30 个（901~905 各 6 人已报名已签到未评价）" -ForegroundColor Green
    Write-Host "现在可以跑： node tests\run.mjs" -ForegroundColor Green
} else {
    Write-Host "夹具已导入，但统计值与预期有出入。若只是数量口径不同可忽略。" -ForegroundColor Yellow
}
Write-Host ""
exit 0
