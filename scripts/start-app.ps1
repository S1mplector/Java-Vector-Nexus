# -----------------------------------------------------------------------------
#  start-app.ps1 [-Editor]
#
#  Runs the Engine Hub, or the editor, through Gradle. jvn.bat and the installed
#  shortcuts start this script in a hidden window. The window lives as long as the
#  app, so nothing may be left for the user to close. A failed start shows a
#  message box instead.
#
#  Logs: %LOCALAPPDATA%\JVN Engine Hub\Logs\hub-start-*.log and editor-start-*.log,
#  the latest ten of each.
#  Each start has its own file, because an updated Hub starts while the previous
#  one still runs and Windows can refuse to open one log twice.
# -----------------------------------------------------------------------------

param([switch]$Editor)

$ErrorActionPreference = "Stop"
$log = $null
$app = if ($Editor) { "JVN Editor" } else { "JVN Engine Hub" }
$prefix = if ($Editor) { "editor-start" } else { "hub-start" }
$task = if ($Editor) { ":editor:run" } else { ":hub:run" }

function Show-Failure([string]$Message) {
  Add-Type -AssemblyName System.Windows.Forms
  if ($log) { $Message += "`r`n`r`nLog: $log" }
  [System.Windows.Forms.MessageBox]::Show($Message, "$app failed", "OK", "Error") | Out-Null
}

try {
  $root = Split-Path -Parent $PSScriptRoot
  $logs = Join-Path $env:LOCALAPPDATA "JVN Engine Hub\Logs"
  New-Item -ItemType Directory -Force -Path $logs | Out-Null
  Get-ChildItem -LiteralPath $logs -Filter "$prefix-*.log" | Sort-Object LastWriteTime -Descending |
    Select-Object -Skip 9 | Remove-Item -Force -ErrorAction SilentlyContinue
  $log = Join-Path $logs ("{0}-{1:yyyyMMdd-HHmmss}-{2}.log" -f $prefix, (Get-Date), $PID)

  # cmd writes the log, because PowerShell 5.1 treats a redirected warning as an error.
  # The paths are passed as variables, so that characters such as & in them are harmless.
  $env:JVN_HUB_GRADLEW = Join-Path $root "gradlew.bat"
  $env:JVN_HUB_LOG = $log
  $env:JVN_HUB_TASK = $task
  Set-Location -LiteralPath $root
  & cmd.exe /d /c 'call "%JVN_HUB_GRADLEW%" -q --console=plain %JVN_HUB_TASK% >"%JVN_HUB_LOG%" 2>&1'
  $status = $LASTEXITCODE
} catch {
  Show-Failure "$app could not be started: $($_.Exception.Message)"
  exit 1
}
if ($status -ne 0) { Show-Failure "$app stopped with exit code $status." }
exit $status
