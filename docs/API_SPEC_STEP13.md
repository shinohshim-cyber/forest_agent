# STEP13-B — 일정 저장·조회 계약

2026-12-10 KST. 사용자가 “네, 13-B 일정 저장 정책·CRUD 구현 진행해주세요.”로 STEP13_PLAN의13-B를 승인했다. 이 문서는 API_SPEC v1.2를 보완하며 원본은 보존한다. 개인 시연용으로만 제공하며 공개 배포 전 인증이 필요하다. 13-C Scheduler/모니터링·제안 생성·승인/거절·알림 생성/읽음 변경은 구현하지 않는다.

## 저장 정책 plan-storage-v1

- 실제/샘플 모드는 `visit_plans.forest_id → forests.is_sample`에서 유도한다. 별도 컬럼·DDL·seed를 추가하지 않는다. 모드 변경은 허용하지 않는다.
- 현재 실제 일정 생성·수정은 `PLAN_SAFETY_UNCONFIRMED`409로 거부한다. 안전·운영·필수조건을 검증할 수 있는 공급원이 없으므로 수동 저장으로 우회하지 않는다. 실제 저장 허용은 별도 정책 승인/버전이 필요하다.
- 샘플은 `acknowledgeSample:true`와 가상 일정/안전 미확인 안내를 명시 확인해야 한다. 전체 시간대의 AVAILABLE 샘플 피톤치드 근거가 있어야 한다. UNSAFE는 저장하지 않는다. UNKNOWN 허용은 가상 시연에만 한정하며 안전 추천 승인이 아니다.
- 현재 방문 점수는 UNAVAILABLE이므로 `visitScoreId:null`, `lastEvaluatedAt:null`로 저장한다. 0점·비교 가능한 모니터링 기준점으로 대체하지 않는다. 샘플 일정은 실제 모니터링 대상에서 제외한다.
- preferences는 기존 Conditions8키와 `policyVersion:"plan-storage-v1"`만 받는다. 누락 nullable 키는null, 출발지/선호시간 문자열의 양끝 공백은 제거한다. startDate는 일정의 KST 시작 날짜와 일치해야 하고 endDate는 마지막 포함 시점의 KST 날짜다. 같은 날짜의 endDate는null로 표현할 수 있다. 프로필은 기존4종, 교통수단3종/null, maxTravelMinutes는 정수1~1440/null, 문자열은100자 이하, avoidRain은boolean/null이다. 클라이언트 점수·가중치·임의 키·추론은 거부한다.
- 비 회피=true, 이동시간 제한, 선호 시간대는 충족 여부가 미확인이므로 샘플에서도 `PLAN_CONDITIONS_UNVERIFIED`409로 거부한다. 출발지/교통수단은 사용자 선호 기록일 뿐 이동 경로 검증 주장이 아니다.
- 시작/종료는 offset을 포함한 ISO8601, 정시 기준1~72시간이다. 지난 시작 시각과 예보 슬롯이 빠진 기간은 거부한다. 현재 가상 샘플 제공 범위는2027-07-10 10:00~13:00 KST다. 서버는 KST 기준 날짜/실제 제공 범위를 검증한다.
- 활성 중복 키는 같은 forest/startAt/endAt/sessionId/정규화 preferences다. session=null끼리도 중복이다. 다른 세션/조건 또는 시간 겹침 전체를 막는 예약 시스템은 아니다. 취소된 일정과 같은 조건을 다시 생성하는 것은 가능하다.
- 생성/수정/취소는 같은 산림 행을 먼저 잠근다. 장소 변경 시 이전/새 산림ID 오름차순→일정 잠금 순서다. 잠금 뒤 중복 재조회, expectedVersion/@Version 검사, 저장 직전 참조 검사를 한다. 신규 인덱스 없이 기존 산림 행 잠금으로 API 경로 간 중복 생성을 직렬화한다.
- 외부 HTTP/분석 조회는 일정 트랜잭션 밖에서 수행한다. 트랜잭션 안에서는 산림/세션·저장 추천/최신 대화 조건·모델 등록/수종·원천 기상/관측/분석ID·시각·모드·새 발표 유무를 다시 확인한다. 재검증 불일치는 원래 일정을 유지한다. 기존 환경/분석 캐시 INSERT는 일정 저장 실패와 별도로 발생할 수 있다.
- 생성 시 추천 참조를 제공하면 session/message/rank를 함께 검증한다. ASSISTANT 소속 세션·선택 순위의 장소/시간·조건·최신 대화 조건·분석ID가 일치해야 한다. 임의 메시지/다른 모드 추천으로 저장할 수 없다. 직접 추가는 추천 참조 없이 동일한 서버 분석 검증을 거친다. 원래 스키마에 없는 message/rank 컬럼을 만들지 않으며 이 값은 요청 검증용이다.
- 수정은 세션을 유지하고 새 시간대/선호를 명시 확인한다. 기존 추천을 자동 재승인하거나 LLM이 일정을 쓰지 않는다. 수정/취소와 같은 트랜잭션에서 기존 PENDING 제안을 EXPIRED 처리한다. 현재 제안은0건이며 새 제안 생성은13-C다.
- 삭제는 CANCELLED 논리 취소이며 기록을 지우지 않는다. 같은 최신 버전의 취소 반복은204, 오래된 버전은409다. COMPLETED 일정은 수정/취소하지 않는다. 자동 완료 전환은 구현하지 않는다.

