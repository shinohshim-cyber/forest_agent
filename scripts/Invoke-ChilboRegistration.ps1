#requires -Version 7.0
param(
  [ValidateSet('Preview', 'Inspect', 'ApplyApprovedSql10')]
  [string]$Mode = 'Preview',
  [string]$EnvFile,
  [ValidateSet('require', 'verify-ca', 'verify-full', 'disable')]
  [string]$SslMode
)

$ErrorActionPreference = 'Stop'
$process = $null
$exitCode = 1
$childStarted = $false
try {
  $workspacePath = Split-Path -Parent $PSScriptRoot
  $jar = Join-Path $workspacePath 'backend/build/libs/forest-agent-0.1.0.jar'
  if ($Mode -eq 'Preview' -and ($PSBoundParameters.ContainsKey('EnvFile') -or $PSBoundParameters.ContainsKey('SslMode'))) {
    throw 'PREVIEW_DB_INPUT_REJECTED'
  }
  if (-not (Test-Path -LiteralPath $jar -PathType Leaf)) { throw 'BUILD_JAR_REQUIRED' }
  $javaPath = (Get-Command java -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
  $start = [Diagnostics.ProcessStartInfo]::new()
  $start.FileName = $javaPath
  $start.WorkingDirectory = $workspacePath
  $start.UseShellExecute = $false
  $start.CreateNoWindow = $true
  $start.RedirectStandardOutput = $true
  $start.RedirectStandardError = $true
  $start.RedirectStandardInput = $true
  $start.Environment.Clear()
  # Do not inherit JVM injection options, supplier keys, or monitoring configuration.
  foreach ($name in @('SystemRoot', 'SystemDrive', 'WINDIR', 'PATH', 'PATHEXT', 'TEMP', 'TMP',
      'USERPROFILE', 'APPDATA', 'LOCALAPPDATA', 'PROGRAMDATA', 'COMSPEC', 'JAVA_HOME', 'OS',
      'PROCESSOR_ARCHITECTURE', 'NUMBER_OF_PROCESSORS')) {
    $value = [Environment]::GetEnvironmentVariable($name, 'Process')
    if ($null -ne $value) { $start.Environment[$name] = $value }
  }
  $envFileRead = $false
  if ($Mode -ne 'Preview') {
    $allowedNames = @('DB_HOST', 'DB_PORT', 'DB_NAME', 'DB_USERNAME', 'DB_PASSWORD', 'DB_SSL_MODE', 'DB_SSL_ROOT_CERT')
    foreach ($name in $allowedNames) {
      $value = [Environment]::GetEnvironmentVariable($name, 'Process')
      if ($null -ne $value) { $start.Environment[$name] = $value }
    }
    # Explicit opt-in, literal values only. Never mutate the parent process environment.
    if ($EnvFile) {
      $resolvedFile = (Resolve-Path -LiteralPath $EnvFile).Path
      foreach ($line in [IO.File]::ReadAllLines($resolvedFile, [Text.Encoding]::UTF8)) {
        if ([string]::IsNullOrWhiteSpace($line) -or $line.TrimStart().StartsWith('#')) { continue }
        if ($line -notmatch '^(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') { throw 'ENV_SYNTAX_REJECTED' }
        $name = $Matches[1]
        if ($name -notin $allowedNames) { continue }
        $value = $Matches[2].Trim()
        if ($value.Length -ge 2 -and (($value[0] -eq [char]34 -and $value[-1] -eq [char]34) -or
            ($value[0] -eq [char]39 -and $value[-1] -eq [char]39))) {
          $value = $value.Substring(1, $value.Length - 2)
        }
        $start.Environment[$name] = $value
      }
      $envFileRead = $true
    }
    if ($SslMode) { $start.Environment['DB_SSL_MODE'] = $SslMode }
  }
  $modeArgument = switch ($Mode) {
    'Preview' { '--preview' }
    'Inspect' { '--inspect-chilbo' }
    'ApplyApprovedSql10' { '--apply-approved-chilbo-sql10' }
  }
  foreach ($argument in @('-Dloader.main=com.forestagent.utils.ChilboRegistration', '-cp', $jar,
      'org.springframework.boot.loader.launch.PropertiesLauncher', $modeArgument, $workspacePath)) {
    $start.ArgumentList.Add($argument)
  }
  $process = [Diagnostics.Process]::new()
  $process.StartInfo = $start
  if (-not $process.Start()) { throw 'CHILD_START_FAILED' }
  $childStarted = $true
  $process.StandardInput.Close()
  $stdout = $process.StandardOutput.ReadToEndAsync()
  $stderr = $process.StandardError.ReadToEndAsync()
  if (-not $process.WaitForExit(120000)) {
    $process.Kill($true)
    $process.WaitForExit()
    throw 'CHILD_TIMEOUT_OUTCOME_REQUIRES_REVIEW'
  }
  # Never echo raw stdout/stderr on launcher or decoding failure.
  $result = ConvertFrom-Json -InputObject $stdout.GetAwaiter().GetResult() -AsHashtable -ErrorAction Stop
  $null = $stderr.GetAwaiter().GetResult()
  if ($result -isnot [System.Collections.IDictionary] -or -not $result.ContainsKey('status')) { throw 'INVALID_CHILD_REPORT' }
  $result['wrapperMode'] = $Mode
  $result['envFileRead'] = $envFileRead
  $result['dbEnvironmentPassed'] = $Mode -ne 'Preview'
  $result['parentEnvironmentModified'] = $false
  $result | ConvertTo-Json -Depth 8 -Compress
  $exitCode = $process.ExitCode
} catch {
  $knownReasons = @('PREVIEW_DB_INPUT_REJECTED', 'BUILD_JAR_REQUIRED',
    'ENV_SYNTAX_REJECTED', 'CHILD_START_FAILED', 'CHILD_TIMEOUT_OUTCOME_REQUIRES_REVIEW', 'INVALID_CHILD_REPORT')
  $reason = if ($_.Exception.Message -in $knownReasons) { $_.Exception.Message } else { 'WRAPPER_FAILED_NO_RAW_OUTPUT' }
  [ordered]@{
    status = 'WRAPPER_STOPPED'
    reason = $reason
    childStarted = $childStarted
    databaseOutcome = if ($childStarted -and $Mode -eq 'ApplyApprovedSql10') { 'UNKNOWN_INSPECT_BEFORE_RETRY' } else { 'NO_APPLY_MODE_STARTED' }
    parentEnvironmentModified = $false
  } | ConvertTo-Json -Compress
} finally {
  if ($null -ne $process) { $process.Dispose() }
}
exit $exitCode
