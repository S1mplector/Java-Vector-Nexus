# -----------------------------------------------------------------------------
#  start-hub.ps1
#
#  Runs the Engine Hub through Gradle for jvn.bat, which starts this script in a
#  hidden window. The window lives as long as the Hub, so nothing may be left for
#  the user to close. A failed start shows a message box instead.
#
#  Logs: %LOCALAPPDATA%\JVN Engine Hub\Logs\hub-start-*.log, the latest ten.
#  Each start has its own file, because an updated Hub starts while the previous
#  one still runs and Windows can refuse to open one log twice.
# -----------------------------------------------------------------------------

$ErrorActionPreference = "Stop"
$log = $null

function Show-Failure([string]$Message) {
  Add-Type -AssemblyName System.Windows.Forms
  if ($log) { $Message += "`r`n`r`nLog: $log" }
  [System.Windows.Forms.MessageBox]::Show($Message, "JVN Engine Hub failed", "OK", "Error") | Out-Null
}

try {
  $root = Split-Path -Parent $PSScriptRoot
  $logs = Join-Path $env:LOCALAPPDATA "JVN Engine Hub\Logs"
  New-Item -ItemType Directory -Force -Path $logs | Out-Null
  Get-ChildItem -LiteralPath $logs -Filter "hub-start-*.log" | Sort-Object LastWriteTime -Descending |
    Select-Object -Skip 9 | Remove-Item -Force -ErrorAction SilentlyContinue
  $log = Join-Path $logs ("hub-start-{0:yyyyMMdd-HHmmss}-{1}.log" -f (Get-Date), $PID)

  # cmd writes the log, because PowerShell 5.1 treats a redirected warning as an error.
  # The paths are passed as variables, so that characters such as & in them are harmless.
  $env:JVN_HUB_GRADLEW = Join-Path $root "gradlew.bat"
  $env:JVN_HUB_LOG = $log
  Set-Location -LiteralPath $root
  & cmd.exe /d /c 'call "%JVN_HUB_GRADLEW%" -q --console=plain :hub:run >"%JVN_HUB_LOG%" 2>&1'
  $status = $LASTEXITCODE
} catch {
  Show-Failure "The Hub could not be started: $($_.Exception.Message)"
  exit 1
}
if ($status -ne 0) { Show-Failure "The Hub stopped with exit code $status." }
exit $status
