#Requires -Version 7.2
[CmdletBinding()]
param(
  [switch]$Verify,
  [ValidateRange(1024, 65535)][int]$SpringPort = 18081,
  [ValidateRange(1024, 65535)][int]$AiPort = 18083,
  [ValidateRange(10, 60)][int]$StartupTimeoutSeconds = 60
)

$ErrorActionPreference = 'Stop'
if (-not $Verify) {
  [ordered]@{ status = 'NOT_EXECUTED'; reason = 'EXPLICIT_VERIFY_REQUIRED'; tokensGenerated = $false;
    servicesStarted = 0; httpRequests = 0; monitoringEnabled = $false } | ConvertTo-Json
  return
}

$workspacePath = Split-Path -Parent $PSScriptRoot
$report = [ordered]@{
  startedAt = [DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).ToString('o')
  status = 'STOPPED'; stage = 'VALIDATING'; tokensGenerated = $false; sharedChildToken = $false
  monitoringEnabled = $false; databaseAccess = $false; supplierCalls = 0; llmCalls = 0
  environmentFileLoaded = $false; requests = @(); services = @(); cleanup = @()
}
$ownedServices = [Collections.Generic.List[object]]::new()
$parentEnvironment = [Environment]::GetEnvironmentVariables('Process')
$protectedFiles = @{}
$sharedToken = $null
$client = $null
$exitCode = 1

function Get-ListeningPorts {
  # Failure is fatal; do not mistake a permission error for an unused port.
  return @(Get-NetTCPConnection -State Listen -ErrorAction Stop)
}

function Test-LocalPort([int]$Port) {
  $socket = [Net.Sockets.TcpClient]::new()
  try { return $socket.ConnectAsync('127.0.0.1', $Port).Wait(150) -and $socket.Connected }
  catch { return $false }
  finally { $socket.Dispose() }
}

function New-ChildEnvironment([bool]$Ai) {
  $result = [Collections.Generic.Dictionary[string, string]]::new([StringComparer]::OrdinalIgnoreCase)
  $names = @('SystemRoot', 'SystemDrive', 'WINDIR', 'PATH', 'PATHEXT', 'TEMP', 'TMP',
    'USERPROFILE', 'APPDATA', 'LOCALAPPDATA', 'PROGRAMDATA', 'OS', 'PROCESSOR_ARCHITECTURE',
    'NUMBER_OF_PROCESSORS', 'COMSPEC', 'JAVA_HOME')
  if ($Ai) {
    # Preserve an explicitly configured provider/model, without invoking it or reading .env.
    $names += @('LLM_PROVIDER', 'GROQ_API_KEY', 'GROQ_MODEL', 'OLLAMA_BASE_URL', 'OLLAMA_MODEL')
  }
  foreach ($name in $names) {
    $value = [Environment]::GetEnvironmentVariable($name, 'Process')
    if ($null -ne $value) { $result[$name] = $value }
  }
  $result['INTERNAL_API_TOKEN'] = $sharedToken
  $result['FOREST_MONITOR_ENABLED'] = 'false'
  $result['FOREST_MONITOR_PROPOSALS_ENABLED'] = 'false'
  $result['FOREST_REPLAN_DEMO_ENABLED'] = 'false'
  if ($Ai) {
    $result['SPRING_API_BASE_URL'] = "http://127.0.0.1:$SpringPort"
    $result['PYTHONIOENCODING'] = 'utf-8'
    $result['PYTHONDONTWRITEBYTECODE'] = '1'
  } else {
    $result['SPRING_PROFILES_ACTIVE'] = 'bootstrap'
    $result['SERVER_PORT'] = $SpringPort.ToString()
    $result['AI_SERVER_URL'] = "http://127.0.0.1:$AiPort"
  }
  # Return one dictionary object rather than enumerate entries into the pipeline.
  return ,$result
}

function Start-OwnedService([string]$Name, [string]$Executable, [string[]]$Arguments,
    [string]$WorkingDirectory, [int]$Port, [bool]$Ai) {
  $info = [Diagnostics.ProcessStartInfo]::new()
  $info.FileName = $Executable
  $info.WorkingDirectory = $WorkingDirectory
  $info.UseShellExecute = $false
  $info.CreateNoWindow = $true
  $info.RedirectStandardOutput = $true
  $info.RedirectStandardError = $true
  foreach ($argument in $Arguments) { $info.ArgumentList.Add($argument) }
  $info.Environment.Clear()
  $environment = New-ChildEnvironment $Ai
  foreach ($entry in $environment.GetEnumerator()) { $info.Environment[$entry.Key] = $entry.Value }
  $process = [Diagnostics.Process]::new()
  $process.StartInfo = $info
  if (-not $process.Start()) { throw 'CHILD_START_FAILED' }
  $service = [pscustomobject]@{ Name = $Name; Process = $process; Port = $Port;
    Stdout = $null; Stderr = $null }
  $ownedServices.Add($service)
  $report.services += [ordered]@{ service = $Name; pid = $process.Id; port = $Port }
  $service.Stdout = $process.StandardOutput.ReadToEndAsync()
  $service.Stderr = $process.StandardError.ReadToEndAsync()
}