## 공개 API

|메서드|경로|요청/응답|
|---|---|---|
|GET|/api/plans|isSample=false 기본, status 선택(SCHEDULED/CANCELLED/COMPLETED), page0/size20(1~100). Page<Plan>, startAt/id 오름차순. 모드 필터와 total은 서버 기준|
|GET|/api/plans/{id}|isSample=false 기본. 해당 모드 Plan 또는404|
|POST|/api/plans|CreatePlan →201 Plan. 자동 재전송 없음|
|PUT|/api/plans/{id}|UpdatePlan →200 Plan. expectedVersion 필수|
|DELETE|/api/plans/{id}|isSample=false 기본, `If-Match: "0"`처럼 현재 버전 문자열 인용. →204|
|GET|/api/plans/{id}/recommendations|isSample 필터. 저장된 Proposal[]만 반환|
|GET|/api/notifications|isSample=false, unreadOnly=false, page0/size20. Page<Notification>, createdAt/id 내림차순|

CreatePlan 필드: forestId/startAt/endAt/preferences/isSample/acknowledgeSample 필수. sessionId/recommendationMessageId/recommendationRank 선택이며 message와rank는 쌍, 제공 시session 필수. ID는 양수 bigint 문자열,rank는1~3 정수다. UpdatePlan은 forestId/startAt/endAt/preferences/isSample/acknowledgeSample/expectedVersion만 받는다. 버전은0 이상의 bigint 문자열이다. 알려지지 않은 최상위 요청 키는400이다.

Plan은 기존 id/forestId/sessionId/startAt/endAt/status/version/preferences/visitScoreId/lastEvaluatedAt/createdAt/updatedAt에 forestName/isSample/storagePolicyVersion/safetyStatus를 더한다. 현재 safetyStatus는UNKNOWN이며 실시간 안전 판정이 아니다. Proposal/Notification도 연결된 plan/forest에서 유도한 isSample을 포함하고 Notification에는 planId를 더한다. 제안/알림의 모드 불일치는 숨겨 섞지 않고 오류로 표시한다.

bootstrap 모드의 위 GET/POST/PUT/DELETE는 DATABASE_NOT_CONFIGURED503이다. 생성/수정은40초 Frontend 대기, 분석은 기존28초 한도, 짧은 일정 쓰기 트랜잭션은10초 한도다. 통신 실패/화면 이탈은 저장 실패를 보장하지 않으므로 목록/상세를 다시 조회하도록 안내한다. 서버는 멱등 POST 성공 응답을 꾸미지 않는다.

