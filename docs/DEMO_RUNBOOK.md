# Forest Agent 개인 시연 실행 안내

2026-12-14 KST. [최종 상태/미결](RELEASE_STATUS.md) · [시연 대본](DEMO_SCRIPT.md) · [실제 통합 확인](STEP14_RESULT.md).

이 안내는 현재 구현과 기존 실행기 소스를 대조해 작성했다. STEP15에서 새 기동/DB/AI 요청을 실행하지 않았다. 아래의 운영자용 시작 예시는 구문만 확인했으며, 조합 전체를 이번에 실행한 결과는 아니다. 실제 기동·인증·샘플/화면 확인 증거는 STEP14의18081/18083/5173 세션이다.

## 환경과 산출물

|항목|기준|
|---|---|
|작업 폴더|D:\Projects\forest_agent|
|실행 환경|Windows·PowerShell7.2 이상, JDK21, Node24, Python3.12. 정확한 고정 의존성은 [DEPENDENCIES](DEPENDENCIES.md)|
|설치/빌드|Frontend package-lock.json, Python requirements.txt, Gradle Wrapper8.14.3/Boot3.5.16. STEP14에서 빌드/기동 확인. 최신 버전으로 무단 갱신하지 않음|
|필수 로컬 산출물|backend/build/libs/forest-agent-0.1.0.jar, ai-server/.venv, frontend/node_modules. 소스 ZIP에는 포함하지 않음|
|DB|지정 Cloudtype forest_agent만·기존 .env 계정 그대로·JPA validate. DB/테이블/계정 재생성이나 seed 재실행 없음|
|모델|기존 Ollama·설치된 gemma4:e2b를 명시. Provider/model 자동 전환·다운로드 없음|
|기본 포트|Spring8080 / FastAPI8000 / Vite5173, 모두127.0.0.1. 점유 시 기존 사용자 프로세스를 종료하지 않음|

처음 소스만 복원한 환경의 설치/빌드 명령은 다음과 같다. 이번 STEP15에서 설치/다운로드하지 않았으며 다른 PC/OS의 동일 재현을 보장하지 않는다. 기존 환경에서는 설치를 반복하지 않는다.

```powershell
# 프로젝트 루트에서, 해당 산출물이 없는 경우에만 수동 수행
npm --prefix frontend ci
python -m venv ai-server/.venv
./ai-server/.venv/Scripts/python.exe -m pip install -r ai-server/requirements.txt
./backend/gradlew.bat -p backend bootJar -x test
npm --prefix frontend run build
```

자동 테스트·스타일 검사·CI/CD 명령은 추가하지 않는다. 기존 .editorconfig와 고정 버전을 유지한다. 소스 백업에서 .env가 없다고 예시 비밀번호/다른 DB로 실행하지 않는다.

## 환경변수 준비

Spring/Python은 .env를 자동으로 읽지 않는다. 기존 실행기는 `-EnvFile .env`라는 명시 경로의 허용 키만 선택한다. 비밀값을 채팅/명령 인자/로그/스크린샷에 넣지 않으며 루트 .env.example은 사용자 삭제 상태를 유지한다.

|구분|필요한 키/처리|
|---|---|
|Spring|DB_HOST/PORT/NAME/USERNAME/PASSWORD, 필요 시 DB_SSL_ROOT_CERT, AI_SERVER_URL. db 프로필/지정 DB/ddl-auto=validate|
|FastAPI|LLM_PROVIDER=ollama, OLLAMA_BASE_URL, 실행 시 OLLAMA_MODEL=gemma4:e2b 명시. Spring 내부 읽기 주소는 기본8080|
|공통 인증|동일한 비어 있지 않은 INTERNAL_API_TOKEN을 두 자식에 제공. 준비A 인증기는 확인 후 종료하므로 앱을 계속 실행하는 도구가 아님|
|지도|VITE_KAKAO_MAP_JS_KEY는 공개 브라우저용 키. Frontend 설정의 비어 있지 않은 값 우선, 루트 설정의 해당 키만 fallback. REST 키를 대입하지 않음|
|Frontend API|기본/api→Vite proxy8080. VITE_API_BASE_URL을 다른 서버로 설정하면 그 서버를 사용하는 것이므로 대상 대조 필요|
|자동 실행 차단|FOREST_MONITOR_ENABLED=false, FOREST_MONITOR_PROPOSALS_ENABLED=false, FOREST_REPLAN_DEMO_ENABLED=false. interval/실행창/claim 설정을 상속하지 않음|

