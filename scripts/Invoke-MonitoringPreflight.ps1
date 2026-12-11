param(
  [string]$EnvFile,
  [ValidateSet('require', 'verify-ca', 'verify-full', 'disable')]
  [string]$SslMode,
  [ValidateRange(1, 100)]
  [int]$Limit = 20,
  [string]$AfterStartAt,
  [string]$AfterId
)

$ErrorActionPreference = 'Stop'
$workspacePath = Split-Path -Parent $PSScriptRoot
$allowedNames = @('DB_HOST', 'DB_PORT', 'DB_NAME', 'DB_USERNAME', 'DB_PASSWORD', 'DB_SSL_MODE', 'DB_SSL_ROOT_CERT')
$previous = @{}
foreach ($variableName in $allowedNames) {
  $previous[$variableName] = [Environment]::GetEnvironmentVariable($variableName, 'Process')
}
try {
  if ([bool]$AfterStartAt -ne [bool]$AfterId) { throw 'Supply both cursor fields. No DB connection attempted.' }
  if ($EnvFile) {
    $resolvedFile = (Resolve-Path -LiteralPath $EnvFile).Path
    foreach ($line in [IO.File]::ReadAllLines($resolvedFile, [Text.Encoding]::UTF8)) {
      if ([string]::IsNullOrWhiteSpace($line) -or $line.TrimStart().StartsWith('#')) { continue }
      if ($line -notmatch '^(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') { throw 'Unsupported environment file syntax; values withheld.' }
      $variableName = $Matches[1]
      if ($variableName -notin $allowedNames) { continue }
      $value = $Matches[2].Trim()
      if ($value.Length -ge 2 -and (($value[0] -eq [char]34 -and $value[-1] -eq [char]34) -or
          ($value[0] -eq [char]39 -and $value[-1] -eq [char]39))) { $value = $value.Substring(1, $value.Length - 2) }
      [Environment]::SetEnvironmentVariable($variableName, $value, 'Process')
    }
  }
  if ($SslMode) { $env:DB_SSL_MODE = $SslMode }
  $jar = Join-Path $workspacePath 'backend/build/libs/forest-agent-0.1.0.jar'
  if (-not (Test-Path -LiteralPath $jar)) { throw 'Build the backend JAR first.' }
  $cliArguments = @($Limit.ToString([Globalization.CultureInfo]::InvariantCulture))
  if ($AfterStartAt) { $cliArguments += @($AfterStartAt, $AfterId) }
  $output = & java '-Dloader.main=com.forestagent.utils.MonitoringPreflight' -cp $jar org.springframework.boot.loader.launch.PropertiesLauncher @cliArguments 2>$null
  $processExit = $LASTEXITCODE
  if (-not $output) { throw 'Read-only diagnostic returned no report; raw error withheld.' }
  $report = ($output -join [Environment]::NewLine) | ConvertFrom-Json
  $runtimePath = Join-Path $workspacePath '.runtime'
  New-Item -ItemType Directory -Force -Path $runtimePath | Out-Null
  $json = $report | ConvertTo-Json -Depth 10
  [IO.File]::WriteAllText((Join-Path $runtimePath 'monitoring-preflight.json'), $json + "`n", [Text.UTF8Encoding]::new($false))
  $json
  if ($processExit -ne 0) { throw 'Read-only monitoring diagnostic stopped; inspect sanitized report. No mutation attempted.' }
} finally {
  foreach ($variableName in $previous.Keys) {
    if ($null -eq $previous[$variableName]) {
      Remove-Item -LiteralPath ('Env:' + $variableName) -ErrorAction SilentlyContinue
    } else {
      [Environment]::SetEnvironmentVariable($variableName, $previous[$variableName], 'Process')
    }
  }
}