## 오류

|HTTP|code|의미|
|---|---|---|
|400|INVALID_REQUEST|미지원 필드·타입/날짜/시각·숫자 ID/버전·인용 없는 If-Match 등|
|404|PLAN_NOT_FOUND / FOREST_NOT_FOUND|없는 대상 또는 반대 모드|
|409|SAMPLE_ACKNOWLEDGEMENT_REQUIRED|명시 샘플 동의 누락|
|409|PLAN_POLICY_VERSION_CONFLICT / PLAN_TIME_PASSED|저장 정책 불일치 / 지난 시작 시각|
|409|PLAN_SAFETY_UNCONFIRMED / PLAN_UNSAFE / PLAN_CONDITIONS_UNVERIFIED|실제 미검증 / 위험 / 필수조건 미확인|
|409|PLAN_ANALYSIS_UNAVAILABLE / PLAN_EVIDENCE_CHANGED|전체 슬롯 결측 / 저장 직전 근거 변경|
|409|PLAN_REFERENCE_CONFLICT / SESSION_BUSY|추천·세션·최신 조건 불일치 / 대화 진행 중|
|409|PLAN_DUPLICATE / PLAN_VERSION_CONFLICT / PLAN_NOT_ACTIVE|활성 중복 / 버전 변경 / 취소·완료 상태|
|409|PLAN_WRITE_CONFLICT|낙관/비관 잠금 충돌. 최신 상태 조회 필요|
|503/504|기존 DB/분석/상류 오류|성공으로 대체하지 않고 기존 공통 오류 envelope/requestId 유지|

이 문서의 분기 전체가 수동으로 재현됐다는 뜻은 아니다. 실제 확인 범위는 VERIFICATION.md 및 step13_b_verification.json을 따른다. 미래 안전 공급원/15점·10점/6시간·주기·강수20% 정책은 변경하지 않았다.

2026-12-11 검증 상태: 저장 경계의 방문/기상/대기 참조 및 새 대기관측 검사를 보강해 빌드했다. 지정 DB 연결 실패로 보강 후 실제 저장은 미확인이다. 기존12월10일 CRUD·동시성/화면 성공과 구분하며 VERIFICATION의 최신 절을 따른다.

2026-12-11 후속 검증: JDBC 접속 성공 후 최종 보강 JAR에서 기존 추천 참조의 샘플 일정5 생성201/version0→취소204→CANCELLED/version1·기준점/평가null을 확인했다. 앞 절의 최종 정상 저장 미확인은 해소됐다. 저장 중 실제 근거 변경을 주입한 오류 분기 검증은 미수행이며 정책/DTO 변경은 없다.

## 13-C1 — monitor-observe-v1 수동 평가·거절·읽음

2026-12-11: STEP13_C_PLAN 제시 후 사용자가 ‘다음 진행 해주세요’로 C1 구현을 승인했다. 자동 Scheduler/새 제안·알림 생성/제안 승인에 의한 일정 변경과 임계값/만료/주기 활성화는 제외한다. 기본설정은 모니터링·제안 생성 비활성, 주기 미설정이며 `forest.monitor.enabled=true`, `forest.monitor.proposals-enabled=true` 또는 `forest.monitor.interval-ms` 지정은 기동을 거부한다. 타이머는 등록하지 않는다.

