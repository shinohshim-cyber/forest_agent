param([string]$EnvFile, [switch]$AirDiagnostic, [switch]$StationEvidence, [switch]$WeatherDiagnostic,
  [switch]$MappingEvidence)

$ErrorActionPreference = 'Stop'
$workspacePath = Split-Path -Parent $PSScriptRoot
$allowedNames = @('KMA_API_KEY', 'AIRKOREA_API_KEY')
$previous = @{}
try {
  if ((@($AirDiagnostic, $StationEvidence, $WeatherDiagnostic, $MappingEvidence) | Where-Object { $_ }).Count -gt 1) {
    throw 'Choose exactly one diagnostic mode. No request attempted.'
  }
  if ($EnvFile) {
    foreach ($line in [IO.File]::ReadAllLines((Resolve-Path -LiteralPath $EnvFile).Path, [Text.Encoding]::UTF8)) {
      if ([string]::IsNullOrWhiteSpace($line) -or $line.TrimStart().StartsWith('#')) { continue }
      if ($line -notmatch '^(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
        throw 'Unsupported environment file syntax. Values were not printed.'
      }
      $variableName = $Matches[1]
      if ($variableName -notin $allowedNames) { continue }
      $value = $Matches[2].Trim()
      if ($value.Length -ge 2 -and (($value[0] -eq [char]34 -and $value[-1] -eq [char]34) -or
          ($value[0] -eq [char]39 -and $value[-1] -eq [char]39))) { $value = $value.Substring(1, $value.Length - 2) }
      if (-not $previous.ContainsKey($variableName)) {
        $previous[$variableName] = [Environment]::GetEnvironmentVariable($variableName, 'Process')
      }
      [Environment]::SetEnvironmentVariable($variableName, $value, 'Process')
    }
  }
  foreach ($variableName in @('INTERNAL_API_TOKEN', 'SPRING_PROFILES_ACTIVE', 'LOGGING_LEVEL_ROOT')) {
    $previous[$variableName] = [Environment]::GetEnvironmentVariable($variableName, 'Process')
  }
  $env:INTERNAL_API_TOKEN = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
  $env:SPRING_PROFILES_ACTIVE = 'bootstrap'
  $env:LOGGING_LEVEL_ROOT = 'OFF'
  $jar = Join-Path $workspacePath 'backend/build/libs/forest-agent-0.1.0.jar'
  if (-not (Test-Path -LiteralPath $jar)) { throw 'Build backend JAR before running the probe.' }
  $probeArgs = @()
  if ($AirDiagnostic) { $probeArgs = @('--air-diagnostic') }
  if ($StationEvidence) { $probeArgs = @('--station-evidence') }
  if ($WeatherDiagnostic) { $probeArgs = @('--weather-diagnostic') }
  if ($MappingEvidence) { $probeArgs = @('--mapping-evidence') }
  $result = & java '-Dloader.main=com.forestagent.utils.ExternalApiPreflight' -cp $jar org.springframework.boot.loader.launch.PropertiesLauncher @probeArgs 2>$null
  if ($LASTEXITCODE -ne 0 -or -not $result) { throw 'Provider probe failed without a report. No DB write was attempted.' }
  $report = ($result -join [Environment]::NewLine) | ConvertFrom-Json
  $runtimePath = Join-Path $workspacePath '.runtime'
  New-Item -ItemType Directory -Force -Path $runtimePath | Out-Null
  $reportName = if ($AirDiagnostic) { 'external-air-diagnostic.json' } else { 'external-api-preflight.json' }
  if ($StationEvidence) { $reportName = 'station-evidence.json' }
  if ($WeatherDiagnostic) { $reportName = 'weather-diagnostic.json' }
  if ($MappingEvidence) { $reportName = 'mapping-candidate-evidence.json' }
  $report | ConvertTo-Json -Depth 8 | Set-Content -Encoding utf8 -LiteralPath (Join-Path $runtimePath $reportName)
  $report | ConvertTo-Json -Depth 8
} finally {
  foreach ($variableName in $previous.Keys) {
    [Environment]::SetEnvironmentVariable($variableName, $previous[$variableName], 'Process')
  }
}
