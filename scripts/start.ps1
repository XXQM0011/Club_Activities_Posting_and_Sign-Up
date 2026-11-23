#Requires -Version 5.1
<#
    一键启动脚本 —— 高校社团活动发布与报名平台
    顺序：MySQL 服务 → 后端(8088) → 前端(5273) → 自动打开浏览器

    用法：
        双击根目录的「启动.bat」
        或：powershell -NoProfile -ExecutionPolicy Bypass -File scripts\start.ps1
    参数：
        -Build      强制重新打包后端 jar（改了 Java 代码后用）
        -NoBrowser  不自动打开浏览器
        -NoPause    结束后不停留（供脚本调用）
        -Timeout    等待后端就绪的秒数，默认 120
#>
[CmdletBinding()]
param(
    [switch]$Build,
    [switch]$NoBrowser,
    [switch]$NoPause,
    [int]$Timeout = 120
)

$ErrorActionPreference = 'Continue'
try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch { }
try { $null = & "$env:SystemRoot\System32\chcp.com" 65001 } catch { }

# ================= 路径配置（换机器只改这一段） =================
$Root        = Split-Path -Parent $PSScriptRoot          # scripts\ 的上级 = 项目根
$BackendDir  = Join-Path $Root 'backend'
$FrontendDir = Join-Path $Root 'frontend'
$JarPath     = Join-Path $BackendDir 'target\club-platform.jar'
$JdkHome     = ''                       # 留空则自动探测：JAVA_HOME → 常见安装位置
$MvnExe      = 'mvn.cmd'                # 留 'mvn.cmd' 则从 PATH 找；也可写绝对路径
$MvnSettings = ''                       # 留空则用默认 $HOME\.m2\settings.xml
$ApiPort     = 8088
$WebPort     = 5273
$DbService   = 'MySQL80'
$RedisExe    = ''                       # redis-server.exe 路径；留空则自动探测或跳过
$RedisPort   = 6379
# ================================================================
# 本机私有配置（可选，不入版本库）：在 scripts\local.env.ps1 里覆盖上面任意变量，
# 例如 $JdkHome = 'C:\Program Files\Java\jdk-17'、$MvnExe = 'C:\Maven\bin\mvn.cmd'
$LocalEnv = Join-Path $PSScriptRoot 'local.env.ps1'
if (Test-Path $LocalEnv) { . $LocalEnv }

function Write-Step($msg) { Write-Host "`n[步骤] $msg" -ForegroundColor Cyan }
function Write-Ok($msg)   { Write-Host "  [OK]  $msg" -ForegroundColor Green }
function Write-Warn2($msg){ Write-Host "  [警告] $msg" -ForegroundColor Yellow }
function Write-Err2($msg) { Write-Host "  [错误] $msg" -ForegroundColor Red }
function Write-Info($msg) { Write-Host "         $msg" -ForegroundColor DarkGray }

# 端口是否已监听（TcpClient 比 Get-NetTCPConnection 快且兼容 5.1）
function Test-Port {
    param([int]$Port, [string]$Target = '127.0.0.1')
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $iar = $client.BeginConnect($Target, $Port, $null, $null)
        if (-not $iar.AsyncWaitHandle.WaitOne(400)) { return $false }
        $client.EndConnect($iar)
        return $true
    } catch { return $false } finally { $client.Close() }
}

# 找可用的 JDK 17（若系统默认 java 是 1.8，必须显式指定）
function Resolve-Jdk {
    $auto = @(
        $env:JAVA_HOME,
        'C:\Program Files\Java\jdk-17',
        'C:\Program Files\Java\jdk-21',
        'C:\Program Files\Eclipse Adoptium\jdk-17',
        'C:\Java\jdk-17'
    )
    $candidates = @($JdkHome) + $auto | Where-Object { $_ -and (Test-Path (Join-Path $_ 'bin\java.exe')) }
    foreach ($c in $candidates) {
        $exe = Join-Path $c 'bin\java.exe'
        $ver = & $exe -version 2>&1 | Out-String
        if ($ver -match 'version "(1[7-9]|2[0-9])') { return $c }
    }
    return $null
}

Write-Host ''
Write-Host '=========================================================' -ForegroundColor DarkCyan
Write-Host '   高校社团活动发布与报名平台 · 一键启动' -ForegroundColor White
Write-Host '=========================================================' -ForegroundColor DarkCyan
Write-Info "项目根目录：$Root"

$startedBackend  = $false
$startedFrontend = $false
$webReady        = $false
$apiReady        = $false