|메서드/경로|요청/응답|
|---|---|
|POST /api/plans/{id}/evaluate|isSample:boolean, expectedVersion:bigint문자열, acknowledgeSampleEvaluation:boolean 필수. 알려지지 않은 키/클라이언트 점수·안전·환경 해시400. 샘플 동의false409. →200 EvaluationSummary|
|GET /api/plans/{id}/evaluation|isSample 필수. 현재 일정 버전에 맞는 마지막 완료 요약 또는NOT_EVALUATED. 반대모드/없는 일정404|
|POST /api/plans/{id}/reject|proposalId:양수bigint문자열, expectedVersion:bigint문자열, isSample:boolean 필수. 현재 활성·미래 일정/PENDING·미만료·소속/모드·basePlanVersion 검사 후200 Proposal(REJECTED)|
|PATCH /api/notifications/{id}/read|URL의isSample 필수, 요청 body 없음. 소속/모드 검사 후200 Notification, 최초readAt을 반복 호출에서 유지|

EvaluationSummary: planId/planVersion/isSample/policyVersion, status(NOT_EVALUATED/UNKNOWN/FAILED), 완료 기록에는 executionStatus/logId/requestId/evaluatedAt/reused가 추가된다. 정상UNKNOWN에는 reason=TIME_OR_CONDITIONS_UNCONFIRMED, requiresReplan=false, environmentVersion(SHA256), evidence(유효시각·피톤치드ID·방문결과ID), completeWeatherCoverage가 포함된다. evidence의 방문결과ID는UNAVAILABLE 근거 참조이며 일정 기준점으로 채택하지 않는다. FAILED는 reason에정제오류코드만 포함한다. NOT_EVALUATED는현재버전기록없음이며 과거 이력을 삭제한다는 뜻이 아니다.

- 현재 안전/운영·필수조건·미래 대기질 자료가 없어 Spring이 서버에서UNKNOWN 조건을 구성하고 인증된 FastAPI 순수evaluate만 호출한다. LLM을 사용하지 않는다. C1이 지원하지 않는 안전 판정/위험 결과는UNKNOWN으로 덮지 않고 응답검증 오류로 거부한다. 점수/기준 결측을0으로 바꾸거나 STABLE/SAFE로 간주하지 않는다. 전체 방문 기상 슬롯의 제공 범위를 검사하며 일부 슬롯으로 안전을 단정하지 않는다.
- Python은 기간0~72시간 범위(0초초과), 평가/기준/후보 대상시각·점수 참조/모드·프로필·상태/점수 일관성 및 후보모드를 검증한 뒤 위험 우선 분기에 들어간다. 임계값 비활성·순수replan과 쓰기금지 경계는 유지한다.
- 외부조회/분석→FastAPI 호출은 일정 트랜잭션 밖이다. 서버 평가 예산35초/AI 호출의 남은예산·기존 상한, 완료저장트랜잭션5초, Frontend40초를 사용한다. 저장 직전13-B와 같은 산림→일정 잠금/버전·상태·참조를 재검사한다. 샘플 기상 최신행/범위·연구/수종/기상/대기 근거의 재검증을 재사용한다.
- 환경 지문은 일정버전/기간·정규화선호·공개 장소/모델/수종·매핑버전/신선도3필드·원천/분석ID/발표·대상시각·UNKNOWN 상태를 정렬 직렬화해 만든다. 임시 계산시각/현재 조회시각은 지문에 추가하지 않는다. 비밀 설정 객체/선호 원문은 로그에 저장하지 않는다.
- 기존 agent_execution_logs에EVALUATE SUCCESS/FAILED 최종 결과만 남긴다. 긴RUNNING 트랜잭션은 없으며 SUCCESS는UNKNOWN 응답을 처리했다는 뜻이다. 동일 일정버전/정책/환경의SUCCESS는잠금 후 재사용하고 원래 evaluatedAt/로그ID/requestId를 반환한다. 재사용 결과는reused=true로 구분한다. 새로운 조회시각으로 완료시각을 덮지 않는다.
- 일정/점수/버전·샘플 lastEvaluatedAt은 바꾸지 않는다. 취소/수정 뒤 결과가 늦게 도착하면409로 거부하고 오류만 정제 기록한다. 요약GET은이전버전 로그를 최신으로 사용하지 않는다. 취소/지난/완료409 PLAN_NOT_ACTIVE, 버전409 PLAN_VERSION_CONFLICT, 근거변경409 PLAN_EVIDENCE_CHANGED, 동의409 SAMPLE_ACKNOWLEDGEMENT_REQUIRED, 시간초과504 EVALUATION_TIMEOUT/AI_TIMEOUT 및 기존 상류 오류를 유지한다.
- 거절은 기존제안만REJECTED/decidedAt 처리하며 일정은 유지한다. 제안없음404 PROPOSAL_NOT_FOUND, 소속/모드409 PLAN_REFERENCE_CONFLICT, 만료/처리됨/기준버전불일치409 PROPOSAL_NOT_PENDING. 알림 없음/다른모드404 NOTIFICATION_NOT_FOUND. 읽음은행잠금 후 최초시각을 유지한다. bootstrap의신규4개 API는503 DATABASE_NOT_CONFIGURED다.

