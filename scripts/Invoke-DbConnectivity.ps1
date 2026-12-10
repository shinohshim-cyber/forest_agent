param()

$ErrorActionPreference = 'Stop'
$workspacePath = Split-Path -Parent $PSScriptRoot
$report = [ordered]@{
  checkedAt = [DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).ToString('o')
  target = 'svc.sel3.cloudtype.app:31579'
  dnsResolved = $false
  tcpConnected = $false
  socketCode = $null
  credentialsRead = $false
  databaseProtocolSent = $false
  mutationsAttempted = $false
  addressChecks = @()
}
$client = [Net.Sockets.TcpClient]::new()
try {
  $addresses = [Net.Dns]::GetHostAddresses('svc.sel3.cloudtype.app')
  $report.dnsResolved = $addresses.Count -gt 0
  $connection = $client.ConnectAsync('svc.sel3.cloudtype.app', 31579)
  if (-not $connection.Wait(5000)) {
    $report.socketCode = 'TimedOut'
  } else {
    $connection.GetAwaiter().GetResult() | Out-Null
    $report.tcpConnected = $client.Connected
  }
} catch {
  $cause = $_.Exception.GetBaseException()
  $report.socketCode = if ($cause -is [Net.Sockets.SocketException]) {
    $cause.SocketErrorCode.ToString()
  } else { 'CONNECTION_CHECK_FAILED' }
} finally {
  $client.Dispose()
}
if ($report.dnsResolved) {
  foreach ($address in @($addresses | Select-Object -First 3)) {
    foreach ($probePort in @(31579, 443)) {
      $probe = [Net.Sockets.TcpClient]::new($address.AddressFamily)
      $check = [ordered]@{ family = $address.AddressFamily.ToString(); port = $probePort; connected = $false; socketCode = $null }
      try {
        $pending = $probe.ConnectAsync($address, $probePort)
        if (-not $pending.Wait(3000)) { $check.socketCode = 'TimedOut' }
        else { $pending.GetAwaiter().GetResult() | Out-Null; $check.connected = $probe.Connected }
      } catch {
        $cause = $_.Exception.GetBaseException()
        $check.socketCode = if ($cause -is [Net.Sockets.SocketException]) { $cause.SocketErrorCode.ToString() } else { 'CONNECTION_CHECK_FAILED' }
      } finally { $probe.Dispose() }
      $report.addressChecks += [PSCustomObject]$check
    }
  }
}
$runtimePath = Join-Path $workspacePath '.runtime'
[IO.Directory]::CreateDirectory($runtimePath) | Out-Null
$json = $report | ConvertTo-Json
[IO.File]::WriteAllText((Join-Path $runtimePath 'db-connectivity.json'), $json + "`n", [Text.UTF8Encoding]::new($false))
Write-Output $json