# ---------------------------------------------------------------
Write-Step '1/6  检查运行环境'
# ---------------------------------------------------------------
$jdk = Resolve-Jdk
if (-not $jdk) {
    Write-Err2 "没找到 JDK 17，请把 JAVA_HOME 指向 JDK 17，或改脚本顶部的 `$JdkHome"
    Read-Host '按回车退出'; exit 1
}
Write-Ok "JDK 17：$jdk"
# 让子进程也用到 17，而不是系统默认的 1.8
$env:JAVA_HOME = $jdk
$env:Path = (Join-Path $jdk 'bin') + ';' + $env:Path

if (-not (Test-Path $BackendDir))  { Write-Err2 "缺少 backend 目录：$BackendDir"; Read-Host '按回车退出'; exit 1 }
if (-not (Test-Path $FrontendDir)) { Write-Err2 "缺少 frontend 目录：$FrontendDir"; Read-Host '按回车退出'; exit 1 }
Write-Ok 'backend / frontend 目录存在'

$npmCmd = Get-Command npm.cmd -ErrorAction SilentlyContinue
if ($npmCmd) { Write-Ok "npm：$($npmCmd.Source)" }
else {
    $nodeDir = Split-Path -Parent (Get-Command node -ErrorAction SilentlyContinue).Source
    if ($nodeDir -and (Test-Path (Join-Path $nodeDir 'npm.cmd'))) {
        $npmCmd = Get-Item (Join-Path $nodeDir 'npm.cmd'); Write-Ok "npm：$($npmCmd.FullName)"
    } else { Write-Err2 '没找到 npm，请把 Node.js 加进 PATH'; Read-Host '按回车退出'; exit 1 }
}

# Vite 6 要求 Node 18+，版本太低前端会起不来
$nodeExe = Get-Command node -ErrorAction SilentlyContinue
if ($nodeExe) {
    $nodeVer = (& $nodeExe.Source -v 2>&1) -replace '^v', ''
    $major = [int]($nodeVer -split '\.')[0]
    if ($major -lt 18) {
        Write-Err2 "Node.js 版本太低：v$nodeVer（Vite 6 需要 18 以上）"
        Read-Host '按回车退出'; exit 1
    }
    Write-Ok "Node.js：v$nodeVer"
}

# ---------------------------------------------------------------
Write-Step '2/6  确认 MySQL 与 Redis'
# ---------------------------------------------------------------
$svc = Get-Service -Name $DbService -ErrorAction SilentlyContinue
if (-not $svc) {
    Write-Warn2 "没找到服务 $DbService，跳过（如果数据库在别处，忽略这条）"
} elseif ($svc.Status -eq 'Running') {
    Write-Ok "$DbService 正在运行"
} else {
    Write-Warn2 "$DbService 未启动，尝试启动……"
    try {
        Start-Service -Name $DbService -ErrorAction Stop
        Start-Sleep -Seconds 2
        Write-Ok 'MySQL 已启动'
    } catch {
        Write-Err2 "启动失败（可能需要管理员权限）。请右键以管理员身份运行：net start $DbService"
        Write-Info '数据库没起来后端一定连不上，先解决它再继续'
        Read-Host '按回车退出'; exit 1
    }
}

# --- Redis（可选加速层，不启动也能用） ---
if (Test-Port $RedisPort) {
    Write-Ok "Redis 已在运行（端口 $RedisPort）—— 缓存加速已启用"
} else {
    $redisCandidate = $RedisExe
    if ([string]::IsNullOrWhiteSpace($redisCandidate)) {
        foreach ($c in @(
            'C:\Redis\redis-server.exe',
            'C:\Program Files\Redis\redis-server.exe',
            (Join-Path $Root 'tools\redis\redis-server.exe')
        )) {
            if ($c -and (Test-Path $c)) { $redisCandidate = $c; break }
        }
        if ([string]::IsNullOrWhiteSpace($redisCandidate)) {
            $cmd = Get-Command 'redis-server.exe' -ErrorAction SilentlyContinue
            if ($cmd) { $redisCandidate = $cmd.Source }
        }
    }
    if ($redisCandidate -and (Test-Path $redisCandidate)) {
        Write-Info "Redis 未运行，尝试启动：$redisCandidate"
        try {
            Start-Process -FilePath $redisCandidate -WorkingDirectory (Split-Path -Parent $redisCandidate) -WindowStyle Hidden
            Start-Sleep -Seconds 2
            if (Test-Port $RedisPort) { Write-Ok 'Redis 已启动 —— 缓存加速已启用' }
            else { Write-Warn2 'Redis 启动后端口仍未监听，后端将以纯数据库模式运行' }
        } catch {
            Write-Warn2 "启动 Redis 失败：$($_.Exception.Message)"
        }
    } else {
        Write-Warn2 '未找到 redis-server.exe，跳过 Redis（系统会自动降级为纯数据库模式，功能不受影响）'
        Write-Info '想启用缓存：装好 Redis 后在 scripts\local.env.ps1 里写  = ''C:\Redis\redis-server.exe'''
    }
}

