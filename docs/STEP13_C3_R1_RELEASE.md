# C3 R1 기본 비활성 릴리스 구현·수동 확인

2026-12-11 KST. 시작 커밋 `2e738588ff751c9c370bc82e1a28a55f5e09e05f`.

사용자 승인: “네, R1 기본 비활성 릴리스 구현과 수동 확인 진행해주세요. 자동 모니터링은 활성화하지 마세요.”

R1은 조건부 실행 코드를 준비하는 단계다. **이번에는 기본 비활성을 유지했고 실제 타이머·자동cycle·DB/공급원 호출·관측 저장을 실행하지 않았다.** R0에서 제외한 저장량 산정·실제 일정 저장 정책 검토를 재개하지 않았다. 연구·방문·저장 정책과 Provider/모델은 유지한다.

## 구현

|영역|구현 내용|
|---|---|
|설정/Gate|MonitoringSettings에 필수 입력 검증. 기본 enabled=false, proposals-enabled는 false만 허용. 비활성 interval 지정은 기존대로 거부. Spring이 검증된 Trial을 연결하기 전 Gate 닫힘|
|조건부 타이머|db 프로필·명시 enabled=true일 때만 MonitoringScheduler Bean 생성. ApplicationReady 이후 등록·즉시 실행 없음·명시 첫 지연과 fixedDelay. 이번에는 해당 Bean/실행을 등록하지 않음|
|시험 상태/상한|MonitoringTrial의 PREPARED/WAITING/RUNNING/STOPPED/COMPLETED/EXPIRED와 기본 DISABLED. 시작한 cycle 횟수·종료시각·중지·시험 전체 HTTP/예약행수 누적 제한|
|공급원 예산|기상/대기 각각 cycle/시험 상한, 전체 cycle/시험 상한. 시험별 공급원 한도는 명시한 일일 잔여량 이하만 허용. 페이지·실패 시도도 계수, 자동 재시도0|
|대상|승인된 plan-ids를 SQL IN 조건으로 먼저 제한한 뒤 실제/SCHEDULED/미래·keyset/limit+1 선정. 평가 전 최신 버전/상태와 기존 최종 근거 재검사 유지|
|중지 전달|cycle/일정·HTTP 시작/응답 후·분석/최종 저장 경계에 시험 중지/종료 검사를 연결. 오류 발생 시 다음 대상·다음 cycle 보류. 조건/안전 UNKNOWN을 안전으로 바꾸지 않음|
|상태/화면|기존 상태 GET에 trial 상태·다음 예정/종료·누적 시도/예약행/중지사유 추가. 비활성 고정값 대신 실제 메모리 상태 사용. 순수 표시부를 분리해 DB 없이 확인. 새 시작/중지 API·UI 버튼/폴링 없음|

한 번의 cycle과 시험 전체 예산은 별도다. 예약행수는 실제 신규 INSERT 수가 아니며 실패/중복에서도 보수적으로 소모된다. 누적량을 DB에 새로 저장하지 않는다. 기존 수동 호출의 재시도/평가·C2-B 명시 가상 시연은 유지한다.

## R2에서만 필요한 명시 입력

아래는 설정 계약이며 실행 예제나 승인값이 아니다. `forest.monitor.` 접두어 아래 모두 명시한다. 기본 운영 숫자를 추가하지 않았다.

|분류|필수 설정|
|---|---|
|실행 범위|enabled, approval-reference, workspace, plan-ids|
|기간|starts-at, ends-at, initial-delay-ms, interval-ms, max-cycles|
|cycle 예산|targets-per-cycle, cycle-ms, plan-ms, storage-reserve-ms, http-attempts-cycle, snapshot-rows-cycle, analysis-rows-cycle, log-rows-cycle|
|공급원 예산|weather-http-attempts-cycle, air-http-attempts-cycle, weather-http-attempts-trial, air-http-attempts-trial, weather-daily-remaining, air-daily-remaining|
|시험 전체|http-attempts-trial, snapshot-rows-trial, analysis-rows-trial, log-rows-trial|

추가로 db 단독 프로필/개인 loopback·지정 forest_agent·JPA validate·가상시연 비활성, 기존 내부 토큰·공급원 키, 기존 신선도10/240/120을 확인한다. 키는 존재 여부만 검사하고 출력하지 않는다. 일일 잔여량은 포털과 다른 앱 사용량을 확인한 입력이어야 하며 코드는 입력의 진위를 인증하지 않는다. approval-reference도 사용자 승인의 기술적 인증수단이 아니다.

실행 시작은 미래 시각·오늘 KST이고 종료는 같은 KST 날짜 안이어야 한다. 숫자는 양수, cycle 최대1시간·일정 시간은 cycle 이하·저장 여유는 일정 시간 미만, 대상/최대cycle은1~100이다. 이 범위는 코드 방어 경계이며 실제 운영 권고량이 아니다. R0에서 남은 계정별 쿼터·실제 적격 대상/저장 허용·예약행 상한 미확인을 해결했다고 간주하지 않는다.

## 중복·중지·재시작

명시 실행 때만 승인된 workspace 아래 `.runtime/monitoring/process.lock`의 OS 파일락과 `YYYY-MM-DD.claimed` 파일을 만든다. 날짜 파일은 CREATE_NEW로 한 번만 생성하고 종료/실패/충돌 후에도 보존한다. 같은 작업 폴더의 같은 KST 날짜 재기동은 거부하며 재개/삭제/초기화 도구는 제공하지 않는다. 기본 비활성에서는 폴더/락/날짜파일을 만들지 않는다.