DB_SSL_MODE의 기본은 require다. 기존 개발 예외를 사용하는 개인 시연에만 `-SslMode disable`을 명시한다. 계정/비밀번호·OS 영구 환경·.env를 이 안내 때문에 변경하지 않는다. 신선도 옵션 `-EnvironmentReferencePolicy`는 실제 환경 참고 연결용이며, STEP14 샘플 재현 명령에 추가하지 않는다.

## 시작 예시 — 한 부모 콘솔에서 공유하고 종료하기

다음 블록은 세 자식의 환경을 분리하고 메모리의 임시 토큰을 공유한다. 기존 .env에 비어 있지 않은 INTERNAL_API_TOKEN이 있으면 기존 실행기가 두 서버에서 그 값을 우선 사용한다. 공란이면 주입한 임시 값이 유지된다. 토큰값은 어느 경우도 출력하지 않는다. 이미 다른 토큰/서버가 사용 중이면 덮어쓰지 않고 기존 세션의 실행 방식을 먼저 확인한다.

자식은 숨김으로 시작하고 로그는 메모리에만 캡처한다. Enter로 끝내면 이 블록이 만든 프로세스 트리만 종료한다. 강제로 부모 콘솔을 닫으면 finally 정리가 보장되지 않으므로 정상 종료를 사용한다.

```powershell
$ErrorActionPreference = 'Stop'
$demoRoot = 'D:\Projects\forest_agent'
$demoOwned = [Collections.Generic.List[object]]::new()
$demoToken = $null
try {
  foreach ($port in @(8080, 8000, 5173)) {
    $socket = [Net.Sockets.TcpClient]::new()
    try {
      if ($socket.ConnectAsync('127.0.0.1', $port).Wait(200) -and $socket.Connected) {
        throw 'PORT_ALREADY_IN_USE'
      }
    } catch [AggregateException] {
      # A refused connection means there is no TCP listener at this check.
    } finally { $socket.Dispose() }
  }
  foreach ($file in @('AGENTS.md', '.env', 'scripts/Invoke-Step12Server.ps1',
      'backend/build/libs/forest-agent-0.1.0.jar', 'ai-server/.venv/Scripts/python.exe',
      'frontend/node_modules/vite/bin/vite.js')) {
    if (-not (Test-Path -LiteralPath (Join-Path $demoRoot $file))) { throw 'LOCAL_RUNTIME_REQUIRED' }
  }
  $demoToken = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
  $pwshPath = (Get-Command pwsh -CommandType Application | Select-Object -First 1).Source
  $nodePath = (Get-Command node -CommandType Application | Select-Object -First 1).Source
  $serverScript = Join-Path $demoRoot 'scripts/Invoke-Step12Server.ps1'
  $envPath = Join-Path $demoRoot '.env'
  $jobs = @(
    @{ Name='FastAPI'; File=$pwshPath; Args=@('-NoProfile','-File',$serverScript,
        '-Service','Ai','-EnvFile',$envPath,'-OllamaModel','gemma4:e2b') },
    @{ Name='Spring'; File=$pwshPath; Args=@('-NoProfile','-File',$serverScript,
        '-Service','Spring','-EnvFile',$envPath,'-SpringProfile','db','-SslMode','disable') },
    @{ Name='Vite'; File=$nodePath; Args=@((Join-Path $demoRoot 'frontend/node_modules/vite/bin/vite.js'),'frontend') }
  )
  foreach ($job in $jobs) {
    $info = [Diagnostics.ProcessStartInfo]::new()
    $info.FileName = $job.File
    $info.WorkingDirectory = $demoRoot
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $info.Environment.Clear()
    foreach ($name in @('SystemRoot','SystemDrive','WINDIR','PATH','PATHEXT','TEMP','TMP',
        'USERPROFILE','APPDATA','LOCALAPPDATA','PROGRAMDATA','COMSPEC','JAVA_HOME','OS',
        'PROCESSOR_ARCHITECTURE','NUMBER_OF_PROCESSORS')) {
      $value = [Environment]::GetEnvironmentVariable($name, 'Process')
      if ($null -ne $value) { $info.Environment[$name] = $value }
    }
    if ($job.Name -ne 'Vite') { $info.Environment['INTERNAL_API_TOKEN'] = $demoToken }
    $info.Environment['FOREST_MONITOR_ENABLED'] = 'false'
    $info.Environment['FOREST_MONITOR_PROPOSALS_ENABLED'] = 'false'
    $info.Environment['FOREST_REPLAN_DEMO_ENABLED'] = 'false'
    if ($job.Name -eq 'Vite') { $info.Environment['VITE_API_BASE_URL'] = '/api' }
    foreach ($argument in $job.Args) { $info.ArgumentList.Add($argument) }
    $process = [Diagnostics.Process]::new()
    $process.StartInfo = $info
    if (-not $process.Start()) { throw 'CHILD_START_FAILED' }
    $entry = @{ Name=$job.Name; Process=$process;
      Stdout=$process.StandardOutput.ReadToEndAsync(); Stderr=$process.StandardError.ReadToEndAsync() }
    $demoOwned.Add($entry)
    Write-Host ($job.Name + ' PID ' + $process.Id)
  }
  Write-Host '연결 상태를 확인하고, 종료할 때 이 콘솔에서 Enter를 누르세요.'
  [void](Read-Host)
} finally {
  foreach ($entry in $demoOwned) {
    try {
      if (-not $entry.Process.HasExited) { $entry.Process.Kill($true) }
      if (-not $entry.Process.WaitForExit(10000)) { throw 'CHILD_STOP_UNCONFIRMED' }
      $entry.Process.StartInfo.Environment.Clear()
      $entry.Process.Dispose()
    } catch {
      Write-Warning ($entry.Name + ': cleanup unconfirmed; inspect the owned PID and port')
    }
  }
  $demoToken = $null
}
```

