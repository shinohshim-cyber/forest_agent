#Requires -Version 7.2
[CmdletBinding()]
param(
  [switch]$Start,
  [ValidateRange(1024, 65535)][int]$Port = 5173,
  [ValidateRange(0, 1800)][int]$DurationSeconds = 0,
  [ValidateRange(5, 60)][int]$StartupTimeoutSeconds = 30
)

$ErrorActionPreference = 'Stop'
if (-not $Start) {
  [ordered]@{ status = 'NOT_STARTED'; mode = 'FRONTEND_ONLY_OFFLINE'; port = $Port;
    reason = 'EXPLICIT_START_REQUIRED'; backendStarted = $false; monitoringStarted = $false;
    environmentFileLoaded = $false; httpRequests = 0 } | ConvertTo-Json
  return
}

$workspacePath = Split-Path -Parent $PSScriptRoot
$ownedProcess = $null
$stdoutCapture = $null
$stderrCapture = $null
$client = $null
$exitCode = 1
$sessionId = [Guid]::NewGuid().ToString()
$report = [ordered]@{
  status = 'STOPPED'; stage = 'VALIDATING'; mode = 'FRONTEND_ONLY_OFFLINE'; port = $Port; pid = $null
  backendStarted = $false; monitoringStarted = $false; environmentFileLoaded = $false
  httpRequests = 0; sessionMatched = $false; rootHttp = $null; boundaryHttp = $null
  boundaryCode = $null; shutdownReason = $null; stopped = $null; portReleased = $null
}

function Test-PortAvailable {
  $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $Port)
  try {
    $listener.Server.ExclusiveAddressUse = $true
    $listener.Start()
    return $true
  } catch [Net.Sockets.SocketException] {
    if ($_.Exception.SocketErrorCode -eq [Net.Sockets.SocketError]::AddressAlreadyInUse) { return $false }
    throw
  } finally { $listener.Stop() }
}

