<#
.SYNOPSIS
    一键切换二维码签到的扫码途径（图片上传识别 / 摄像头扫码 / 两者都开）。

.DESCRIPTION
    二维码签到支持两种扫码途径，两者代码都保留，按需切换：

      image  - 学生从相册选择 / 上传二维码图片，由后端 ZXing 解码
               （小程序默认，无需摄像头权限，兼容性最好）
      camera - 学生调用摄像头实时扫码
               （小程序 wx.scanCode / 网页 BarcodeDetector）
      both   - 两种入口都显示，由学生自己选

    实现方式：往 backend/config/application.yml 写入 club.checkin.qr-scan-mode。
    Spring Boot 启动时会优先读取 jar 同级 config 目录下的 application.yml，
    覆盖 jar 内打包的默认值，因此切换只需重启后端，不需要重新打包。

    不带 -Restart 时只改配置并提示；带 -Restart 时自动重启后端使其生效。

.PARAMETER Mode
    image | camera | both

.PARAMETER Restart
    切换后重启后端（约 10~20 秒），立即生效。

.PARAMETER Status
    只查看当前生效的途径，不修改任何文件。

.EXAMPLE
    .\switch-qr-scan.ps1 -Mode camera -Restart

.EXAMPLE
    .\switch-qr-scan.ps1 -Mode image

.EXAMPLE
    .\switch-qr-scan.ps1 -Status
#>
[CmdletBinding()]
param(
    [ValidateSet('image', 'camera', 'both')]
    [string]$Mode,

    [switch]$Restart,

    [switch]$Status
)

$ErrorActionPreference = 'Stop'

# ---------------- 路径 ----------------
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$ProjectRoot = Split-Path -Parent $ScriptDir
$BackendDir = Join-Path $ProjectRoot 'backend'
# 外部覆盖配置：Spring Boot 会优先加载 jar 同级 config 目录下的 application.yml
$ExternalDir = Join-Path $BackendDir 'config'
$ExternalFile = Join-Path $ExternalDir 'application.yml'
# jar 内默认值（仅用于展示"未覆盖时"的默认）
$SourceFile = Join-Path $BackendDir 'src\main\resources\application.yml'
$JarPath = Join-Path $BackendDir 'target\club-platform.jar'
$JavaHome = ''   # 留空则用 JAVA_HOME，再退回 PATH 上的 java
$BackendPort = 8088

function Write-Step($msg) { Write-Host "==> $msg" -ForegroundColor Cyan }
function Write-Ok($msg) { Write-Host "[OK] $msg" -ForegroundColor Green }
function Write-Warn2($msg) { Write-Host "[!] $msg" -ForegroundColor Yellow }

function Get-ModeDesc($m) {
    switch ($m) {
        'image' { return '图片上传识别（学生从相册选图，后端解码）' }
        'camera' { return '摄像头扫码（小程序 wx.scanCode / 网页 BarcodeDetector）' }
        'both' { return '两种入口都提供，学生自选' }
        default { return '未知' }
    }
}

# ---------------- 读取当前生效的配置 ----------------
function Get-CurrentMode {
    if (Test-Path $ExternalFile) {
        $lines = Get-Content -Path $ExternalFile -Encoding UTF8
        $inCheckin = $false
        foreach ($line in $lines) {
            if ($line -match '^\s{2}checkin:\s*$') { $inCheckin = $true; continue }
            if ($inCheckin) {
                if ($line -match '^\s{4}qr-scan-mode:\s*(\S+)') { return $Matches[1].Trim('"', "'") }
                if ($line -match '^\s{0,2}\S') { break }
            }
        }
    }
    # 没有外部覆盖时，回落到 jar 内默认值
    if (Test-Path $SourceFile) {
        $lines = Get-Content -Path $SourceFile -Encoding UTF8
        $inCheckin = $false
        foreach ($line in $lines) {
            if ($line -match '^\s{2}checkin:\s*$') { $inCheckin = $true; continue }
            if ($inCheckin) {
                if ($line -match '^\s{4}qr-scan-mode:\s*(\S+)') { return $Matches[1].Trim('"', "'") }
                if ($line -match '^\s{0,2}\S') { break }
            }
        }
    }
    return 'image'
}

$current = Get-CurrentMode
$sourceKind = if (Test-Path $ExternalFile) { 'backend/config/application.yml（外部覆盖）' } else { 'jar 内默认值' }

# ---------------- 查看状态 ----------------
if ($Status -or -not $Mode) {
    Write-Host ''
    Write-Host '二维码签到扫码途径' -ForegroundColor White
    Write-Host '------------------'
    Write-Host ("当前：{0}  -  {1}" -f $current, (Get-ModeDesc $current)) -ForegroundColor Green
    Write-Host ("来源：{0}" -f $sourceKind) -ForegroundColor DarkGray
    Write-Host ''
    Write-Host '切换用法：' -ForegroundColor Gray
    Write-Host '  switch-qr-scan.ps1 -Mode image|camera|both [-Restart]' -ForegroundColor Gray
    Write-Host '  加 -Restart 会自动重启后端使其立即生效。' -ForegroundColor Gray
    Write-Host '  也可以双击根目录的「切换签到扫码方式.bat」。' -ForegroundColor Gray
    Write-Host ''
    exit 0
}

