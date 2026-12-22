# ============================================================
# 一键重命名（自动关闭并重开 Trae）：
#   yoyo-mall-backend-main\yoyo-mall-backend-main  ->  weiyou_mall\backend
#
# 由 AI 通过独立进程启动；也可右键“使用 PowerShell 运行”。
# 日志：%TEMP%\weiyou-rename.log
# ============================================================

# 先把自己的工作目录移出待重命名目录，否则本窗口会锁住文件夹
Set-Location $env:SystemRoot

$workerPath = Join-Path $env:TEMP 'weiyou-rename-worker.ps1'
$worker = @'
$ErrorActionPreference = "Continue"
$log = Join-Path $env:TEMP "weiyou-rename.log"
function Log($m) { ("[{0}] {1}" -f (Get-Date -Format "s"), $m) | Out-File -FilePath $log -Append -Encoding UTF8 }
if (Test-Path $log) { Remove-Item $log -Force }
Log "worker started; 25s grace before killing Trae..."
Start-Sleep -Seconds 25

try {
    # 1) 强制关闭所有 Trae 进程（本会话会随之结束，属于预期行为）
    for ($i = 0; $i -lt 10; $i++) {
        $procs = @(Get-Process -Name "Trae CN" -ErrorAction SilentlyContinue)
        if ($procs.Count -eq 0) { break }
        $procs | Stop-Process -Force -ErrorAction SilentlyContinue
        Start-Sleep -Seconds 2
    }
    Log "trae stopped"

    # 2) 释放资源管理器持有的目录句柄（随后自动重启）
    Stop-Process -Name explorer -Force -ErrorAction SilentlyContinue
    Start-Sleep -Seconds 3

    # 3) 重命名（带重试，等待残余句柄释放）
    $inner = "D:\ZhuanZ\desktop\yoyo-mall-backend-main\yoyo-mall-backend-main"
    $outer = "D:\ZhuanZ\desktop\yoyo-mall-backend-main"
    $done = $false
    for ($i = 0; $i -lt 15; $i++) {
        try {
            Rename-Item -LiteralPath $inner -NewName "backend" -ErrorAction Stop
            Rename-Item -LiteralPath $outer -NewName "weiyou_mall" -ErrorAction Stop
            $done = $true
            break
        } catch {
            Log ("rename retry " + $i + ": " + $_.Exception.Message)
            Start-Sleep -Seconds 2
        }
    }
    if (-not $done) { throw "rename failed after retries" }
    Log "directories renamed"
    Start-Process explorer

    # 4) 用新路径重启中间件（backend_* 数据卷已提前复制好；只起中间件，不构建后端镜像）
    $be = "D:\ZhuanZ\desktop\weiyou_mall\backend"
    $lines = & docker compose --project-directory $be -f (Join-Path $be "docker-compose.yml") --profile mq up -d mysql redis-stack elasticsearch rabbitmq 2>&1
    $lines | ForEach-Object { Log ("compose: " + $_) }

    # 5) 以新路径重新打开 Trae
    Start-Process -FilePath "D:\Trae CN\Trae CN.exe" -ArgumentList $be
    Log "ALL DONE"
    Add-Type -AssemblyName PresentationFramework
    [System.Windows.MessageBox]::Show("重命名完成，中间件已重启，Trae 已在新路径打开：`n`nD:\ZhuanZ\desktop\weiyou_mall\backend", "weiyou rename") | Out-Null
} catch {
    Log ("ERROR: " + $_.Exception.Message)
    Start-Process explorer
    Add-Type -AssemblyName PresentationFramework
    [System.Windows.MessageBox]::Show(("重命名失败: " + $_.Exception.Message + "`n日志: " + $log), "weiyou rename") | Out-Null
}
'@

Set-Content -LiteralPath $workerPath -Value $worker -Encoding UTF8
Start-Process powershell.exe -WorkingDirectory $env:SystemRoot -ArgumentList @('-NoProfile','-ExecutionPolicy','Bypass','-WindowStyle','Hidden','-File', $workerPath)
Write-Host "background rename task started"