function Confirm-ListenerOwnership {
  $processes = @(Get-CimInstance Win32_Process -Property ProcessId, ParentProcessId -ErrorAction Stop)
  $listeners = Get-ListeningPorts
  foreach ($service in $ownedServices) {
    if ($service.Process.HasExited) { throw 'CHILD_EXITED' }
    $ids = [Collections.Generic.HashSet[uint32]]::new()
    [void]$ids.Add([uint32]$service.Process.Id)
    do {
      $changed = $false
      foreach ($row in $processes) {
        if ($ids.Contains([uint32]$row.ParentProcessId) -and $ids.Add([uint32]$row.ProcessId)) { $changed = $true }
      }
    } while ($changed)
    $matches = @($listeners | Where-Object { $_.LocalPort -eq $service.Port })
    if ($matches.Count -ne 1 -or $matches[0].LocalAddress -ne '127.0.0.1' -or
        -not $ids.Contains([uint32]$matches[0].OwningProcess)) { throw 'LISTENER_OWNERSHIP_REJECTED' }
  }
  $report.listenerOwnershipConfirmed = $true
}

function Invoke-AuthRequest([string]$Service, [int]$Port, [string]$Kind, [string]$HeaderToken, [int]$Expected) {
  $path = if ($Kind -eq 'health') { if ($Service -eq 'Spring') { '/api/health' } else { '/health' } }
    else { '/internal/__forest_auth_preflight__' }
  $request = [Net.Http.HttpRequestMessage]::new([Net.Http.HttpMethod]::Get, "http://127.0.0.1:$Port$path")
  try {
    if ($HeaderToken) { [void]$request.Headers.TryAddWithoutValidation('X-Internal-Token', $HeaderToken) }
    $response = $client.Send($request, [Net.Http.HttpCompletionOption]::ResponseHeadersRead)
    try {
      $status = [int]$response.StatusCode
      $report.requests += [ordered]@{ service = $Service; kind = $Kind; http = $status; expected = $Expected; matched = $status -eq $Expected }
    } finally { $response.Dispose() }
  } finally { $request.Dispose() }
}