# ---------------- 写入外部覆盖配置 ----------------
if ($Mode -ne $current -or -not (Test-Path $ExternalFile)) {
    Write-Step "将 qr-scan-mode 从 $current 改为 $Mode"

    if (-not (Test-Path $ExternalDir)) {
        New-Item -ItemType Directory -Path $ExternalDir -Force | Out-Null
    }

    $content = @(
        '# 二维码签到扫码途径（由 scripts\switch-qr-scan.ps1 或根目录「切换签到扫码方式.bat」生成）',
        '# 该文件位于 jar 同级 config 目录，Spring Boot 会优先加载它，覆盖 jar 内的默认值。',
        '# 删除本文件即回到 jar 内默认值（image）。',
        'club:',
        '  checkin:',
        "    qr-scan-mode: $Mode",
        ''
    )

    # 必须 UTF-8 无 BOM，且用 LF 换行（YAML 对 CRLF 兼容，但保持与仓库内其它 yml 一致）
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    $text = ($content -join "`n")
    [System.IO.File]::WriteAllText($ExternalFile, $text, $utf8NoBom)

    $after = Get-CurrentMode
    if ($after -ne $Mode) {
        Write-Host "[ERROR] 写入后读回是 $after，期望 $Mode，请检查文件：$ExternalFile" -ForegroundColor Red
        exit 1
    }
    Write-Ok "配置已写入：$ExternalFile"
} else {
    Write-Ok "配置已经是 $Mode，无需修改。"
}

if (-not $Restart) {
    Write-Host ''
    Write-Warn2 '配置文件已改，但后端仍在用旧值。执行以下任一操作使其生效：'
    Write-Host '    - 重新运行本脚本并加 -Restart' -ForegroundColor Gray
    Write-Host '    - 或双击 停止.bat 再 启动.bat' -ForegroundColor Gray
    Write-Host ''
    exit 0
}

# ---------------- 停掉旧后端 ----------------
Write-Step '停止旧的后端进程'
$conn = Get-NetTCPConnection -LocalPort $BackendPort -State Listen -ErrorAction SilentlyContinue
if ($conn) {
    $procIds = $conn | Select-Object -ExpandProperty OwningProcess -Unique
    foreach ($procId in $procIds) {
        try {
            Stop-Process -Id $procId -Force -ErrorAction Stop
            Write-Ok "已停止进程 $procId"
        } catch {
            Write-Warn2 "停止进程 $procId 失败：$($_.Exception.Message)"
        }
    }
    Start-Sleep -Seconds 2
} else {
    Write-Ok "端口 $BackendPort 上没有进程在监听"
}

# ---------------- 启动后端 ----------------
if (-not (Test-Path $JarPath)) {
    Write-Host "[ERROR] 找不到 jar：$JarPath" -ForegroundColor Red
    Write-Host '        请先运行根目录的 启动.bat 完成首次构建。' -ForegroundColor Gray
    exit 1
}

Write-Step '启动后端'
if ($JavaHome -and (Test-Path (Join-Path $JavaHome 'bin\java.exe'))) {
    $javaExe = Join-Path $JavaHome 'bin\java.exe'
} elseif ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    $javaExe = Join-Path $env:JAVA_HOME 'bin\java.exe'
} else {
    $cmdJava = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($cmdJava) { $javaExe = $cmdJava.Source } else { $javaExe = '' }
}
if (-not $javaExe -or -not (Test-Path $javaExe)) {
    Write-Host "[ERROR] 找不到 JDK：$javaExe" -ForegroundColor Red
    exit 1
}

Start-Process -FilePath $javaExe `
    -ArgumentList '-jar', 'target\club-platform.jar' `
    -WorkingDirectory $BackendDir `
    -WindowStyle Hidden

# ---------------- 等待健康检查 ----------------
Write-Step '等待后端就绪'
$ready = $false
for ($i = 1; $i -le 60; $i++) {
    Start-Sleep -Milliseconds 800
    try {
        $resp = Invoke-RestMethod -Uri "http://127.0.0.1:$BackendPort/api/health" -TimeoutSec 2
        if ($resp.code -eq 200) { $ready = $true; break }
    } catch {
        # 还没起来，继续等
    }
}

if (-not $ready) {
    Write-Host '[ERROR] 后端 60 秒内未就绪，请检查后端启动日志。' -ForegroundColor Red
    exit 1
}

Write-Ok "后端已就绪：http://127.0.0.1:$BackendPort/api/health"
Write-Host ''
Write-Ok ("二维码签到途径已切换为：{0}（{1}）" -f $Mode, (Get-ModeDesc $Mode))
Write-Host '    小程序端：重新编译后生效（签到页自动读取新配置）' -ForegroundColor Gray
Write-Host '    网页端：刷新页面后生效' -ForegroundColor Gray
Write-Host ''