try {
  $vitePath = Join-Path $workspacePath 'frontend/node_modules/vite/bin/vite.js'
  if (-not (Test-Path -LiteralPath $vitePath -PathType Leaf)) { throw 'EXISTING_RUNTIME_REQUIRED' }
  $nodePath = (Get-Command node -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
  if (-not (Test-PortAvailable)) { throw 'PORT_ALREADY_IN_USE' }
  $info = [Diagnostics.ProcessStartInfo]::new()
  $info.FileName = $nodePath
  $info.WorkingDirectory = $workspacePath
  $info.UseShellExecute = $false
  $info.CreateNoWindow = $true
  $info.RedirectStandardOutput = $true
  $info.RedirectStandardError = $true
  $info.Environment.Clear()
  foreach ($name in @('SystemRoot', 'SystemDrive', 'WINDIR', 'PATH', 'PATHEXT', 'TEMP', 'TMP',
      'USERPROFILE', 'APPDATA', 'LOCALAPPDATA', 'PROGRAMDATA', 'COMSPEC', 'OS',
      'PROCESSOR_ARCHITECTURE', 'NUMBER_OF_PROCESSORS')) {
    $value = [Environment]::GetEnvironmentVariable($name, 'Process')
    if ($null -ne $value) { $info.Environment[$name] = $value }
  }
  $info.Environment['FOREST_DEMO_SESSION_ID'] = $sessionId
  $info.Environment['FOREST_MONITOR_ENABLED'] = 'false'
  $info.Environment['FOREST_MONITOR_PROPOSALS_ENABLED'] = 'false'
  $info.Environment['FOREST_REPLAN_DEMO_ENABLED'] = 'false'
  foreach ($argument in @($vitePath, 'frontend', '--config', 'frontend/vite.rehearsal.config.ts',
      '--host', '127.0.0.1', '--port', [string]$Port, '--strictPort')) { $info.ArgumentList.Add($argument) }
  $ownedProcess = [Diagnostics.Process]::new()
  $ownedProcess.StartInfo = $info
  $report.stage = 'STARTING'
  if (-not $ownedProcess.Start()) { throw 'CHILD_START_FAILED' }
  $report.pid = $ownedProcess.Id
  $report.stage = 'WAITING_FOR_READY'
  $stdoutCapture = $ownedProcess.StandardOutput.ReadToEndAsync()
  $stderrCapture = $ownedProcess.StandardError.ReadToEndAsync()
  $handler = [Net.Http.HttpClientHandler]::new()
  $handler.UseProxy = $false
  $handler.AllowAutoRedirect = $false
  $client = [Net.Http.HttpClient]::new($handler)
  $client.Timeout = [TimeSpan]::FromSeconds(2)
  $baseUrl = "http://127.0.0.1:$Port"
  $watch = [Diagnostics.Stopwatch]::StartNew()
  while (-not $report.sessionMatched -and $watch.Elapsed.TotalSeconds -lt $StartupTimeoutSeconds) {
    if ($ownedProcess.HasExited) { throw 'CHILD_EXITED' }
    $reply = $null
    try {
      $report.httpRequests++
      $reply = $client.GetAsync("$baseUrl/__demo/status").GetAwaiter().GetResult()
      if ($reply.IsSuccessStatusCode) {
        $status = $reply.Content.ReadAsStringAsync().GetAwaiter().GetResult() | ConvertFrom-Json
        if ($status.sessionId -cne $sessionId -or $status.mode -cne 'FRONTEND_ONLY_OFFLINE' -or
            $status.backendForwarding -ne $false -or $status.monitoringRuntime -cne 'NOT_STARTED') {
          throw 'SESSION_MISMATCH'
        }
        $report.sessionMatched = $true
      }
    } catch [Net.Http.HttpRequestException] {
      # The owned listener may not be ready yet. Never print raw requests or child logs.
    } catch [Threading.Tasks.TaskCanceledException] {
      # Bounded readiness poll only; no application request retries.
    } finally { if ($null -ne $reply) { $reply.Dispose() } }
    if (-not $report.sessionMatched) { Start-Sleep -Milliseconds 200 }
  }
  if (-not $report.sessionMatched) { throw 'STARTUP_TIMEOUT' }
  foreach ($path in @('/', '/api/health')) {
    $report.httpRequests++
    $reply = $client.GetAsync($baseUrl + $path).GetAwaiter().GetResult()
    try {
      if ($path -eq '/') {
        $report.rootHttp = [int]$reply.StatusCode
        if ($report.rootHttp -ne 200) { throw 'ROOT_NOT_READY' }
      } else {
        $report.boundaryHttp = [int]$reply.StatusCode
        $body = $reply.Content.ReadAsStringAsync().GetAwaiter().GetResult() | ConvertFrom-Json
        $report.boundaryCode = $body.code
        if ($report.boundaryHttp -ne 503 -or $body.code -cne 'OFFLINE_REHEARSAL') { throw 'BOUNDARY_NOT_READY' }
      }
    } finally { $reply.Dispose() }
  }
  Write-Host "오프라인 화면 준비 완료: $baseUrl (소유 PID $($ownedProcess.Id))"
  $report.stage = 'READY'
  Write-Host 'DB·API·LLM·지도·자동 모니터링을 시작하지 않습니다.'
  if ($DurationSeconds -gt 0) {
    $watch.Restart()
    while ($watch.Elapsed.TotalSeconds -lt $DurationSeconds) {
      if ($ownedProcess.HasExited) { throw 'CHILD_EXITED' }
      Start-Sleep -Milliseconds 200
    }
    $report.shutdownReason = 'DURATION_ELAPSED'
  } else {
    [void](Read-Host '종료하려면 이 콘솔에서 Enter를 누르세요')
    $report.shutdownReason = 'ENTER'
  }
  if ($ownedProcess.HasExited) { throw 'CHILD_EXITED' }
  $report.status = 'VERIFIED'
} catch {
  $codes = @('EXISTING_RUNTIME_REQUIRED', 'PORT_ALREADY_IN_USE', 'CHILD_START_FAILED', 'CHILD_EXITED',
    'SESSION_MISMATCH', 'STARTUP_TIMEOUT', 'ROOT_NOT_READY', 'BOUNDARY_NOT_READY')
  $report.failureCode = if ($_.Exception.Message -cin $codes) { $_.Exception.Message } else { 'REHEARSAL_FAILED' }
  $report.errorClass = $_.Exception.GetType().Name
  $cause = $_.Exception
  while ($null -ne $cause.InnerException) { $cause = $cause.InnerException }
  $report.causeClass = $cause.GetType().Name
  if ($cause -is [Net.Sockets.SocketException]) { $report.socketError = [string]$cause.SocketErrorCode }
  if ($cause -is [ComponentModel.Win32Exception]) { $report.nativeErrorCode = $cause.NativeErrorCode }
} finally {
  if ($null -ne $client) { $client.Dispose() }
  if ($null -ne $ownedProcess -and $null -ne $report.pid) {
    try {
      if (-not $ownedProcess.HasExited) { $ownedProcess.Kill($true) }
      $report.stopped = $ownedProcess.WaitForExit(10000)
      if ($report.stopped) {
        # Drain but never display or persist child output.
        foreach ($capture in @($stdoutCapture, $stderrCapture)) {
          if ($null -ne $capture) { [void]$capture.GetAwaiter().GetResult() }
        }
      }
      $report.portReleased = Test-PortAvailable
    } catch { $report.status = 'CLEANUP_UNCONFIRMED' }
    if (-not $report.stopped -or -not $report.portReleased) { $report.status = 'CLEANUP_UNCONFIRMED' }
    $ownedProcess.StartInfo.Environment.Clear()
    if ($report.stopped) { $ownedProcess.Dispose() }
  }
  if ($report.status -eq 'VERIFIED') { $report.stage = 'COMPLETE' }
  $report | ConvertTo-Json -Depth 4
  if ($report.status -eq 'VERIFIED') { $exitCode = 0 }
}
exit $exitCode