이 예시에는 STEP14 임시 요청 경계나 AI 요청 수 제한이 들어 있지 않다. 실제 목록→샘플 상세/비교→샘플 추천→일정/알림 읽기만 수행하고, 저장/수정/취소·평가·제안/읽음 버튼을 누르지 않는다. 실제 상세/분석은 자동 공급원 호출/스냅샷 저장이 발생할 수 있으므로 이 제한 시연에서 열지 않는다.

## 연결 확인과 시연

브라우저는 `http://127.0.0.1:5173/health`에서 두 서버 연결됨을 확인한 뒤 [시연 대본](DEMO_SCRIPT.md)을 따른다. health의 LLM 설정 있음은 실제 추론 성공을 뜻하지 않는다. 시작이 오래 걸리면 최대60초 안에 연결을 확인하고 자식이 종료됐거나 준비되지 않았으면 정상 종료한다. 원문 로그를 채팅/문서에 붙여 넣지 않고 정제된 오류/미확인으로 남긴다.

기존 실행기를 개별 터미널에서 사용할 수도 있지만 동일 토큰·주소·비활성 환경을 별도로 맞춰야 한다. 이 안내의 기본8080/8000과 STEP14 증거의18081/18083을 섞지 않는다. 이번 단계에서 기동 예시의 정상 실행이나 DB 통합을 새로 확인한 것은 아니다.

## 종료와 보존

정상 종료 후 생성한 PID가 멈췄는지,8080/8000/5173이 해제됐는지 확인한다. 기존 사용자 Ollama/IDE·다른 서비스는 종료하지 않는다. .env·계정/비밀번호·연구/모니터링 설정을 바꾸거나 `.runtime/monitoring`의 claim/STOP을 지우지 않는다.

시연이 남긴 샘플 대화/로그는 임의 삭제하지 않는다. 일정ID12의12/16 10~11시가 지나도 이 안내가 취소/기간변경/재등록 승인이 되는 것은 아니다. 자동 관측도 별도 R2 승인 전에는 실행하지 않는다.