현재 실제PENDING 제안/알림이 없어 정상 거절/읽음 멱등성의 실제 행 검증은미확인이다. 이를 확인하려고 가짜행/임의SQL을 만들지 않는다. C2/C3 및15점/10점·6시간·1시간·강수20% 정책은 별도 승인 전이다.

## 13-C2-A — 수동 대안 요청·승인 준비 전 차단

2026-12-11 사용자 명시 승인: STEP13_C2_PLAN의 C2-A만 구현한다. C2-B 새 제안/알림 생성·승인 일정 변경과 C3 자동 운영은 제외하며 기존 연구/방문/저장·평가 정책을 유지한다.

|메서드/경로|요청/응답|
|---|---|
|POST /api/plans/{id}/replan|isSample:boolean, expectedVersion:bigint문자열, acknowledgeSampleEvaluation:boolean 필수. evaluate와 동일한 입력/활성·미래·모드/버전·샘플 동의 검사. →200 PlanReplanning|
|POST /api/plans/{id}/approve|proposalId:양수bigint문자열, expectedVersion:bigint문자열, isSample:boolean, acknowledgeApproval:boolean 필수. false409 APPROVAL_ACKNOWLEDGEMENT_REQUIRED. 형식/누락·임의 키400 INVALID_REQUEST|

PlanReplanning: planId/planVersion/isSample/policyVersion(monitor-observe-v1), status=UNAVAILABLE, reason=REPLAN_NOT_JUSTIFIED, planWriteApplied=false, evaluation=동일 버전의 완료 EvaluationSummary. 현재 evaluation은 UNKNOWN/SUCCESS/requiresReplan=false다. C1의 서버 재평가·마지막 잠금 검사를 호출하므로 과거 요약만으로 판정하지 않는다. 같은 근거는 기존 EVALUATE 로그·완료시각을 재사용한다. 새 REPLAN 로그/후보/제안/알림을 생성하지 않는다. 실패는 C1의 정제 오류·실패 로그 경계를 따른다.

approve는 산림→일정→제안 잠금과 활성/미래·expectedVersion·소속/모드·basePlanVersion/PENDING/만료를 검증한다. 일정없음/반대모드404 PLAN_NOT_FOUND, 낡은버전409 PLAN_VERSION_CONFLICT, 비활성409 PLAN_NOT_ACTIVE, 제안없음404 PROPOSAL_NOT_FOUND, 소속/모드409 PLAN_REFERENCE_CONFLICT, 만료/처리/기준버전불일치409 PROPOSAL_NOT_PENDING이다. 검증을 통과해도 PROPOSAL_APPROVAL_UNAVAILABLE409로 차단하며 APPROVED/decidedAt·일정/점수·알림을 쓰지 않는다. 승인 성공 응답은 현재 제공하지 않는다.

