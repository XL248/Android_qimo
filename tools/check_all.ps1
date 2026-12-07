# 一键自检：重建 assets（可选）+ 题库校验
# 用法：
#   pwsh tools/check_all.ps1                 # 只校验
#   pwsh tools/check_all.ps1 -Rebuild        # 先按源数据重建 assets 再校验
#   pwsh tools/check_all.ps1 -NoAudio        # 音频未就位时跳过音频检查
param(
    [switch]$Rebuild,
    [switch]$NoAudio
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
Set-Location $root

$python = $null
foreach ($cand in @("python", "py", "python3")) {
    $cmd = Get-Command $cand -ErrorAction SilentlyContinue
    if ($cmd) { $python = $cmd.Source; break }
}
if (-not $python) {
    Write-Host "[FATAL] 找不到 python，请先安装 Python 3.10+ 并加入 PATH" -ForegroundColor Red
    exit 2
}

if ($Rebuild) {
    Write-Host "== 重建 assets ==" -ForegroundColor Cyan
    & $python "tools/build_assets.py"
    if ($LASTEXITCODE -ne 0) {
        Write-Host "重建失败，停止。" -ForegroundColor Red
        exit 1
    }
    Write-Host ""
}

Write-Host "== 题库校验 ==" -ForegroundColor Cyan
$vArgs = @("tools/validate_bank.py")
if ($NoAudio) { $vArgs += "--no-audio" }
& $python @vArgs
$code = $LASTEXITCODE

Write-Host ""
if ($code -eq 0) {
    Write-Host "通过。BankReport.ok 应为 true。" -ForegroundColor Green
} else {
    Write-Host "未通过，先修 ERROR。" -ForegroundColor Yellow
}
exit $code