# Forest Agent 개인 시연 실행·종료 안내

## E3 실제 확인 — 노적봉공원 선택 조회

[E3 결과](PERSONAL_DEMO_SELECTED_LIVE_RESULT.md): E2 선택 화면에서 노적봉공원 실제 조회1회·대화67/메시지130·131·독립 SQL SUCCESS를 확인하고 서버를 종료했다. 기존 명령/세 장소 합계1회·실패/취소 후 재전송 금지·모니터링 비활성은 유지한다. 광교산 문장의 실제 모델 확인은 미완료다. 아래 “다른2문장 실제 미확인”은 E2 당시 이력이며 노적봉공원은 이번1회 범위에서 확인했다. URL 접속에는 별도 명시 기동이 필요하고 이번 결과가 추가 실제 요청/관측 자동 실행을 지시하지 않는다.

## E2 현재 화면 — 실제3곳 중 하나 선택

[E2 결과](PERSONAL_DEMO_PLACE_SELECTION_RESULT.md): 정식 개인 실행 명령은 그대로다. READY 후 /planner 실제 자료 모드에서 광교산 산림욕장·노적봉공원·칠보산 중 한 곳을 선택하고 준비된 문장으로 “실제 장소 조회”를 한 번 누른다. 기본은 칠보산이고 방문일 입력은 필요 없다. **세 장소 합계1회**이며 시도 후 선택/전송은 잠긴다. 실패/취소·초기화/날짜/모드 전환·새로고침으로 요청 권한을 복원하지 않는다. 모니터링은 비활성이다. E2는 로컬 응답으로 확인했고 다른2문장의 실제 Groq/DB 검증은 미확인이다. 아래 칠보산 고정 단일 문장 안내는 이전 버전 이력이다.

## E1 화면 개선 — 지정 문장이 기본 입력

[E1 결과](PERSONAL_DEMO_UI_RESULT.md) 이후 정식 개인 실행 명령은 그대로다. READY 후 /planner의 실제 자료 모드에서 기본 칠보산 문장과 “실제 장소 조회” 버튼을 확인하고 한 번 누른다. 입력을 직접 교체하지 않아도 되며 방문일은 필요 없다. 샘플 모드에서는 실제 자료 전환 안내/전송 차단이다. 실패/취소 후·대화 비우기/날짜 변경 후 추가 전송은 허용하지 않는다. 새로고침/다른 탭의 최종 한도는 서버가 판정한다. 모니터링은 비활성이다. 아래 문장 수동 교체 안내는 이전 UI 기준이다.

## 2026-12-16 권장 — 정식 Groq 개인 시연

[구현/수동 결과](PERSONAL_DEMO_LAUNCHER_RESULT.md)의 정식 실행기를 사용한다. 기존 Groq 키/모델을 로컬 .env에 준비한 뒤 입력 가능한 콘솔에서 실행한다. 기본 Provider/DB 파일은 그대로 유지하고 --provider groq를 프로세스에 명시한다.

```powershell
Set-Location D:\Projects\forest_agent
python scripts/run_personal_demo.py
python scripts/run_personal_demo.py --start --provider groq --env-file .env --ssl-mode disable
```

READY 후 http://127.0.0.1:5173/planner 를 연다. 실제 자료 모드에서 기존 입력을 **“칠보산이라는 이름의 등록된 숲 목록을 보여주세요.”**로 바꾸고 전송한다. 지정 입력/새 실제 대화1회만 허용되며 성공/실패 뒤 두 번째 요청은 차단된다. 임의 문장/샘플·일정 변경·수집/분석 요청은 이 시연 경계에서 지원하지 않는다. 저장 환경·목록/상세/대화 이력은 GET으로 읽는다.

