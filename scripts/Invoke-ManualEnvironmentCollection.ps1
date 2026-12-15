#Requires -Version 7.2
[CmdletBinding(PositionalBinding = $false)]
param(
  [ValidateSet('Preview', 'Validate', 'Collect', 'Inspect')][string]$Mode = 'Preview',
  [string]$EnvFile,
  [ValidateSet('require', 'verify-ca', 'verify-full', 'disable')][string]$SslMode = 'require',
  [string]$JarFile = 'backend/build/libs/forest-agent-0.1.0.jar'
)

$ErrorActionPreference = 'Stop'
if ($Mode -eq 'Preview') {
  if ($PSBoundParameters.ContainsKey('EnvFile') -or $PSBoundParameters.ContainsKey('SslMode')) {
    @{status='INPUT_REJECTED';reason='PREVIEW_DB_INPUT_REJECTED';databaseAccess=$false} | ConvertTo-Json
    exit 2
  }
  @{status='NOT_EXECUTED';forestId='3';databaseAccess=$false;httpRequests=0;monitoringEnabled=$false} | ConvertTo-Json
  return
}

$workspacePath = Split-Path -Parent $PSScriptRoot
$process = $null
$captures = @()
$token = $null
$childStarted = $false
$exitCode = 1
$report = [ordered]@{status='STOPPED';mode=$Mode;forestId='3';childStarted=$false;
  monitoringEnabled=$false;processTimeoutSeconds=180;cleanupConfirmed=$null}