# ---------------------------------------------------------------
Write-Step '3/6  启动后端（Spring Boot，端口 8088）'
# ---------------------------------------------------------------
if (Test-Port $ApiPort) {
    Write-Ok "端口 $ApiPort 已在监听 —— 后端已经跑着了，跳过启动"
    $apiReady = $true
} else {
    if ($Build -or -not (Test-Path $JarPath)) {
        if (Test-Path $JarPath) { Write-Info "用了 -Build，重新打包……" } else { Write-Info '没找到 jar，先打包（首次约 20~60 秒）……' }
        if ($MvnExe -eq 'mvn.cmd') { $resolved = (Get-Command mvn.cmd -ErrorAction SilentlyContinue); if (-not $resolved) { Write-Err2 '没找到 Maven，请把 mvn 加进 PATH，或改脚本顶部的 $MvnExe'; Read-Host '按回车退出'; exit 1 }; $MvnExe = $resolved.Source } elseif (-not (Test-Path $MvnExe)) { Write-Err2 "没找到 Maven：$MvnExe"; Read-Host '按回车退出'; exit 1 }
        $mvnArgs = @('-B', 'clean', 'package', '-DskipTests')
        if ($MvnSettings -and (Test-Path $MvnSettings)) { $mvnArgs = @('-B', '-s', $MvnSettings) + $mvnArgs[1..($mvnArgs.Count-1)] }
        Push-Location $BackendDir
        & $MvnExe @mvnArgs
        $code = $LASTEXITCODE
        Pop-Location
        if ($code -ne 0 -or -not (Test-Path $JarPath)) {
            Write-Err2 "打包失败（退出码 $code），上面有具体报错"
            Read-Host '按回车退出'; exit 1
        }
        Write-Ok "打包完成：$([math]::Round((Get-Item $JarPath).Length / 1MB, 1)) MB"
    } else {
        # jar 自身的修改时间是 Maven 固定值（1980），不能用；改用 target\classes 作构建时间
        $classesDir = Join-Path $BackendDir 'target\classes'
        $builtAt = $null
        if (Test-Path $classesDir) {
            $builtAt = (Get-ChildItem $classesDir -Recurse -File | Sort-Object LastWriteTime -Descending |
                        Select-Object -First 1).LastWriteTime
        }
        if ($builtAt) {
            Write-Ok "使用已有 jar（构建于 $($builtAt.ToString('yyyy-MM-dd HH:mm'))）"
            $newestSrc = Get-ChildItem (Join-Path $BackendDir 'src') -Recurse -File -Include *.java,*.yml,*.xml -ErrorAction SilentlyContinue |
                         Sort-Object LastWriteTime -Descending | Select-Object -First 1
            if ($newestSrc -and $newestSrc.LastWriteTime -gt $builtAt) {
                Write-Warn2 "源码比 jar 新（$($newestSrc.Name) 改于 $($newestSrc.LastWriteTime.ToString('HH:mm'))）"
                Write-Info '改了后端代码要重新打包：双击「启动.bat -Build」，或在命令行运行 启动.bat -Build'
            }
        } else {
            Write-Ok '使用已有 jar'
        }
    }

    # 交给 _run_backend.bat：纯 ASCII，避免中文批处理的编码坑；
    # 工作目录由 Start-Process 指定，PATH 里已注入 JDK 17
    Start-Process -FilePath (Join-Path $PSScriptRoot '_run_backend.bat') `
                  -WorkingDirectory $BackendDir | Out-Null
    $startedBackend = $true
    Write-Ok "已在新窗口启动后端（标题 Backend :$ApiPort），日志看那个窗口"
}

# ---------------------------------------------------------------
Write-Step '4/6  启动前端（Vite，端口 5273）'
# ---------------------------------------------------------------
if (Test-Port $WebPort) {
    Write-Ok "端口 $WebPort 已在监听 —— 前端已经跑着了，跳过启动"
    $webReady = $true
} else {
    if (-not (Test-Path (Join-Path $FrontendDir 'node_modules'))) {
        Write-Info '首次运行，需要装依赖（可能 1~3 分钟）……'
        Push-Location $FrontendDir
        & $npmCmd.Source 'install'
        $code = $LASTEXITCODE
        Pop-Location
        if ($code -ne 0) { Write-Err2 "npm install 失败（退出码 $code）"; Read-Host '按回车退出'; exit 1 }
        Write-Ok '依赖安装完成'
    } else {
        Write-Ok '依赖已存在（node_modules）'
    }

    # 同上，走 _run_frontend.bat
    Start-Process -FilePath (Join-Path $PSScriptRoot '_run_frontend.bat') `
                  -WorkingDirectory $FrontendDir | Out-Null
    $startedFrontend = $true
    Write-Ok "已在新窗口启动前端（标题 Frontend :$WebPort），日志看那个窗口"
}