종료는 콘솔 Enter 또는 입력EOF, 명시 --duration-seconds(최대1800)다. 자식 서비스가 종료되면 전체 세션도 정리한다. 최종 VERIFIED·cleanup의 stopped/treeStopped/jobHandleClosed/portReleased=true·chatRequestClaimed와 키/토큰 검출false를 확인한다. VERIFIED는 기동/정리 확인이고 chatRequestClaimed는 한도 소모 표시다. 실제 AI 성공은 화면 응답/저장 메시지와 따로 확인한다. 실제 조회는 대화/실행로그를 저장하며 취소/실패 후 자동 삭제/재전송하지 않는다. 모니터링은 기본 비활성, 오늘 관측claim은 보존한다. 검증 서버는 종료했다.

아래 run_readonly_demo.py는 AI 쓰기를 차단하는 기존 읽기 전용 대안으로 보존한다. 일반 npm dev/직접 Spring 주소는 이 전용 시연 경계와 다르며 공개 배포/인증은 포함하지 않는다.

## 2026-12-15 최신 — D4 종료 처리 보완

[D4 확인 결과](D4_READONLY_SHUTDOWN_RESULT.md): 기존 명령 그대로 실행한다. Windows CPython에서 각 서버를 소유 Job에 등록한 뒤 시작하며 Enter/명시 duration/입력 EOF로 종료한다. EOF는 더 이상 일반 실행 실패가 아니며 이번 실제 세 서버 시연에서 STDIN_EOF·VERIFIED/exit0·자체 포트 해제를 확인했다. 실제 서버 Enter/duration 반복과 물리 Ctrl+C는 이번에 재확인하지 않았고, 해당 분기는 DB 없는 사례로 확인했다.

최종 JSON의 cleanup에서 stopped/treeStopped/jobHandleClosed/portReleased=true·errorCode=null, logReadersStopped와 보호/모니터링 필드를 확인한다. PID는 소유 bootstrap PID이며 다른 프로세스를 PID/포트로 찾아 종료하지 않는다. Job 권한/할당 실패는 대상 실행 전에 차단한다. 자연 종료 대기 후 남은 Job은 강제 종료하므로 쓰기/운영 서버의 정상 종료 훅을 보장하는 실행기가 아니다. 자동 모니터링·환경 수집/쓰기·AI는 계속 제외한다. 아래 D3-D 자체 정리 실패 안내는 당시 이력이다.

## 2026-12-15 후속 — D3-D 저장 환경 상세 연결 완료

[D3-D 결과](D3D_SAVED_ENVIRONMENT_RESULT.md)대로 아래 공통 읽기 시연을 시작한 후 숲 찾기 → 자료 살펴보기에서 “저장된 환경 자료”를 확인한다. 기본10시가 저장 구간 밖이면 부재/가용 범위가 표시되며 “저장 예보 시작 시각 보기”를 누를 때만 조회 시각이 바뀐다. 재읽기는 DB SELECT이며 새 수집이 아니다. 오래됨·결측과 안전/실제 점수 미산출을 함께 안내한다. 샘플 분석 차단은 유지한다. 검증 서버는 종료했다.

이번 입력 콘솔이 EOF로 닫혀 실행기 자체 정리는 실패했고, 소유 자식 프로세스만 별도 종료한 뒤 포트 해제를 확인했다. 직접 시연에서는 입력 가능한 콘솔에서 실행하고 Enter 종료/정제 cleanup 결과를 확인한다. 중단 후 포트가 남으면 자동 재실행하거나 다른 사용자 프로세스를 종료하지 말고 해당 실행이 만든 PID인지 확인한다.

## 2026-12-15 후속 — D3-C 수집 완료

[D3-C 수집 전용 실행기](D3C_COLLECTION_RESULT.md)로 ID3 기상66/대기1을 저장·중복 확인했다. 이 실행기는 아래 웹 읽기 시연과 별개이며 기존 웹 JAR/공급원 키 제외 경계를 변경하지 않았다. 당시 화면 미연결은 후속 D3-D에서 해소됐다. 새 수집은 외부 요청/INSERT 작업이므로 이미 완료한 실행을 시연 때 자동 반복하지 않는다. 자동 모니터링은 비활성이다.