두 경로는 bootstrap에서503 DATABASE_NOT_CONFIGURED다. Frontend는 공통 Axios·40초 대안 요청 timeout·공유 제출 차단과 응답 일정/모드/버전/정책·UNKNOWN 근거 검증을 사용한다. 대안 부족·일정 유지와 승인 미제공을 표시하며 승인 버튼은 추가하지 않는다. POST 자동 재전송/LLM/안전 후보 주입·replan 쓰기 도구·자동 설정 활성화는 없다. 수동 절차는 MANUAL_SCENARIOS_STEP13_C2를 따른다.

## C2-B — replan-sample-demo-v1 전용 가상 시연

사용자 명시 승인 후 기존샘플900001/2027-07-10만 지원한다. FOREST_REPLAN_DEMO_ENABLED 기본false·loopback/db/지정DB 조건이다. 실제 AnalysisSlot UNKNOWN·종합/기준점null과 일반 C2-A 경로는 유지한다.

|메서드/경로|계약|
|---|---|
|GET /plans/{id}/demo-scenario|isSample 필수. 비활성/비대상은 enabled:false. 활성 정확한대상만 scenarioId/evidenceKind/proposalPolicyVersion/alternativeStartAt/alternativeEndAt 제공|
|POST /plans/{id}/demo-replan|scenarioId, expectedVersion:문자열, isSample:boolean, acknowledgeSyntheticScenario:boolean 필수. →200 Proposal. 임의키/후보·안전/점수400. 비활성409 DEMO_NOT_ENABLED, 가상동의false409 SYNTHETIC_ACKNOWLEDGEMENT_REQUIRED, 비대상409 DEMO_PLAN_NOT_ELIGIBLE. 일반 모드/버전/상태 오류 유지|
|POST /plans/{id}/approve|가상제안에는기존4필드+acknowledgeSyntheticScenario:true 필수. →200 Plan/버전+1/시간11~12·APPROVED. 가상필드없는기존요청은C2-A 차단 유지|

Proposal/Notification은 nullable evidenceKind/scenarioId/proposalPolicyVersion을추가한다. 생성REPLAN 로그의정확한소속/버전/환경지문·시연표식을확인한행만 SYNTHETIC_SCENARIO를붙인다. 자유텍스트reason으로승인하지않는다. 일반행에가상표식을추정하지않는다. 모든시연알림/설명은가상임을명시한다.

서버파일은승인된ID/기간/원천/TTL상수와정확히대조하고SHA256 digest를계산한다. 외부순수evaluate/replan+분석은35초공유예산아래트랜잭션밖에서실행하며LLM을호출하지않는다. 짧은저장트랜잭션은산림→일정→제안순잠금과버전/원천/모드/기간/상태를재검사한다. 생성은PENDING+알림+REPLAN 최종명시근거(provider/modelnull)를원자적으로저장한다. 같은지문은PENDING 재사용/만료유지, 처리후409 PROPOSAL_NOT_PENDING, 다른활성PENDING은409 PROPOSAL_PENDING_CONFLICT다.

승인은명시동의·PENDING/만료·저장근거정확히1건/현재시나리오·원천·지문/점수null·알림1:1·활성중복을재검사한다. 근거불일치409 PROPOSAL_EVIDENCE_CHANGED, 최신원천변경409 PLAN_EVIDENCE_CHANGED, 중복409 PLAN_DUPLICATE다. 성공시일정/버전+제안상태를원자적으로바꾸고다른PENDING을무효화한다. 기준점/lastEvaluatedAt/선호/세션은유지한다. TTL은min(생성+6h,기존/대안시작)이며자연만료검증은미확인이다.

읽음은기존최초시각유지, 신규시각은DB와동일한MICROS단위로응답/저장한다. bootstrap신규두경로503. 자동모니터링/제안생성설정의차단은유지하며전용수동시연과구분한다. 상세수동결과는VERIFICATION/step13_c2b_verification.json을따른다.

## C3-A — 준비 계층·로컬 읽기 진단

사용자가 준비구현·읽기진단만승인했고자동활성화를금지했다. 새공개HTTP API/Frontend·Scheduler는없다. 기존forest.monitor 활성화/주기기동차단은유지한다.

