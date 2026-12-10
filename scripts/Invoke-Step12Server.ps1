param(
  [Parameter(Mandatory = $true)]
  [ValidateSet('Ai', 'Spring')]
  [string]$Service,
  [string]$EnvFile,
  [string]$OllamaModel,
  [ValidateSet('bootstrap', 'db')]
  [Alias('Profile')]
  [string]$SpringProfile = 'bootstrap',
  [ValidateSet('require', 'verify-ca', 'verify-full', 'disable')]
  [string]$SslMode = 'require',
  [switch]$EnvironmentReferencePolicy
)

$ErrorActionPreference = 'Stop'
if ($PSBoundParameters.ContainsKey('OllamaModel') -and ($Service -ne 'Ai' -or [string]::IsNullOrWhiteSpace($OllamaModel))) {
  throw 'An explicit Ollama model requires Service Ai and a nonempty model name.'
}
$workspacePath = Split-Path -Parent $PSScriptRoot
$sharedNames = @('INTERNAL_API_TOKEN')
$aiNames = @('LLM_PROVIDER', 'GROQ_API_KEY', 'GROQ_MODEL', 'OLLAMA_BASE_URL', 'OLLAMA_MODEL', 'SPRING_API_BASE_URL')
$springNames = @('DB_HOST', 'DB_PORT', 'DB_NAME', 'DB_USERNAME', 'DB_PASSWORD', 'DB_SSL_MODE',
  'DB_SSL_ROOT_CERT', 'KMA_API_KEY', 'AIRKOREA_API_KEY', 'KAKAO_REST_API_KEY', 'AI_SERVER_URL',
  'WEATHER_PUBLICATION_DELAY_MINUTES', 'WEATHER_MAX_AGE_MINUTES', 'AIR_MAX_AGE_MINUTES')
$allowedNames = $sharedNames + $(if ($Service -eq 'Ai') { $aiNames } else { $springNames })
$previous = @{}

function Set-TemporaryVariable([string]$Name, [string]$Value) {
  if (-not $previous.ContainsKey($Name)) {
    $previous[$Name] = [Environment]::GetEnvironmentVariable($Name, 'Process')
  }
  [Environment]::SetEnvironmentVariable($Name, $Value, 'Process')
}

try {
  # Do not inherit DB/public REST secrets into Python or Provider secrets into Spring.
  $excludedNames = if ($Service -eq 'Ai') { $springNames } else { $aiNames }
  foreach ($variableName in $excludedNames) { Set-TemporaryVariable $variableName $null }
  if ($EnvFile) {
    $resolvedFile = (Resolve-Path -LiteralPath $EnvFile).Path
    foreach ($line in [IO.File]::ReadAllLines($resolvedFile, [Text.Encoding]::UTF8)) {
      if ([string]::IsNullOrWhiteSpace($line) -or $line.TrimStart().StartsWith('#')) { continue }
      if ($line -notmatch '^(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
        throw 'Unsupported environment file syntax. No values printed.'
      }
      $variableName = $Matches[1]
      if ($variableName -notin $allowedNames) { continue }
      $value = $Matches[2].Trim()
      if ($value.Length -ge 2 -and (($value[0] -eq [char]34 -and $value[-1] -eq [char]34) -or
          ($value[0] -eq [char]39 -and $value[-1] -eq [char]39))) {
        $value = $value.Substring(1, $value.Length - 2)
      }
      # An empty token placeholder must not erase an explicitly injected process token.
      if ($variableName -eq 'INTERNAL_API_TOKEN' -and [string]::IsNullOrWhiteSpace($value) -and
          -not [string]::IsNullOrWhiteSpace($env:INTERNAL_API_TOKEN)) { continue }
      Set-TemporaryVariable $variableName $value
    }
  }
  if ([string]::IsNullOrWhiteSpace($env:INTERNAL_API_TOKEN)) {
    throw 'Set the same INTERNAL_API_TOKEN in both server processes. No values printed.'
  }
  if ($PSBoundParameters.ContainsKey('OllamaModel')) {
    if ($env:LLM_PROVIDER -ne 'ollama') { throw 'An explicit Ollama model requires the selected Ollama provider.' }
    Set-TemporaryVariable 'OLLAMA_MODEL' $OllamaModel
  }
  if ($Service -eq 'Ai') {
    Push-Location (Join-Path $workspacePath 'ai-server')
    try {
      & './.venv/Scripts/python.exe' -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --no-access-log
    } finally { Pop-Location }
  } else {
    if ($SpringProfile -eq 'db') {
      if ($env:DB_HOST -ne 'svc.sel3.cloudtype.app' -or $env:DB_PORT -ne '31579' -or $env:DB_NAME -ne 'forest_agent') {
        throw 'Only the dedicated forest_agent target is allowed.'
      }
      Set-TemporaryVariable 'DB_SSL_MODE' $SslMode
    }
    if ($EnvironmentReferencePolicy) {
      Set-TemporaryVariable 'WEATHER_PUBLICATION_DELAY_MINUTES' '10'
      Set-TemporaryVariable 'WEATHER_MAX_AGE_MINUTES' '240'
      Set-TemporaryVariable 'AIR_MAX_AGE_MINUTES' '120'
    }
    Set-TemporaryVariable 'SPRING_PROFILES_ACTIVE' $SpringProfile
    & java -jar (Join-Path $workspacePath 'backend/build/libs/forest-agent-0.1.0.jar') '--logging.level.root=OFF' '--spring.main.banner-mode=off'
  }
  if ($LASTEXITCODE -ne 0) { throw 'Server exited. Check sanitized health/configuration; no fallback performed.' }
} finally {
  foreach ($variableName in $previous.Keys) {
    [Environment]::SetEnvironmentVariable($variableName, $previous[$variableName], 'Process')
  }
}