## 2026-12-15 후속 — 기본 JAR 재빌드 성공

[기본 JAR 후속 재빌드](d3b_rebuild_verification.json)가 성공해 D3-B의 소스/JAR 불일치가 해소됐다. 새 기본 JAR의 실제4개 매핑 바인딩을 DB 없이 확인했다. 아래 파일 잠금/재빌드 필요 안내는 이전 시점 이력이다. 이번에는 서버를 시작하지 않았으며 운영자가 공통 읽기 실행기로 시작할 때3곳 모두 신선도 정책 미설정 응답을 기대한다. 자동 비활성·실제 수집/저장 차단은 유지한다.

## 2026-12-15 후속 — D3-B 설정 반영

D3-B로 칠보 매핑을 소스에 반영했다. 새 JAR에서는3곳 모두 수집 차단 조건의 FRESHNESS_POLICY_NOT_CONFIGURED를 기대한다. 기존 기본 JAR는 잠금으로 갱신하지 못했으므로 운영자가 기존 콘솔에서 종료 후 [D3-B 안내](D3B_MAPPING_RESULT.md)대로 재빌드해야 한다. 소스/JAR 매핑이 다르면 읽기 실행기는 서버 기동 전 JAR_RESOURCES_OUTDATED로 중단한다. 이번에는 DB/서비스를 기동하지 않았고 아래 성공 결과는 이전 통합 확인 이력이다.

2026-12-15 KST | 현재 실제 장소 범위: **광교산 산림욕장·노적봉공원·칠보산 3곳**

[D2 결과](D2_RESULT.md) · [시연 대본](DEMO_SCRIPT.md) · [현재 검증/미결](RELEASE_STATUS.md)

## 현재 권장 경로 — 실제3곳 읽기 시연 (2026-12-15)

사용자가 Spring/DB 재진단과 통합 확인을 새로 승인했고 [읽기 통합 마감](READONLY_INTEGRATION_RESULT.md)을 완료했다. 이전 거절/통합 미확인 문구는 당시 이력이다. 현재 명령은 실제 DB 읽기·지도/상세·비교의 결측 표시와 세 서버 시작/종료를 확인한 경로이며 새 환경 수집·연구 계산·AI 추론/일정 저장은 제외한다.

```powershell
Set-Location D:\Projects\forest_agent
# 기본은 미리보기만 수행
python scripts/run_readonly_demo.py
# 기존 개발용 SSL 예외를 이 프로세스에 명시. 준비 후 Enter로 종료.
python scripts/run_readonly_demo.py --start --env-file .env --ssl-mode disable
# 준비 완료 이후 지정 시간 종료가 필요할 때
python scripts/run_readonly_demo.py --start --env-file .env --ssl-mode disable --duration-seconds 30
```