로컬 Invoke-MonitoringPreflight.ps1 -EnvFile .env -SslMode disable은지정DB/계정과허용변수만명시주입한다. Limit기본20/범위1~100, cursor는AfterStartAt(offset포함)·AfterId(양수bigint문자열)쌍이다. Java CLI는요청/기존설정차단/대상을검증한후읽기전용REPEATABLE_READ 연결에서SELECT만실행하고rollback한다. Spring컨텍스트/서버·FastAPI/외부수집/분석저장은없다.

결과INSPECTED_READ_ONLY/database/readOnly/transactionIsolation·result.PREPARED_ONLY, monitoringEnabled/automaticExecutionAllowed/mutationsAttempted/externalCallsAttempted=false, selectedAt(DB트랜잭션시각), limit/eligibleCount/returnedCount/hasMore/nextCursor·counts/targets/sourceReadiness=NOT_CHECKED를제공한다. counts는total/sample/inactive_actual/not_future_actual/eligible, targets는id/forestId/version/startAt/endAt만이다. 샘플우선제외로분류중복없고적격수는cursor뒤건수가아닌전체수다. target은실제/SCHEDULED/startAt>selectedAt, startAt/id오름차순·limit+1 keyset이다. 후속실행은새스냅샷이다.

실패는STOPPED/stage/errorClass/가능한sqlState만출력하고원문예외/접속문자열/환경값·선호원문은출력하지않는다. 원래없던프로세스DB변수는종료시제거한다. 진단은읽기한정이며자동운영가능표시가아니다. B의쿼터/주기/외부호출·스냅샷/로그쓰기와활성화는별도승인이다.

## C3-B — 비활성 코드·읽기 상태/자동 출처

사용자승인범위는비활성구현·수동확인뿐이다. 기존자동활성/주기기동거부는유지하며새MonitoringExecutionGate는환경변수로해제할수없다. 타이머·공개tick/시작/중지쓰기API는등록하지않았다.

|조회|계약|
|---|---|
|GET /api/monitoring/status|IMPLEMENTED_DISABLED/enabled=false/executionAllowed=false/disabledReason=EXECUTION_APPROVAL_REQUIRED/timerRegistered=false/evaluationPolicyVersion=monitor-auto-observe-v1/lastCycle=null. 메모리cycle이없으면실행시각/건수를합성하지않음|
|GET /api/plans/{id}/evaluation|isSample필수, source기본manual(기존동작). automatic명시시자동정책/triggerAUTOMATIC의현재버전기록또는NOT_EVALUATED. 샘플은항상NOT_EVALUATED/SAMPLE_EXCLUDED. 다른source400, 모드/없는일정404|

bootstrap두조회는503이다. Frontend는Axios→Hook→패널로명시GET새로고침만제공한다. 수동/자동정책·원래평가완료시각/마지막cycle시도시각을구분한다. 기존수동·가상시연출처/기록을자동으로바꾸지않는다.

내부관측코드는서버Limits/현재실제대상/버전→cycle수집·분석→순수evaluate→짧은최종저장흐름이며입구에서항상차단된다. HTTP시도(실패/페이지포함)/cycle·plan시간/저장여유와스냅샷·분석·로그예약행수를독립계수한다. cycle내동일매핑/발표키만재사용하고실패는캐시하지않는다. 자동의HTTP재시도0코드와수동의기존재시도를구분한다. 실제환경저장은산림락을공유하고최종실제예보/관측·UNAVAILABLE참조/모델·수종/매핑·정책을검사하도록준비했다.

자동EVALUATE요약은monitor-auto-observe-v1/triggerAUTOMATIC·실제모드·허용키만사용하고provider/modelnull이다. 실제/현재버전/환경지문·정책으로재사용하며원래완료시각을유지한다. 신규저장/실패에도행예산을적용하고예산초과로저장하지못하면성공로그를만들지않는다. 일정열/버전/기준점·제안/알림·REPLAN은변경하지않는다. 이번에실제수집/쓰기·자동로그를실행하지않았으므로원천/경합/재사용의실행성공을주장하지않는다. 실제실행은별도릴리스/승인대상이다.

