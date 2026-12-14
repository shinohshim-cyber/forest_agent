#Requires -Version 7.2
param(
  [switch]$Inspect,
  [string]$EnvFile,
  [ValidateSet('require', 'verify-ca', 'verify-full', 'disable')][string]$SslMode = 'require'
)
$ErrorActionPreference = 'Stop'
if (-not $Inspect) {
  @{ status = 'NOT_EXECUTED'; databaseAccessAttempted = $false; mutationsAttempted = $false; monitoringEnabled = $false } | ConvertTo-Json
  return
}
$rootPath = Split-Path -Parent $PSScriptRoot
$child = $null
$started = $false
try {
  if (-not $EnvFile) { throw 'EXPLICIT_DB_ENV_FILE_REQUIRED' }
  $info = [Diagnostics.ProcessStartInfo]::new()
  $info.FileName = (Get-Command java -CommandType Application | Select-Object -First 1).Source
  $info.WorkingDirectory = $rootPath
  $info.UseShellExecute = $false; $info.CreateNoWindow = $true
  $info.RedirectStandardOutput = $true; $info.RedirectStandardError = $true
  $info.StandardOutputEncoding = [Text.UTF8Encoding]::new($false)
  $info.StandardErrorEncoding = [Text.UTF8Encoding]::new($false)
  $info.Environment.Clear()
  foreach ($name in @('SystemRoot','SystemDrive','WINDIR','PATH','PATHEXT','TEMP','TMP','USERPROFILE','APPDATA','LOCALAPPDATA','JAVA_HOME')) {
    $value = [Environment]::GetEnvironmentVariable($name, 'Process')
    if ($null -ne $value) { $info.Environment[$name] = $value }
  }
  if ($Inspect) {
    if (-not $EnvFile) { throw 'EXPLICIT_DB_ENV_FILE_REQUIRED' }
    foreach ($line in [IO.File]::ReadAllLines((Resolve-Path -LiteralPath $EnvFile).Path)) {
      if (-not $line.Trim() -or $line.TrimStart().StartsWith('#')) { continue }
      if ($line -notmatch '^(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') { throw 'ENV_SYNTAX_REJECTED' }
      $name = $Matches[1]; $value = $Matches[2].Trim()
      if ($name -notin @('DB_HOST','DB_PORT','DB_NAME','DB_USERNAME','DB_PASSWORD','DB_SSL_ROOT_CERT')) { continue }
      if ($value.Length -ge 2 -and (($value[0] -eq [char]34 -and $value[-1] -eq [char]34) -or ($value[0] -eq [char]39 -and $value[-1] -eq [char]39))) { $value = $value.Substring(1, $value.Length - 2) }
      $info.Environment[$name] = $value
    }
    $info.Environment['DB_SSL_MODE'] = $SslMode
    $info.Environment['FOREST_OBSERVATION_TRIAL_READ_ENABLED'] = 'true'
  }
  $info.Environment['FOREST_MONITOR_ENABLED'] = 'false'
  $info.Environment['FOREST_MONITOR_PROPOSALS_ENABLED'] = 'false'
  $info.Environment['FOREST_REPLAN_DEMO_ENABLED'] = 'false'
  foreach ($argument in @('-Dloader.main=com.forestagent.utils.ObservationTrialPreflight', '-cp',
      (Join-Path $rootPath 'backend/build/libs/forest-agent-0.1.0.jar'), 'org.springframework.boot.loader.launch.PropertiesLauncher',
      '--inspect')) { $info.ArgumentList.Add($argument) }
  $child = [Diagnostics.Process]::new(); $child.StartInfo = $info
  [void]$child.Start()
  $started = $true
  $stdout = $child.StandardOutput.ReadToEndAsync(); $stderr = $child.StandardError.ReadToEndAsync()
  if (-not $child.WaitForExit(60000)) { throw 'OUTCOME_UNKNOWN_INSPECT_BEFORE_RETRY' }
  $text = $stdout.GetAwaiter().GetResult()
  $result = $text.Trim() | ConvertFrom-Json
  $result | ConvertTo-Json -Depth 15
  if ($child.ExitCode -ne 0) { exit 1 }
} catch {
  @{status='STOPPED';code='TRIAL_READ_RUNNER_NOT_COMPLETED';databaseAccessAttempted=$started;mutationsAttempted=$false;monitoringEnabled=$false;errorClass=$_.Exception.GetType().Name} | ConvertTo-Json
  exit 1
} finally {
  if ($null -ne $child) {
    if ($started -and -not $child.HasExited) { $child.Kill($true); [void]$child.WaitForExit(10000) }
    $child.StartInfo.Environment.Clear(); $child.Dispose()
  }
}
