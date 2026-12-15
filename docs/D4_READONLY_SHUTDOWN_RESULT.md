# D4 — 읽기 시연 종료 보완 결과

2026-12-15 KST · 승인된 [D4 계획](D4_READONLY_SHUTDOWN_PLAN.md) 구현·수동 확인 완료

콘솔 입력 EOF를 일반 기동 실패로 처리하던 경로를 종료 요청 STDIN_EOF로 분리했다. 이번 실제 읽기 시연은 **한 번 기동 → 저장 API/화면 확인 → 입력 파이프 EOF → 자체 정리 → VERIFIED/exit0**로 끝났다. 외부 taskkill이나 관리자 실행으로 정리를 보완하지 않았다. 새 수집/DB 쓰기·LLM·자동 활성화는 없다.

## 변경과 경계

- run_readonly_demo.py는 ENTER/DURATION_ELAPSED/STDIN_EOF/INTERRUPTED 및 기동 중 중단을 구분하고, 기동/검증 실패와 정리 결과를 별개로 보존한다. 정리 성공만으로 기동 실패를 VERIFIED로 바꾸지 않는다.
- readonly_processes.py는 **Windows 전용**이다. 대기용 CPython 프로세스를 먼저 만들고 Job 등록 성공 후 파이프 GO를 보내 실제 프로그램 실행을 허용한다. 등록 전에는 대상/자손을 실행하지 않는다. 보유 Popen 핸들로 등록하며 PID 재조회/전체 프로세스 열거/포트 기반 종료를 사용하지 않는다. 보고 PID는 서버를 감싼 소유 bootstrap PID다.
- 각 Job에 KILL_ON_JOB_CLOSE를 설정하고 breakaway는 허용하지 않는다. 종료 시 자연 종료를 짧게 기다린 후 남은 소유 Job을 종료하고, 활성 프로세스0·root 종료·Job 핸들 닫힘·로그 스레드 종료·포트 해제를 각각 확인한다. 종료 API 실패는 명시 실패다. 이 경로는 숨김 Windows 프로세스의 **강제 종료**이며 Java/Python의 정상 종료 훅 실행을 보장하지 않는다. 쓰기/운영 서버용 종료기로 확대하지 않는다.
- [Microsoft Job Objects](https://learn.microsoft.com/en-us/windows/win32/procthread/job-objects) 및 [AssignProcessToJobObject](https://learn.microsoft.com/en-us/windows/win32/api/jobapi2/nf-jobapi2-assignprocesstojobobject)의 자식 상속/중첩 Job·권한 제약을 대조했다. 권한/그룹 할당 실패 시 target 시작을 차단한다. WMI로 새 프로세스를 만드는 등 별도 생성 방식에 대한 일반적인 격리 도구로 주장하지 않는다.
- D3-C 역사적 JSON은 보존했다. 새 [D4 고정 해시](d4_readonly_runtime_review.json)의 launcher/helper 조합만 수집 래퍼에서 추가 인정하고, 다른 공급원/Store/매핑 해시는 원래대로 검사한다. 런타임 해시 자동 승인/수집 정책 변경이 아니다.
- .env·계정/SSL 기본값·키 whitelist·매핑·연구/분석·Backend/Frontend API 및 사용자 .gitignore/Wrapper/bin은 변경하지 않았다. 의존성/DDL/자동 테스트·스타일 검사/CI는 추가하지 않았다.

## 실제 확인

|영역|실제 결과|
|---|---|
|구문/import|두 Python 소스 AST 파싱, 직접 실행/모듈 실행 기본 preview 모두 NOT_STARTED. Validate로 PowerShell 실제 구문/실행 확인|
|DB 없는 종료|3단계 bootstrap/자식/손자와 임시 포트로 Enter·1초 duration·EOF·주입 KeyboardInterrupt 후 treeStopped/stopped/핸들/포트 정리. 중복 close 결과 동일|
|부분 실패|이미 종료된 exit7 자식, 두 소유 트리 중 하나 exit9로 CHILD_EXITED를 유발한 부분 기동 시나리오의 정리 확인|
|소유권 실패|Job 할당 실패를 주입했을 때 target marker 미생성. 별도 포트 fixture가 다른 Job 정리 후에도 생존|
|부모/종료 실패|fixture supervisor를 강제 종료한 후 Kill-on-close로 손자 포트 해제. TerminateJobObject 실패 주입은 OWNED_TREE_TERMINATION_FAILED/treeStopped=false로 보수적 실패 보고, CloseHandle 후 실제 fixture 포트 해제|
|사전 차단|1801초 옵션 exit2, 잘못된 대상 env TARGET_REJECTED/자식0, 고정5173 점유 시 PORT_ALREADY_IN_USE/자식0. 해당 사전 차단은 DB/공급원 접근 없음|
|해시|원본 승인 launcher와 D4 승인 조합 Validate 성공/DB0. 임시 복사본의 미승인 launcher/helper/매핑은 REVIEWED_SOURCE_CHANGED·자식0|
|실제 시연|Spring/FastAPI/Vite READY, 내부 인증6건 기대401/401/404. 실제3곳 saved GET 모두200: 1/2는 선택 구간 MISSING, 3은3슬롯/대기 STORED|
|화면|칠보 기본10시 부재·가용 범위, 명시 버튼15시 이동·15/16/17시 예보, 호매실 관측·KST/출처/점수 미산출, 저장 자료 재읽기 확인|
|EOF 정리|실제 입력 파이프를 닫아 STDIN_EOF. 3개 Job 모두 stopped/treeStopped/jobHandleClosed/portReleased=true, 종료 API 성공·errorCode=null·로그 스레드 종료, 최종 VERIFIED/exit0|
|비활성/보호|시작/종료 enabled/executionAllowed/timerRegistered=false, trial DISABLED/카운터0, 보호파일/부모환경 불변, 내부 토큰 로그검출 없음|
|DB 전후|별도 Inspect SELECT의 칠보 기상66·대기1, 선택 컬럼/ID 지문 전후 동일. 실제 수집 Service 호출0. Inspect 컨텍스트/자식 정상 종료|

[정제 검증](d4_readonly_shutdown_verification.json)에 상세 결과를 보관한다. 처음 해시 수동 확인 도구가 거부 응답의 reason 대신 failureCode를 읽어야 하는데 잘못 비교해 중단됐고, 도구만 고쳐 다시 확인했다. 실제 미승인 파일은 처음부터 차단됐다. 임시 프로그램/변조 복사본/로그는 .runtime에만 있고 커밋/백업하지 않는다.

## 한계와 사용 방법

물리 콘솔 Ctrl+C 입력은 실행하지 않았다. KeyboardInterrupt는 주입 확인이며 실제 서버는 EOF 종료만 확인했다. 실제 서버의 Enter/duration 반복 기동, 다른 Windows/Python 버전·OS 작업 객체 제약·모든 종료 API 장애/반복 인터럽트는 미확인이다. 세 서버에 새 빌드는 필요하지 않아 Java/Frontend 빌드는 반복하지 않았다. 전체 DB 감사·저장량/쿼터 검토·새 공급원 수집·AI·일정 쓰기도 하지 않았다.

기존 [실행 안내](DEMO_RUNBOOK.md)의 명령은 유지된다. 입력 콘솔 Enter, 입력이 닫히면 EOF, 또는 명시 duration으로 종료한다. Windows CPython과 기존 설치 런타임이 필요하며 Job 소유권 확보가 안 되면 중단한다. 보고서에서 status 외 cleanup의 treeStopped/핸들/포트 및 보호/모니터링 필드도 확인한다. 실패 시 포트의 다른 사용자 프로세스를 종료하지 않는다. 검증 서버/탭은 종료했다.

현재3곳 저장 자료 읽기와 실행기 EOF 정리는 확인된 범위에서 마감했다. 실제 연구 운영·안전/수종/운영자료·공개 인증/배포·자동 모니터링은 별도이며 자동 진행하지 않는다. Drive/자료요청은 보류한다.