## R1 — 기본 비활성 릴리스 상태 계약

R1승인후구현으로위C3-B의항상거부Gate/타이머미구현설명을갱신한다. 기본활성화는없다. GET /api/monitoring/status의implementationStatus는R1_RELEASE_READY(코드준비상태), enabled/executionAllowed/timerRegistered=false·disabledReasonEXECUTION_APPROVAL_REQUIRED·lastCyclenull이다. evaluationPolicyVersion은monitor-auto-observe-v1을유지한다. bootstrap은기존503이다.

trial객체추가: state(DISABLED/PREPARED/WAITING/RUNNING/STOPPED/COMPLETED/EXPIRED), timerRegistered, nextAt/endsAt(nullable Instant), cyclesStarted/httpAttempts/weatherHttpAttempts/airHttpAttempts, snapshotRowsReserved/analysisRowsReserved/logRowsReserved, stopReason(nullable정제코드), active. 기본DISABLED·시각null/수치0/activefalse다. 예약행은신규INSERT수가아니다. 중지상태에서도active=true면진행중작업종료대기다. 실행허용은검증/타이머등록/시간범위/중지상태를반영하며WAITING에서도첫실행시각전일수있다.

공개시작/중지/실행쓰기API·시작버튼/폴링없음. 수동/자동평가출처와샘플제외계약유지. 조건부타이머/운영필수입력·제한은STEP13_C3_R1_RELEASE를따르며실제시험은R2별도승인전이다.

## 준비 B — 관측 시험 목적 읽기·쓰기 경계

2026-12-14 적용 코드 계약은 [구현 문서](STEP13_C3_PREPARATION_B_IMPLEMENTATION.md)를 따른다. 실제 행/DB 통합 검증 전이다.

PlanDto에 purpose(VISIT_PLAN 또는 OBSERVATION_TRIAL), trialReference(일반null/시험정규UUID)를 추가한다. 일반 preferences/plan-storage-v1과 별도 시험 preferences/plan-observation-trial-v1을 구분한다. 시험은 정확한12키·실제모드·정시1시간·SCHEDULED/CANCELLED·BALANCED/null조건·null세션/기준점/최근평가·UNKNOWN만 읽을 수 있다. 지원하지 않는 정책/목적 조합은 실패 처리하며 일반 폼으로 변환하지 않는다.

일반 POST/PUT의 기존 입력/실제 차단은 유지한다. 시험 등록/CLI취소용 신규 HTTP endpoint는 없다. 기존 상세/목록·자동평가 기록 GET과 현재 If-Match의 명시 DELETE 취소는 유지한다. 시험의 일반 수정/수동 evaluate/replan·제안 승인/거절·가상 시연은 거부하며 유효한 시험에서는 TRIAL_OPERATION_NOT_ALLOWED409, 정책 자체가 잘못되면 TRIAL_POLICY_INVALID409다. 그 밖의 기본 비활성/동의/요청형식 검증이 먼저 거부할 수 있다. 자동 평가 코드는 기존 최종 R2 Gate/대상 whitelist/예산을 요구하며 이번 활성화하지 않았다.

로컬 CLI는 기본 NOT_EXECUTED, 명시 Validate는 VALIDATED_NO_DATABASE(형식만), 오류는 STOPPED다. 실제 쓰기는 별도 승인 카드/SHA256·전용 자식 환경·고정 DB 검사 후 비웹 컨텍스트에서 수행하도록 준비했다. CLI의 COMPLETED/DB 결과·실제 취소는 이번 확인하지 않았다. Step12Audit는 정책별 엄격검사 및 excess_active_trials/duplicate_trial_references/trial_proposal_links 코드를 추가했으며 이번 실행하지 않았다.
