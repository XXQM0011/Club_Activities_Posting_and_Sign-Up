#Requires -Version 5.1
<#
    停止脚本 —— 只结束本项目启动的后端 / 前端进程，不影响其它 java、node
    匹配依据：命令行里带 club-platform.jar（后端）或本项目路径下的 vite（前端）
#>
[CmdletBinding()]
param(
    [switch]$NoPause,
    [switch]$IncludeRedis          # 一并停止 Redis（默认不动 Redis，可能被别的项目共用）
)

$ErrorActionPreference = 'Continue'
try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch { }
try { $null = & "$env:SystemRoot\System32\chcp.com" 65001 } catch { }

$Root      = Split-Path -Parent $PSScriptRoot
$JarName   = 'club-platform.jar'
$FrontPath = $Root -replace '\\', '\\'     # 正则转义，用于匹配前端进程的工作路径

Write-Host ''
Write-Host '=========================================================' -ForegroundColor DarkCyan
Write-Host '   高校社团活动发布与报名平台 · 停止服务' -ForegroundColor White
Write-Host '=========================================================' -ForegroundColor DarkCyan

$killed = 0

# 后端：java.exe 跑 club-platform.jar；以及包着它的 cmd 窗口（title Backend）
$backendTargets = Get-CimInstance Win32_Process -ErrorAction SilentlyContinue |
    Where-Object {
        $_.CommandLine -and (
            ($_.Name -eq 'java.exe' -and $_.CommandLine -match [regex]::Escape($JarName)) -or
            ($_.Name -eq 'cmd.exe'  -and $_.CommandLine -match [regex]::Escape($JarName))
        )
    }

# 前端：node.exe 跑 vite；以及包着它的 cmd 窗口
$frontendTargets = Get-CimInstance Win32_Process -ErrorAction SilentlyContinue |
    Where-Object {
        $_.CommandLine -and (
            ($_.Name -eq 'node.exe' -and $_.CommandLine -match 'vite' -and $_.CommandLine -match $FrontPath) -or
            ($_.Name -eq 'cmd.exe'  -and $_.CommandLine -match 'npm(.cmd)?"\s+run\s+dev' -and $_.CommandLine -match $FrontPath)
        )
    }

foreach ($p in @($backendTargets) + @($frontendTargets)) {
    if (-not $p) { continue }
    $label = if ($p.CommandLine -match [regex]::Escape($JarName)) { '后端' } else { '前端' }
    try {
        Stop-Process -Id $p.ProcessId -Force -ErrorAction Stop
        Write-Host ("  [已停止] {0}  {1} (PID {2})" -f $label, $p.Name, $p.ProcessId) -ForegroundColor Green
        $killed++
    } catch {
        Write-Host ("  [跳过]   PID {0}：{1}" -f $p.ProcessId, $_.Exception.Message) -ForegroundColor Yellow
    }
}

Start-Sleep -Milliseconds 800

if ($killed -eq 0) {
    Write-Host '  没有找到正在运行的服务进程（可能本来就没启动）' -ForegroundColor Yellow
} else {
    Write-Host "  共停止 $killed 个进程" -ForegroundColor Green
}

if ($IncludeRedis) {
    $redis = Get-Process -Name 'redis-server' -ErrorAction SilentlyContinue
    if ($redis) {
        foreach ($r in @($redis)) {
            try {
                Stop-Process -Id $r.Id -Force -ErrorAction Stop
                Write-Host ("  [已停止] Redis  (PID {0})" -f $r.Id) -ForegroundColor Green
            } catch {
                Write-Host ("  [跳过]   Redis PID {0}：{1}" -f $r.Id, $_.Exception.Message) -ForegroundColor Yellow
            }
        }
    } else {
        Write-Host '  Redis 未在运行，无需停止' -ForegroundColor DarkGray
    }
}

foreach ($port in 8088, 5273) {
    $busy = $false
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $iar = $client.BeginConnect('127.0.0.1', $port, $null, $null)
        if ($iar.AsyncWaitHandle.WaitOne(400)) { $client.EndConnect($iar); $busy = $true }
    } catch { } finally { $client.Close() }
    if ($busy) { Write-Host "  [警告] 端口 $port 仍在监听，可能有别的程序占用" -ForegroundColor Yellow }
    else { Write-Host "  端口 $port 已释放" -ForegroundColor DarkGray }
}

Write-Host '=========================================================' -ForegroundColor DarkCyan
if (-not $NoPause) { Write-Host ''; Read-Host '按回车关闭本窗口' }