같은 폴더의 파일락은 로컬 중복 프로세스를 막고 기존 JVM 락은 cycle 중첩을 막는다. 다른 PC/복제 폴더·수동 파일 삭제를 통제하는 분산 락이나 위변조 방지는 아니다. 해당 실행 범위는 단일 개인 작업 폴더로 한정한다. 일일 잔여량보다 작은 시험 상한과 당일 재실행 거부를 함께 적용하지만 다른 앱의 동시 사용량은 제어하지 않는다.

실행 중 `.runtime/monitoring/STOP` 존재를 별도 제어 작업(1초 간격)과 작업 경계에서 확인한다. 종료시각 제어도 cycle과 다른 제어 스레드에서 수행한다. 중지 시 새 작업/타이머 반복을 막고 이미 진행 중인 제한된 HTTP/DB 작업은 종료 결과를 확인해야 한다. SQL은 기존5초 timeout이며 프로세스 종료 때 executor에 interrupt를 전달하고 최대10초 종료를 기다린다. 종료되지 않았으면 OS 파일락을 JVM 종료까지 유지한다. 강제 즉시 네트워크/트랜잭션 취소를 보장하지 않는다. 이미 커밋된 자료·로그는 삭제하지 않는다.

시작 조건 실패 시 파일이 이미 생성됐다면 날짜 기록을 유지하고 자동 재시도하지 않는다. 메모리 상태/cursor/누적 카운터는 재시작 시 복원되지 않으므로 당일 자동 재개를 허용하지 않는다.

## 수동 확인 결과와 한계

|확인|실제 관측|
|---|---|
|Java/Frontend|bootJar -x test 성공·tsc/Vite735모듈 성공. 기존 deprecation 안내. 변경/추가 의존성 없음|
|수동 객체64항목|필수 설정 누락/오입력·개인 DB/loopback/프로필 경계, 첫 지연/중첩/fixedDelay, 공급원별/cycle/시험 누적 HTTP, 예약행·최대cycle·중지/종료 후 작업 거부. 실제 Gate는 계속 닫힘|
|설정 전용 Spring 구성|db 프로필의 PlanMonitoringConfig+조건부 Scheduler만 로딩, DataSource 없음. Scheduler Bean0·enabled/executionAllowed/timerRegistered=false·lastCycle=null·DISABLED·누적0. 종료 후 Gatefalse|
|실제 JAR bootstrap|enabled=true(불완전 설정)/proposals-enabled=true/비활성 interval 지정 모두 exit1·설정 거부. 기본 기동 health200, monitoring/status·자동평가 GET 각503 DATABASE_NOT_CONFIGURED|
|컴포넌트 미리보기|Java의 실제 비활성 DTO를 순수 표시부로 렌더링. PC1280x720/모바일375x812에서 타이머 미등록/실행이력 없음·샘플 제외 확인. scrollWidth1280/375. 실제 API/관측 화면이 아님을 표시|
|실제 앱 화면|bootstrap /plans의 모니터링/목록 DB 미연결 안내 확인. 새로고침 클릭은 브라우저 화면 변경으로 실패해 미확인|
|실패/정리|최초 Gradle 기본 캐시 권한·샌드박스 다운로드 실패 후 동일 버전의 허용된 재실행/오프라인 빌드 성공. 미리보기의 직접 CommonJS import 실패는 일반 React import로 수정. 첫 정리 taskkill 권한 실패 후 소유 PID4948/16576을 확인·종료,5173/8080 리스너0 확인|

객체의 예시 숫자와 Clock은 DB/OS 시각·운영 설정을 바꾸지 않았다. 객체에서 beginCycle/registered 상태를 확인한 것은 Spring 타이머 활성화나 실제 cycle 실행이 아니다. 자동테스트 프레임워크/코드는 추가하지 않았다. R1 실제 시작 폴더 `.runtime/monitoring`은 생성되지 않았다.

실제 활성화된 Spring 타이머 등록·자연 주기·파일락 충돌/날짜 재기동·STOP 파일의 실제 감지, 실제 대상 SQL/원천 경합·수집/평가/DB 저장·롤백·완료/실패 화면은 **미확인**이다. 이번에는 DB 연결/감사도 하지 않았다. 기존 R0의 실제 대상0은 과거 진단값이며 현재 재조회가 아니다.

다음 R2는 별도 승인 전이다. 이번 구현·수동 확인은 계정 쿼터, 실제 일정 저장 정책, 연구 운영 승인이나 실제 시험 실행을 대신하지 않는다. .env/계정/비밀번호/보호파일/사용자.gitignore를 보존하고 승인 파일만 로컬 커밋·비밀값 제외 ZIP/manifest로 보관한다. 기존 거절에 따라 GitHub push/Drive 업로드는 재시도하지 않는다.

## 후속 R2 조건 검토

2026-12-11 사용자 요청으로 [R2 제한 실제 시험 검토안](STEP13_C3_R2_TRIAL_REVIEW.md)을 작성했다. R1 구현과 이번 문서 작업은 실제 활성화 승인이 아니다. 대상·쿼터/상한·시험 시각/종료 방식이 미확정이므로 카드 확정 후 별도 승인 전까지 실행하지 않는다. 저장량 산정·실제 저장 정책 검토 제외도 유지한다.