$parentEnvironment = [Environment]::GetEnvironmentVariables('Process')
$protected = @{}
try {
  foreach ($name in @('.env', '.editorconfig', '.gitignore', 'backend/gradle/wrapper/gradle-wrapper.properties',
      'backend/src/main/resources/forest_sources.yml', 'ai-server/app/config/analysis_config.yaml')) {
    $path = Join-Path $workspacePath $name
    $protected[$name] = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash
  }
  if ($Mode -eq 'Validate' -and ($PSBoundParameters.ContainsKey('EnvFile') -or $PSBoundParameters.ContainsKey('SslMode'))) {
    throw 'PREVIEW_DB_INPUT_REJECTED'
  }
  if ($Mode -ne 'Validate' -and -not $EnvFile) { throw 'EXPLICIT_ENV_FILE_REQUIRED' }
  $plan = Get-Content -LiteralPath (Join-Path $workspacePath 'docs/d3c_collection_plan_review.json') -Raw -Encoding UTF8 | ConvertFrom-Json
  foreach ($entry in $plan.inputSha256.PSObject.Properties) {
    $currentHash = (Get-FileHash -LiteralPath (Join-Path $workspacePath $entry.Name) -Algorithm SHA256).Hash
    if ($currentHash -ine $entry.Value) {
      if ($entry.Name -cne 'scripts/run_readonly_demo.py') { throw 'REVIEWED_SOURCE_CHANGED' }
      # D3-C historical evidence stays immutable; D4 approves only this launcher revision and its helper.
      $runtime = Get-Content -LiteralPath (Join-Path $workspacePath 'docs/d4_readonly_runtime_review.json') -Raw -Encoding UTF8 | ConvertFrom-Json
      if ($runtime.schema -cne 'd4-readonly-runtime-v1' -or $runtime.previousLauncherSha256 -ine $entry.Value -or
          $runtime.launcherSha256 -ine $currentHash -or
          (Get-FileHash -LiteralPath (Join-Path $workspacePath 'scripts/readonly_processes.py') -Algorithm SHA256).Hash -ine $runtime.helperSha256) {
        throw 'REVIEWED_SOURCE_CHANGED'
      }
    }
  }
  $jarPath = if ([IO.Path]::IsPathRooted($JarFile)) { $JarFile } else { Join-Path $workspacePath $JarFile }
  $jarPath = (Resolve-Path -LiteralPath $jarPath).Path
  if (-not $jarPath.StartsWith($workspacePath + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'JAR_PATH_REJECTED'
  }
  $archive = [IO.Compression.ZipFile]::OpenRead($jarPath)
  try {
    if ($null -eq $archive.GetEntry('BOOT-INF/classes/com/forestagent/utils/ManualEnvironmentCollection.class')) {
      throw 'COLLECTION_JAR_BUILD_REQUIRED'
    }
    $entry = $archive.GetEntry('BOOT-INF/classes/forest_sources.yml')
    if ($null -eq $entry) { throw 'JAR_RESOURCES_OUTDATED' }
    $stream = $entry.Open()
    $buffer = [IO.MemoryStream]::new()
    try { $stream.CopyTo($buffer); $hash = [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($buffer.ToArray())) }
    finally { $stream.Dispose(); $buffer.Dispose() }
    if ($hash -ine $protected['backend/src/main/resources/forest_sources.yml']) { throw 'JAR_RESOURCES_OUTDATED' }
  } finally { $archive.Dispose() }
  $report.jarSha256 = (Get-FileHash -LiteralPath $jarPath -Algorithm SHA256).Hash.ToLowerInvariant()
  $allowed = @('DB_HOST','DB_PORT','DB_NAME','DB_USERNAME','DB_PASSWORD','DB_SSL_ROOT_CERT')
  if ($Mode -eq 'Collect') { $allowed += @('KMA_API_KEY', 'AIRKOREA_API_KEY') }
  $values = @{}
  $inputLines = if ($Mode -eq 'Validate') { @() } else {
    [IO.File]::ReadAllLines((Resolve-Path -LiteralPath $EnvFile).Path, [Text.Encoding]::UTF8)
  }
  foreach ($line in $inputLines) {
    if ([string]::IsNullOrWhiteSpace($line) -or $line.TrimStart().StartsWith('#')) { continue }
    if ($line -notmatch '^(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') { throw 'ENV_SYNTAX_REJECTED' }
    $name = $Matches[1]
    if ($name -notin $allowed) { continue }
    $value = $Matches[2].Trim()
    if ($value.Length -ge 2 -and (($value[0] -eq [char]34 -and $value[-1] -eq [char]34) -or
        ($value[0] -eq [char]39 -and $value[-1] -eq [char]39))) { $value = $value.Substring(1, $value.Length - 2) }
    $values[$name] = $value
  }
  if ($Mode -ne 'Validate' -and ($values.DB_HOST -ne 'svc.sel3.cloudtype.app' -or $values.DB_PORT -ne '31579' -or $values.DB_NAME -ne 'forest_agent')) {
    throw 'TARGET_REJECTED'
  }
  foreach ($name in $allowed | Where-Object { $Mode -ne 'Validate' -and $_ -ne 'DB_SSL_ROOT_CERT' }) {
    if ([string]::IsNullOrWhiteSpace($values[$name])) { throw 'CONFIGURATION_REQUIRED' }
  }
  $javaPath = (Get-Command java -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
  $info = [Diagnostics.ProcessStartInfo]::new()
  $info.FileName = $javaPath; $info.WorkingDirectory = $workspacePath; $info.UseShellExecute = $false
  $info.CreateNoWindow = $true; $info.RedirectStandardOutput = $true; $info.RedirectStandardError = $true
  $info.RedirectStandardInput = $true; $info.Environment.Clear()
  foreach ($name in @('SystemRoot','SystemDrive','WINDIR','PATH','PATHEXT','TEMP','TMP','USERPROFILE',
      'APPDATA','LOCALAPPDATA','PROGRAMDATA','COMSPEC','JAVA_HOME','OS','PROCESSOR_ARCHITECTURE','NUMBER_OF_PROCESSORS')) {
    $value = [Environment]::GetEnvironmentVariable($name, 'Process')
    if ($null -ne $value) { $info.Environment[$name] = $value }
  }
  foreach ($name in $values.Keys) { $info.Environment[$name] = $values[$name] }
  $token = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
  $info.Environment['INTERNAL_API_TOKEN'] = $token
  $info.Environment['DB_SSL_MODE'] = $SslMode
  $info.Environment['FOREST_MONITOR_ENABLED'] = 'false'
  $info.Environment['FOREST_MONITOR_PROPOSALS_ENABLED'] = 'false'
  $info.Environment['FOREST_REPLAN_DEMO_ENABLED'] = 'false'
  if ($Mode -eq 'Collect') {
    $info.Environment['WEATHER_PUBLICATION_DELAY_MINUTES'] = '10'
    $info.Environment['WEATHER_MAX_AGE_MINUTES'] = '240'
    $info.Environment['AIR_MAX_AGE_MINUTES'] = '120'
  }
  $modeArgument = switch ($Mode) { 'Collect' { '--collect-id3' } 'Inspect' { '--inspect-id3' } 'Validate' { '--preview' } }
  foreach ($argument in @('-Dfile.encoding=UTF-8', '-Dloader.main=com.forestagent.utils.ManualEnvironmentCollection',
      '-cp', $jarPath, 'org.springframework.boot.loader.launch.PropertiesLauncher', $modeArgument)) { $info.ArgumentList.Add($argument) }
  $process = [Diagnostics.Process]::new(); $process.StartInfo = $info
  if (-not $process.Start()) { throw 'CHILD_START_FAILED' }
  $childStarted = $true; $report.childStarted = $true
  $process.StandardInput.Close()
  $captures = @($process.StandardOutput.ReadToEndAsync(), $process.StandardError.ReadToEndAsync())
  if (-not $process.WaitForExit(180000)) {
    $process.Kill($true); [void]$process.WaitForExit(10000)
    throw 'CHILD_TIMEOUT_OUTCOME_REQUIRES_READ_REVIEW'
  }
  $stdout = $captures[0].GetAwaiter().GetResult()
  $stderr = $captures[1].GetAwaiter().GetResult()
  $secrets = @($token) + @($values.Values | Where-Object { $_.Length -ge 8 })
  $lines = @($stdout -split '\r?\n' | Where-Object { $_.StartsWith('MANUAL_COLLECTION_REPORT ') })
  if ($lines.Count -ne 1) { throw 'INVALID_CHILD_REPORT' }
  $json = $lines[0].Substring('MANUAL_COLLECTION_REPORT '.Length)
  foreach ($value in $secrets) { if ($json.Contains($value)) { throw 'REPORT_SECRET_REJECTED' } }
  $report.result = $json | ConvertFrom-Json -AsHashtable
  $report.status = $report.result.status
  $report.envFileRead = $Mode -ne 'Validate'
  $report.sslMode = $SslMode
  $exitCode = $process.ExitCode
} catch {
  $codes = @('PREVIEW_DB_INPUT_REJECTED','EXPLICIT_ENV_FILE_REQUIRED','REVIEWED_SOURCE_CHANGED','JAR_PATH_REJECTED','COLLECTION_JAR_BUILD_REQUIRED',
    'JAR_RESOURCES_OUTDATED','ENV_SYNTAX_REJECTED','TARGET_REJECTED','CONFIGURATION_REQUIRED','CHILD_START_FAILED',
    'CHILD_TIMEOUT_OUTCOME_REQUIRES_READ_REVIEW','INVALID_CHILD_REPORT','REPORT_SECRET_REJECTED')
  $report.status = 'WRAPPER_STOPPED'
  $report.failureCode = if ($_.Exception.Message -cin $codes) { $_.Exception.Message } else { 'WRAPPER_FAILED_NO_RAW_OUTPUT' }
  $report.errorClass = $_.Exception.GetType().Name
  $report.databaseOutcome = if ($childStarted) { 'READ_INSPECTION_REQUIRED_BEFORE_RETRY' } else { 'NO_CHILD_STARTED' }
} finally {
  if ($null -ne $process -and $childStarted) {
    try {
      if (-not $process.HasExited) { $process.Kill($true) }
      $report.cleanupConfirmed = $process.WaitForExit(10000)
    } catch { $report.cleanupConfirmed = $false }
    $process.StartInfo.Environment.Clear()
    if ($report.cleanupConfirmed) { $process.Dispose() }
  }
  $report.protectedFilesUnchanged = $true
  foreach ($name in $protected.Keys) {
    if ((Get-FileHash -LiteralPath (Join-Path $workspacePath $name) -Algorithm SHA256).Hash -cne $protected[$name]) {
      $report.protectedFilesUnchanged = $false
    }
  }
  $currentEnvironment = [Environment]::GetEnvironmentVariables('Process')
  $report.parentEnvironmentUnchanged = $parentEnvironment.Count -eq $currentEnvironment.Count
  foreach ($name in $parentEnvironment.Keys) {
    if ($parentEnvironment[$name] -cne $currentEnvironment[$name]) { $report.parentEnvironmentUnchanged = $false }
  }
  if (-not $report.protectedFilesUnchanged -or -not $report.parentEnvironmentUnchanged -or
      ($childStarted -and -not $report.cleanupConfirmed)) { $exitCode = 1; $report.status = 'CLEANUP_OR_ISOLATION_UNCONFIRMED' }
  $token = $null; $stdout = $null; $stderr = $null
  $report | ConvertTo-Json -Depth 12 -EscapeHandling EscapeNonAscii
}
exit $exitCode