# ---------------------------------------------------------------
Write-Step "5/6  等待服务就绪（最多 $Timeout 秒）"
# ---------------------------------------------------------------
$healthUrl = "http://127.0.0.1:$ApiPort/api/health"
$deadline  = (Get-Date).AddSeconds($Timeout)

if (-not $apiReady) {
    Write-Info "等待后端 $healthUrl ……"
    while ((Get-Date) -lt $deadline) {
        try {
            $r = Invoke-WebRequest -Uri $healthUrl -UseBasicParsing -TimeoutSec 3 -ErrorAction Stop
            if ($r.StatusCode -eq 200) { $apiReady = $true; break }
        } catch { Start-Sleep -Milliseconds 900 }
    }
}
if ($apiReady) { Write-Ok "后端就绪：$healthUrl" }
else {
    Write-Err2 "等了 $Timeout 秒后端还没起来 —— 去看 Backend 窗口里的报错"
    Write-Info '常见原因：MySQL 没连上 / 8088 被占用 / jar 打包不完整'
}

# 用一次真实登录顺带验证数据库连通性（health 不查库，登录才真正过 Hikari）
if ($apiReady) {
    try {
        $body = '{"username":"admin","password":"123456"}'
        $login = Invoke-RestMethod -Uri "http://127.0.0.1:$ApiPort/api/auth/login" -Method Post `
                                    -Body $body -ContentType 'application/json; charset=utf-8' -TimeoutSec 10 -ErrorAction Stop
        if ($login -and $login.data -and $login.data.token) {
            Write-Ok '数据库连接正常（admin 登录已拿到 token）'
        } else {
            Write-Warn2 '登录接口返回异常，数据库可能有问题（见启动说明.md 的 Q4~Q6）'
        }
    } catch {
        Write-Warn2 "登录验证失败：$($_.Exception.Message)"
        Write-Info '可能是库没导入（Unknown database）或密码不对，见 启动说明.md Q5/Q6'
    }
}

if (-not $webReady) {
    $webDeadline = (Get-Date).AddSeconds([Math]::Min(60, $Timeout))
    Write-Info "等待前端 http://127.0.0.1:$WebPort ……"
    while ((Get-Date) -lt $webDeadline) {
        if (Test-Port $WebPort) { $webReady = $true; break }
        Start-Sleep -Milliseconds 700
    }
}
if ($webReady) { Write-Ok "前端就绪：http://127.0.0.1:$WebPort" }
else { Write-Warn2 "前端还没起（Vite 首次编译较慢，稍等一下手动刷新页面）" }

# ---------------------------------------------------------------
Write-Step '6/6  打开浏览器'
# ---------------------------------------------------------------
$url = "http://127.0.0.1:$WebPort"
if ($NoBrowser) {
    Write-Info "已指定 -NoBrowser，请手动打开 $url"
} else {
    # 无论就绪与否都打开浏览器：Vite 有时只是首次预构建慢几秒，
    # 页面先出来、编译完刷新一下就能用，比让用户干等强
    Start-Process $url | Out-Null
    if ($webReady) {
        Write-Ok "已用默认浏览器打开 $url"
    } else {
        Write-Warn2 "已打开浏览器，但前端可能还没编译完 —— 页面空白就等几秒按 F5"
    }
}

# ---------------------------------------------------------------
Write-Host ''
Write-Host '=========================================================' -ForegroundColor DarkCyan
Write-Host '   启动完成' -ForegroundColor White
Write-Host '=========================================================' -ForegroundColor DarkCyan
Write-Host ("   Web 管理端 : http://127.0.0.1:{0}" -f $WebPort)      -ForegroundColor Gray
Write-Host ("   后端接口   : http://127.0.0.1:{0}/api" -f $ApiPort)  -ForegroundColor Gray
Write-Host ("   健康检查   : http://127.0.0.1:{0}/api/health" -f $ApiPort) -ForegroundColor Gray
Write-Host ''
Write-Host '   默认账号（密码均为 123456）：' -ForegroundColor Gray
Write-Host '     admin     管理员 · 系统管理员' -ForegroundColor Gray
Write-Host '     leader1   社团负责人 · 李明' -ForegroundColor Gray
Write-Host '     student1  学生 · 赵一鸣' -ForegroundColor Gray
Write-Host ''
Write-Host '   停止服务：关掉 Backend / Frontend 两个窗口，或双击「停止.bat」' -ForegroundColor Yellow
Write-Host '=========================================================' -ForegroundColor DarkCyan

if (-not $NoPause) {
    Write-Host ''
    Read-Host '按回车关闭本窗口（两个服务窗口保持运行）'
}