try {
  if (-not $IsWindows -or $SpringPort -eq $AiPort) { throw 'UNSUPPORTED_PLATFORM_OR_PORTS' }
  foreach ($name in @('.env', '.editorconfig', '.gitignore', 'ai-server/app/config/analysis_config.yaml')) {
    $path = Join-Path $workspacePath $name
    $protectedFiles[$name] = if (Test-Path -LiteralPath $path) { (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash } else { $null }
  }
  $listeners = Get-ListeningPorts
  if (@($listeners | Where-Object { $_.LocalPort -in @($SpringPort, $AiPort) }).Count) { throw 'PORT_ALREADY_IN_USE' }
  $javaPath = (Get-Command java -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
  $pythonPath = Join-Path $workspacePath 'ai-server/.venv/Scripts/python.exe'
  $jarPath = Join-Path $workspacePath 'backend/build/libs/forest-agent-0.1.0.jar'
  if (-not (Test-Path -LiteralPath $pythonPath) -or -not (Test-Path -LiteralPath $jarPath)) { throw 'EXISTING_RUNTIME_REQUIRED' }

  $sharedToken = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
  $report.tokensGenerated = $true
  $report.stage = 'STARTING'
  Start-OwnedService 'Spring' $javaPath @('-jar', $jarPath, '--spring.profiles.active=bootstrap',
    '--server.address=127.0.0.1', "--server.port=$SpringPort", '--forest.monitor.enabled=false',
    '--forest.monitor.proposals-enabled=false', '--spring.sql.init.mode=never',
    '--logging.level.root=OFF', '--spring.main.banner-mode=off') $workspacePath $SpringPort $false
  Start-OwnedService 'FastAPI' $pythonPath @('-m', 'uvicorn', 'app.main:app', '--host', '127.0.0.1',
    '--port', $AiPort.ToString(), '--no-access-log', '--log-level', 'critical') (Join-Path $workspacePath 'ai-server') $AiPort $true
  $report.sharedChildToken = $ownedServices[0].Process.StartInfo.Environment['INTERNAL_API_TOKEN'] -ceq
    $ownedServices[1].Process.StartInfo.Environment['INTERNAL_API_TOKEN']
  $watch = [Diagnostics.Stopwatch]::StartNew()
  do {
    if (@($ownedServices | Where-Object { $_.Process.HasExited }).Count) { throw 'CHILD_EXITED' }
    if ((Test-LocalPort $SpringPort) -and (Test-LocalPort $AiPort)) { break }
    if ($watch.Elapsed.TotalSeconds -ge $StartupTimeoutSeconds) { throw 'STARTUP_TIMEOUT' }
    Start-Sleep -Milliseconds 200
  } while ($true)
  Confirm-ListenerOwnership
  $report.stage = 'AUTH_REQUESTS'
  $handler = [Net.Http.HttpClientHandler]::new()
  $handler.UseProxy = $false; $handler.AllowAutoRedirect = $false; $handler.UseCookies = $false
  $client = [Net.Http.HttpClient]::new($handler)
  $client.Timeout = [TimeSpan]::FromSeconds(5)
  foreach ($service in $ownedServices) {
    Invoke-AuthRequest $service.Name $service.Port 'health' $null 200
    Invoke-AuthRequest $service.Name $service.Port 'missing-token' $null 401
    Invoke-AuthRequest $service.Name $service.Port 'wrong-token' 'invalid-preflight-token' 401
    Invoke-AuthRequest $service.Name $service.Port 'shared-token' $sharedToken 404
  }
  $report.status = if ($report.requests.Count -eq 8 -and @($report.requests | Where-Object { -not $_.matched }).Count -eq 0) { 'VERIFIED' } else { 'AUTH_RESULT_MISMATCH' }
} catch {
  # Exception messages/headers/process objects/raw child logs may contain credentials. Never emit them.
  $report.errorClass = $_.Exception.GetType().Name
  $fixedCodes = @('UNSUPPORTED_PLATFORM_OR_PORTS', 'PORT_ALREADY_IN_USE', 'EXISTING_RUNTIME_REQUIRED',
    'CHILD_START_FAILED', 'CHILD_EXITED', 'LISTENER_OWNERSHIP_REJECTED', 'STARTUP_TIMEOUT')
  $report.failureCode = if ($_.Exception.Message -cin $fixedCodes) { $_.Exception.Message } else { 'LOCAL_DIAGNOSTIC_FAILED' }
  $report.status = 'STOPPED'
} finally {
  if ($null -ne $client) { $client.Dispose() }
  $report.childLogTokenDetected = $false
  foreach ($service in @($ownedServices.ToArray()) | Sort-Object -Property Name) {
    $stopped = $false
    try {
      if (-not $service.Process.HasExited) { $service.Process.Kill($true) }
      $stopped = $service.Process.WaitForExit(10000)
      if ($stopped) {
        foreach ($capture in @($service.Stdout, $service.Stderr)) {
          if ($null -eq $capture) { continue }
          $raw = $capture.GetAwaiter().GetResult()
          if ($sharedToken -and $raw.Contains($sharedToken)) { $report.childLogTokenDetected = $true }
          $raw = $null
        }
      }
    } catch { $report.cleanupErrorClass = $_.Exception.GetType().Name }
    $report.cleanup += [ordered]@{ service = $service.Name; pid = $service.Process.Id; stopped = $stopped;
      portReleased = -not (Test-LocalPort $service.Port) }
    $service.Process.StartInfo.Environment.Clear()
    if ($stopped) { $service.Process.Dispose() }
  }
  $currentEnvironment = [Environment]::GetEnvironmentVariables('Process')
  $report.parentEnvironmentUnchanged = $parentEnvironment.Count -eq $currentEnvironment.Count
  foreach ($name in $parentEnvironment.Keys) {
    if ($parentEnvironment[$name] -cne $currentEnvironment[$name]) { $report.parentEnvironmentUnchanged = $false }
  }
  $report.protectedFilesUnchanged = $true
  foreach ($name in $protectedFiles.Keys) {
    $path = Join-Path $workspacePath $name
    $currentHash = if (Test-Path -LiteralPath $path) { (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash } else { $null }
    if ($protectedFiles[$name] -cne $currentHash) { $report.protectedFilesUnchanged = $false }
  }
  if ($report.childLogTokenDetected -or -not $report.parentEnvironmentUnchanged -or -not $report.protectedFilesUnchanged -or
      @($report.cleanup | Where-Object { -not $_.stopped -or -not $_.portReleased }).Count) { $report.status = 'CLEANUP_OR_ISOLATION_UNCONFIRMED' }
  if ($report.status -eq 'VERIFIED') { $report.stage = 'COMPLETE' }
  $report.finishedAt = [DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).ToString('o')
  $json = $report | ConvertTo-Json -Depth 8
  if ($sharedToken -and $json.Contains($sharedToken)) {
    $report.status = 'REPORT_REJECTED_SECRET_CHECK'
    $json = '{"status":"REPORT_REJECTED_SECRET_CHECK"}'
  }
  $sharedToken = $null
  $runtimePath = Join-Path $workspacePath '.runtime'
  New-Item -ItemType Directory -Force -Path $runtimePath | Out-Null
  [IO.File]::WriteAllText((Join-Path $runtimePath 'internal-auth-preflight.json'), $json + "`n", [Text.UTF8Encoding]::new($false))
  $json
  if ($report.status -eq 'VERIFIED') { $exitCode = 0 }
}
exit $exitCode