준비 완료 후 [연결 상태](http://127.0.0.1:5173/health)에서 두 서버 연결됨, [숲 찾기](http://127.0.0.1:5173/forests)에서 실제3곳/지도3마커를 확인한다. 세 곳을 비교에 넣으면 이름/출처와 신선도 설정 미준비 또는 칠보 기상 연결 미준비가 표시된다. 이는 의도한 수집 차단 조건이며 점수0/안전확인으로 바꾸지 않는다. 샘플 목록/raw 상세만 허용하고 샘플 분석·AI·내 일정/알림 요청은 차단하므로 해당 시연은 과거 기록으로 설명한다.

고정 포트는 Spring18081/FastAPI18083/Vite5173이다. 점유 시 중단하며 사용자 서비스를 종료하지 않는다. 현재 .env의 지정 DB 계정은 유지하고 외부 공급원 키/신선도 정책은 자식에게 전달하지 않는다. 내부 공유 토큰은 메모리에서만 생성한다. 지도 JS 키는 기존 Vite의 명시 로딩 동작을 사용한다. .env 자동 로딩이나 Provider/model 전환은 가정하지 않는다.

종료 후 정제 JSON의 VERIFIED·cleanup 세 항목 stopped/portReleased=true와 시작/종료 모니터링 false·trial DISABLED를 확인한다. 실패하면 정제 failureCode/exception 종류만 기록하며 원문 로그나 비밀값을 출력하지 않는다. 기존 사용자의 Ollama/IDE·모니터링 claim/STOP은 건드리지 않는다. 이 경로를 쓰려면 기존 JDK21/JAR·Python/.venv·Node/node_modules가 필요하며 설치/빌드는 자동 실행하지 않는다. 기본 SSL require이고 disable은 기존 승인된 개발 예외의 명시 선택이다.

아래 D2 오프라인 경로는 DB 연결이 필요 없는 대안으로 보존한다. 원래 일반 npm dev나 Backend 직접 포트로 경계를 우회하면 다른 읽기/쓰기 동작이 가능하므로 현재 읽기 시연에서는 위 공통 실행기와5173 주소를 사용한다.

## D2 당시 오프라인 경로 — 대안으로 보존

D2에서 확인한 기본 경로는 **DB 없는 Frontend 오프라인 리허설**이다. 화면 시작·오류/빈 상태·종료를 확인한다. 실제 장소/샘플 데이터·지도·연구 수치·AI 결과를 새로 제공하는 모드가 아니다. 실제3곳은 마지막 DB 검증의 개발 범위이며 이 실행의 화면에서3곳이 조회됐다는 뜻이 아니다.

기존 통합 시작 예시는 전체 조합이 검증되지 않았고 D1에서 Spring 기동 실패·진단 재실행 거절이 발생했다. 기존 예시를 현재 권장 실행 절차에서 제거했다. D2는 그 DB 기동/진단을 재시도하거나 거절을 우회하지 않는다. 실제 서버 기반 시연은 아래 별도 준비 조건을 충족한 후 진행한다.

## 오프라인 리허설 시작

Windows·PowerShell7.2 이상·기존 Node/Vite 설치를 사용한다. 프로젝트 루트에서 실행한다. 다른 폴더에서는 루트로 먼저 이동한다.

```powershell
Set-Location D:\Projects\forest_agent
# 미리보기: 프로세스·HTTP·환경파일 로딩 없음
pwsh -NoProfile -File scripts/Invoke-DemoRehearsal.ps1

# 시작: 준비 후 같은 콘솔에서 Enter를 누르면 종료
pwsh -NoProfile -File scripts/Invoke-DemoRehearsal.ps1 -Start
```

준비 완료가 출력된 뒤 [로컬 화면](http://127.0.0.1:5173/)을 연다. 준비 완료는 실행마다 생성한 세션 식별자 일치·루트200·차단 API503을 확인한 결과다. Backend/DB/LLM/모니터링 준비 완료라는 뜻이 아니다. 식별자는 인증 토큰으로 사용하지 않는다.

|옵션|의미|
|---|---|
|생략|NOT_STARTED·EXPLICIT_START_REQUIRED 미리보기만 반환|
|-Start|Frontend 한 프로세스만 시작. 자동 브라우저 열기 없음|
|-DurationSeconds 10|준비 완료 이후10초 후 소유 프로세스 종료. 생략/0은 Enter 대기|
|-Port 5174|운영자가 명시한 다른 loopback 포트. 자동 포트 전환 없음|
|-StartupTimeoutSeconds 30|준비 대기 상한, 기본30초·허용5~60초|

```powershell
# 짧은 시작/종료 확인
pwsh -NoProfile -File scripts/Invoke-DemoRehearsal.ps1 -Start -DurationSeconds 10
```

실행기는 기존 frontend/node_modules를 사용한다. 누락이면 EXISTING_RUNTIME_REQUIRED로 종료하며 설치/다운로드·다른 Node/Provider 자동 전환은 하지 않는다. PATH에서 반환된 첫 Node 실행 파일만 사용한다. D2 확인 환경은 Node v24.22.1이다.

## 이 모드에서 확인하는 화면

1. 개요: 조회 실패 안내와 OFFLINE_REHEARSAL 코드가 표시된다. 등록 수량은 미확인이다.
2. 숲 찾기: 오프라인 안내·재조회 경로를 확인한다. DB 장소나 가짜3곳을 만들어 보여주지 않는다.
3. 자료 비교: 선택0/3·빈 상태 안내를 확인한다.
4. 샘플 모드 전환: 시연 날짜/모드 안내를 확인할 수 있지만 연구 차트/추천 성공을 주장하지 않는다.

frontend/vite.rehearsal.config.ts가 .env 파일 로딩을 끄고 API 주소를 로컬 /api로 고정한다. 지도 JS 키도 빈 값으로 고정한다. 실행기의 자식 환경은 OS 실행 필수 항목만 선택하며 DB/API/LLM 비밀값과 기존 VITE_API_BASE_URL을 상속하지 않는다. /api와 /internal의 모든 메서드는503 OFFLINE_REHEARSAL을 반환한다. upstream proxy·샘플 fixture·SQL·타이머를 만들지 않는다. 일반 frontend/vite.config.ts와 Backend 설정에는 영향을 주지 않는다.

**오프라인 차단503은 의도된 응답이다.** /api/monitoring/status도 차단된다. 이 화면/결과로 Spring의 enabled/executionAllowed/timerRegistered나 공급원 요청0을 새로 확인했다고 설명하지 않는다. 이 모드에서는 Spring 자체를 시작하지 않는다.

## 종료와 실패 처리

- 준비 후 같은 콘솔에서 Enter를 누른다. 또는 지정 시간이 지나면 종료한다. 소유 Node와 하위 프로세스만 종료하고 정제된 JSON을 출력한다.
- status=VERIFIED·stage=COMPLETE·stopped=true·portReleased=true와 종료코드0을 확인한다. 이는 오프라인 시작/종료 확인 결과다.
- PORT_ALREADY_IN_USE면 자식/HTTP 요청을 시작하지 않는다. 기존 Ollama/IDE/서버를 종료하지 않고, 필요한 경우 운영자가 다른 포트를 명시한다.
- CHILD_EXITED·STARTUP_TIMEOUT·SESSION_MISMATCH 등은 실패다. 준비 상태를 정상으로 주장하지 않는다. 원문 자식 로그/환경값을 출력·저장하지 않는다.
- CLEANUP_UNCONFIRMED는 소유 프로세스 종료나 loopback 포트 반환을 확인하지 못했다는 뜻이다. 출력된 소유 PID를 확인하고 원래 실행 콘솔을 사용한다. 포트만 보고 모든 java/node/python 프로세스를 일괄 종료하지 않는다.
- Ctrl+C는 finally 정리를 시도하지만 D2에서 별도 검증하지 않았다. 콘솔 강제 종료·OS 종료는 정리 보장이 없으므로 Enter/지정 시간 종료를 권장한다.

.env·계정/비밀번호·OS 영구 환경·연구/모니터링 설정·.runtime/monitoring의 claim/STOP을 바꾸거나 지우지 않는다. 일정ID12는 마지막 확인의 SCHEDULED/version0·2026-12-16 10~11시다. 취소/재등록·기간 변경 권한은 이 안내에 포함되지 않는다.

## 실제 서버 시연을 다시 준비할 때

다음은 운영자가 검토할 조건이며 **D2에서 실행한 명령이 아니다**. Spring/DB 진단 재시도는 기존 거절 이후 새 명시 승인이 필요하다. 단순히 다음 개발을 요청했다는 이유로 재개하지 않는다.

|대상|기존 실행기/필요 조건|확인 후 진행할 기준|
|---|---|---|
|Spring|scripts/Invoke-Step12Server.ps1의 Service Spring·SpringProfile db. 지정 forest_agent DB와 기존 .env 계정. 기본 SSL require, 승인된 개발 예외에만 SslMode disable 명시|JDK21·현재 JAR·ddl-auto=validate/sql init never·공급원 비밀/신선도 옵션 제외·비활성 설정과 준비 실패 원인 진단 승인|
|FastAPI|동일 실행기의 Service Ai. 기존 LLM_PROVIDER=ollama와 명시 OllamaModel gemma4:e2b|기존 Python3.12/.venv·동일 내부 토큰·주소. Provider/model 자동 전환·다운로드 없음. 새 추론/로그 쓰기는 별도 범위|
|Frontend|일반 frontend/vite.config.ts. 기본 /api→8080·카카오 JS 도메인/키|실제 조회/쓰기 경계부터 확정. 현재 오프라인 설정으로 API/지도 성공을 검증할 수 없음|
|공통|기본 Spring8080/FastAPI8000/Vite5173. 과거 STEP14/칠보 확인은18081/18083/5173|포트 점유 확인·같은 INTERNAL_API_TOKEN·프로세스별 환경 선택·시간 제한 준비 확인·소유 PID 정리|

Spring/Python은 .env를 자동 로딩하지 않는다. 기존 실행기에 EnvFile 경로를 명시하며, 두 서버가 동일 토큰을 받도록 한다. .env에 비어 있지 않은 토큰이 있으면 기존 실행기가 그 값을 우선 사용하므로 다른 임시 토큰 주입과 혼용하지 않는다. 비밀값은 명령 인자/로그/스크린샷·커밋/Drive에 넣지 않는다.

FOREST_MONITOR_ENABLED=false·FOREST_MONITOR_PROPOSALS_ENABLED=false·FOREST_REPLAN_DEMO_ENABLED=false를 유지하고 실행창/주기/claim 활성 옵션을 상속하지 않는다. 정상 기동 후 모니터링 상태를 시작/종료에 읽고 비활성·타이머 미등록을 확인해야 통합 검증에 기록할 수 있다. health의 설정 있음은 DB/LLM 실제 요청 성공을 대신하지 않는다.

자동 모니터링 비활성만으로 조회의 저장 부작용이 없어지지는 않는다. 실제 상세의 forecast·비교의 analysis는 환경 수집/분석 저장을, 샘플 상세도 분석 저장/캐시를, AI 요청은 세션/메시지/로그 저장을 일으킬 수 있다. 따라서 DB 기반 목록/raw 상세·지도만 허용하는 경계부터 따로 정하고, 샘플 계산/AI/일정 시연은 구체 요청/쓰기 상한 승인 후 추가한다. 변경/취소·평가·제안/알림 읽음 버튼은 누르지 않는다.

실제3곳/샘플1의 마지막 DB/지도 증거는 [칠보 등록](CHILBO_REGISTRATION_RESULT.md), D1의 결측·부분 실패와 지도/반응형은 [주입 응답 수동 확인](D1_RESULT.md), 샘플 연구/AI 수치는 [STEP14](STEP14_RESULT.md)의 과거 결과다. 현재 상태·회신/안전·연구 운영 승인으로 확대하지 않는다.

## 소스만 복원한 환경

기존 환경에서는 설치를 반복하지 않는다. 아래는 별도 설치 작업의 참고이며 D2에서 실행하지 않았다.

```powershell
npm --prefix frontend ci
python -m venv ai-server/.venv
./ai-server/.venv/Scripts/python.exe -m pip install -r ai-server/requirements.txt
./backend/gradlew.bat -p backend bootJar -x test
npm --prefix frontend run build
```

고정 버전/지원 환경은 [DEPENDENCIES](DEPENDENCIES.md)를 따른다. 자동 테스트·스타일 검사·CI/CD를 추가하지 않는다. 소스 ZIP에는 node_modules/.venv/JAR/.env가 없으므로 백업 복원을 곧 실행 준비 완료라고 주장하지 않는다.
