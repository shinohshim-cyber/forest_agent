param(
  [string]$PsqlPath = 'psql',
  [string]$EnvFile,
  [ValidateSet('require', 'verify-ca', 'verify-full', 'disable')]
  [string]$SslMode,
  [switch]$Jdbc,
  [switch]$ApplyApprovedSchema,
  [switch]$InspectPlaces,
  [switch]$InspectStep12,
  [switch]$InspectSample,
  [switch]$ApplyApprovedSample,
  [switch]$ApplyApprovedPlaces
)

$ErrorActionPreference = 'Stop'
$workspacePath = Split-Path -Parent $PSScriptRoot
$requiredNames = 'DB_HOST', 'DB_PORT', 'DB_NAME', 'DB_USERNAME', 'DB_PASSWORD', 'DB_SSL_MODE'
$allowedNames = $requiredNames + @('DB_SSL_ROOT_CERT', 'DB_MAINTENANCE_NAME')
$previous = @{}
$previousPg = @{}
try {
  if ((@($ApplyApprovedSchema, $InspectPlaces, $InspectStep12, $InspectSample, $ApplyApprovedSample, $ApplyApprovedPlaces) | Where-Object { $_ }).Count -gt 1) {
    throw 'Choose one explicit DB operation. No connection attempted.'
  }
  if (($InspectPlaces -or $InspectStep12 -or $InspectSample -or $ApplyApprovedSample -or $ApplyApprovedPlaces) -and -not $Jdbc) {
    throw 'Place inspection/registration requires -Jdbc. No connection attempted.'
  }
  # Opt-in only. Literal values; no interpolation, evaluation, or automatic .env loading.
  if ($EnvFile) {
    $resolvedFile = (Resolve-Path -LiteralPath $EnvFile).Path
    foreach ($line in [IO.File]::ReadAllLines($resolvedFile, [Text.Encoding]::UTF8)) {
      if ([string]::IsNullOrWhiteSpace($line) -or $line.TrimStart().StartsWith('#')) { continue }
      if ($line -notmatch '^(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
        throw 'Unsupported environment file syntax. No values were printed.'
      }
      $variableName = $Matches[1]
      if ($variableName -notin $allowedNames) { continue }
      $value = $Matches[2].Trim()
      if ($value.Length -ge 2 -and (($value[0] -eq [char]34 -and $value[-1] -eq [char]34) -or
          ($value[0] -eq [char]39 -and $value[-1] -eq [char]39))) {
        $value = $value.Substring(1, $value.Length - 2)
      }
      if (-not $previous.ContainsKey($variableName)) {
        $previous[$variableName] = [Environment]::GetEnvironmentVariable($variableName, 'Process')
      }
      [Environment]::SetEnvironmentVariable($variableName, $value, 'Process')
    }
  }
  if ($SslMode) {
    if (-not $previous.ContainsKey('DB_SSL_MODE')) {
      $previous['DB_SSL_MODE'] = [Environment]::GetEnvironmentVariable('DB_SSL_MODE', 'Process')
    }
    [Environment]::SetEnvironmentVariable('DB_SSL_MODE', $SslMode, 'Process')
  }
  foreach ($variableName in $requiredNames) {
    if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($variableName, 'Process'))) {
      throw "Missing environment variable: $variableName. No database connection attempted."
    }
  }
  if ($env:DB_HOST -ne 'svc.sel3.cloudtype.app' -or $env:DB_PORT -ne '31579' -or $env:DB_NAME -ne 'forest_agent') {
    throw 'Unexpected dedicated database target. No connection attempted.'
  }
  if ($env:DB_SSL_MODE -notin @('require', 'verify-ca', 'verify-full', 'disable')) {
    throw 'An approved SSL mode is required. No connection attempted.'
  }
  if ($Jdbc) {
    $jar = Join-Path $workspacePath 'backend/build/libs/forest-agent-0.1.0.jar'
    if (-not (Test-Path -LiteralPath $jar)) { throw 'Build the backend JAR first.' }
    if ($InspectSample -or $ApplyApprovedSample) {
      $sampleMode = if ($ApplyApprovedSample) { '--approved-sample-v1' } else { '--inspect-sample' }
      $result = & java '-Dloader.main=com.forestagent.utils.SampleRegistration' -cp $jar org.springframework.boot.loader.launch.PropertiesLauncher $sampleMode $workspacePath 2>$null
    } elseif ($InspectStep12) {
      $result = & java '-Dloader.main=com.forestagent.utils.Step12Audit' -cp $jar org.springframework.boot.loader.launch.PropertiesLauncher 2>$null
    } elseif ($InspectPlaces -or $ApplyApprovedPlaces) {
      $modeArgument = if ($ApplyApprovedPlaces) { '--approved-two-places' } else { '--inspect-places' }
      $result = & java '-Dloader.main=com.forestagent.utils.PlaceRegistration' -cp $jar org.springframework.boot.loader.launch.PropertiesLauncher $modeArgument $workspacePath 2>$null
    } elseif ($ApplyApprovedSchema) {
      $result = & java '-Dloader.main=com.forestagent.utils.DatabaseSchemaApply' -cp $jar org.springframework.boot.loader.launch.PropertiesLauncher '--approved-step11-schema' $workspacePath 2>$null
    } else {
      $result = & java '-Dloader.main=com.forestagent.utils.DatabasePreflight' -cp $jar org.springframework.boot.loader.launch.PropertiesLauncher 2>$null
    }
  } else {
    if ($ApplyApprovedSchema) { throw 'Approved schema application requires -Jdbc. No connection attempted.' }
    if ($env:DB_SSL_MODE -eq 'disable') {
      throw 'Use -Jdbc for the approved non-TLS forest_agent-only inspection. No connection attempted.'
    }
    $psqlCommand = Get-Command $PsqlPath -ErrorAction Stop
    $variables = @{
      PGHOST = $env:DB_HOST
      PGPORT = $env:DB_PORT
      PGDATABASE = $(if ($env:DB_MAINTENANCE_NAME) { $env:DB_MAINTENANCE_NAME } else { 'postgres' })
      PGUSER = $env:DB_USERNAME
      PGPASSWORD = $env:DB_PASSWORD
      PGSSLMODE = $env:DB_SSL_MODE
      PGCONNECT_TIMEOUT = '5'
    }
    if ($env:DB_SSL_ROOT_CERT) { $variables.PGSSLROOTCERT = $env:DB_SSL_ROOT_CERT }
    foreach ($variableName in $variables.Keys) {
      $previousPg[$variableName] = [Environment]::GetEnvironmentVariable($variableName, 'Process')
      [Environment]::SetEnvironmentVariable($variableName, $variables[$variableName], 'Process')
    }
    $result = & $psqlCommand.Source -X -w -A -t -f "$workspacePath/database/step11/00_preflight.sql" 2>$null
  }
  $processExit = $LASTEXITCODE
  if (-not $result) {
    if ($ApplyApprovedSample) { throw 'Sample runner returned no report. Outcome unknown; inspect before any retry.' }
    if ($ApplyApprovedPlaces) { throw 'Place runner returned no report. Outcome unknown; inspect before any retry.' }
    if ($ApplyApprovedSchema) { throw 'Schema runner returned no report. Outcome unknown; inspect database before any retry.' }
    throw 'Read-only DB preflight failed. No SQL changes were made.'
  }
  $report = ($result -join [Environment]::NewLine) | ConvertFrom-Json
  if ($InspectSample -or $ApplyApprovedSample) {
    $runtimePath = Join-Path $workspacePath '.runtime'
    New-Item -ItemType Directory -Force -Path $runtimePath | Out-Null
    $reportName = if ($ApplyApprovedSample) { 'sample-apply.json' } else { 'sample-inspect.json' }
    $report | ConvertTo-Json -Depth 12 | Set-Content -Encoding utf8 -LiteralPath (Join-Path $runtimePath $reportName)
    $report | ConvertTo-Json -Depth 12
    if ($processExit -ne 0) { throw 'Sample operation stopped. Inspect sanitized outcome; never retry automatically.' }
    return
  }
  if ($InspectStep12) {
    $runtimePath = Join-Path $workspacePath '.runtime'
    New-Item -ItemType Directory -Force -Path $runtimePath | Out-Null
    $report | ConvertTo-Json -Depth 12 | Set-Content -Encoding utf8 -LiteralPath (Join-Path $runtimePath 'step12-audit.json')
    $report | ConvertTo-Json -Depth 12
    if ($processExit -ne 0) { throw 'Read-only STEP12 inspection stopped. No mutation attempted.' }
    return
  }
  if ($InspectPlaces -or $ApplyApprovedPlaces) {
    $runtimePath = Join-Path $workspacePath '.runtime'
    New-Item -ItemType Directory -Force -Path $runtimePath | Out-Null
    $reportName = if ($ApplyApprovedPlaces) { 'places-apply.json' } else { 'places-inspect.json' }
    $report | ConvertTo-Json -Depth 12 | Set-Content -Encoding utf8 -LiteralPath (Join-Path $runtimePath $reportName)
    $report | ConvertTo-Json -Depth 12
    if ($processExit -ne 0) { throw 'Place operation stopped. Inspect sanitized report before any retry.' }
    return
  }
  if ($ApplyApprovedSchema) {
    $runtimePath = Join-Path $workspacePath '.runtime'
    New-Item -ItemType Directory -Force -Path $runtimePath | Out-Null
    $report | ConvertTo-Json -Depth 12 | Set-Content -Encoding utf8 -LiteralPath (Join-Path $runtimePath 'schema-apply.json')
    $report | ConvertTo-Json -Depth 12
    if ($processExit -ne 0) { throw 'Schema execution stopped. Inspect sanitized report; never retry automatically.' }
    return
  }
  $safeReport = [ordered]@{
    status = $(if ($processExit -eq 0) { 'CHECKED' } else { 'CONNECTION_FAILED' })
    serverVersion = $report.serverVersion
    maintenanceDatabase = $report.maintenanceDatabase
    database = $report.database
    encoding = $report.encoding
    timezone = $report.timezone
    databaseOwner = $report.databaseOwner
    publicSchemaOwner = $report.publicSchemaOwner
    tableNames = $report.tableNames
    otherUserTableCount = $report.otherUserTableCount
    canCreateDatabase = $report.canCreateDatabase
    privilegedRole = $report.privilegedRole
    targetExists = $report.targetExists
    appRoleExists = $report.appRoleExists
    canCreateRole = $report.canCreateRole
    publicSchemaCreateForPublic = $report.publicSchemaCreateForPublic
    publicDatabaseConnect = $report.publicDatabaseConnect
    ssl = $report.ssl
    sqlState = $report.sqlState
    reason = $report.reason
    checkedAt = [DateTimeOffset]::UtcNow.ToString('o')
    mutationsExecuted = $false
  }
  $runtimePath = Join-Path $workspacePath '.runtime'
  New-Item -ItemType Directory -Force -Path $runtimePath | Out-Null
  $safeReport | ConvertTo-Json | Set-Content -Encoding utf8 -LiteralPath (Join-Path $runtimePath 'db-preflight.json')
  $safeReport | ConvertTo-Json
  if ($processExit -ne 0) { throw 'Read-only connection failed; inspect the sanitized status/SQLSTATE only.' }
} finally {
  foreach ($variableName in $previousPg.Keys) {
    [Environment]::SetEnvironmentVariable($variableName, $previousPg[$variableName], 'Process')
  }
  foreach ($variableName in $previous.Keys) {
    [Environment]::SetEnvironmentVariable($variableName, $previous[$variableName], 'Process')
  }
}
