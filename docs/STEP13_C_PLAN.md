# STEP13-C — 수동 평가·제안 수명주기와 모니터링 작업안

C1/C2와 가상 C2-B는 구현·수동 확인 이력이 있으며, 현재 다음 범위는 [STEP13_C3_PLAN.md](STEP13_C3_PLAN.md)의 자동 모니터링 준비/관측/운영 분리안이다. 아래 과거 승인 전 표현과 구분한다. C3 구현·주기/활성화는 승인 전이고 샘플 자동 제외·실제 저장 차단을 유지한다.

현재 C1 이후 구체 승인안은 [STEP13_C2_PLAN.md](STEP13_C2_PLAN.md)를 따른다. 아래 ‘현재 근거와 구현 차이’ 및 C1 제안은 구현 전 기록이며 최신 결과는 문서 끝 C1 확인 절과 VERIFICATION을 따른다. C2-A 방어형 수동 요청·승인 차단은 사용자 승인 후 구현·수동 확인했다. 새 제안/알림·승인 일정 변경과 C3는 별도 승인 전이다.

2026-12-11 KST | **13-C1 사용자 승인 후 구현·수동 확인 / C2·C3 별도 승인 대기**

사용자의 다음 작업 지시에 따라13-B 다음 범위를 구체화했다. 이 문서 작성은 주기·임계값·만료·합성 위험/점수·운영 활성화 승인이 아니다. 기존 STEP13_PLAN/DECISIONS와 API_SPEC v1.2/AGENT_DESIGN v1.3을 따르며 원본 설계와 research-2021-v1/visit-v1/plan-storage-v1·SI/1500/가중치를 보존한다.

## 현재 근거와 구현 차이

- 마지막 성공 감사는2026-12-11 09:47:41 KST다. 샘플 일정1~5는 모두CANCELLED/기준점·평가null, 실제 일정/제안/알림은0이다. 이번 계획 작성에서는 DB·서버·LLM을 실행하지 않았으며 이 개수를 현재 재조회 결과로 표시하지 않는다.
- Spring은13-B 일정 CRUD와 제안/알림 읽기까지만 구현했다. PlanStore는 산림ID 오름차순→일정 잠금·버전 확인·PENDING 무효화를 사용한다. Notification/PlanRecommendation에는 아직 읽음/거절 전이 메서드와 잠금 저장 계층이 없다.
- FastAPI services/plan_service.py의 순수 LangGraph evaluate/replan은 있다. 확인된 위험/조건 위반은 분기하지만 비교 점수의 하락·개선 임계값은 REPLAN_THRESHOLDS_NOT_APPROVED로 비활성이다. Spring AiAnalysisClient의 현재 허용 operation에는 evaluate/replan이 없다.
- EvaluationSnapshot은 시각/안전/필수조건/점수만 가진다. 유효기간·모드·참조 교차검사를 강화하고 잘못된 시각/모드의 위험 입력이 우선 분기로 통과하지 않도록 해야 한다. 현재 replan의PROPOSED는 재검증할 순수 초안이며 DB 저장/사용자 승인 완료가 아니다.
- 연구 운영 승인·실제 수종/위험/운영·경로·미래 대기질이 부족하다. 정책값만 정해도 실제 안전한 대안을 만들 수 있는 상태가 아니다. 현재 샘플도 종합null/안전UNKNOWN이고 활성 일정이 없다.

## 단계 분리와 권고 범위

|단위|제안 범위|승인 경계|
|---|---|---|
|**13-C1 권고**|명시적 단건 수동 평가·평가 요약 조회/화면, UNKNOWN 유지·실행 요약 로그, 기존 제안 거절·알림 읽음의 안전한 상태 전이|이 문서 승인 후 소스 구현. 새 제안/알림 생성·승인에 의한 일정 변경·자동 Scheduler 실행은 포함하지 않음|
|13-C2 조건부|검증된 후보에서 새 제안/알림 생성 및 승인 시 최신 재검증·원자적 일정 변경|위험/필수조건·대안 근거·만료/정책 버전 확정이 선행. 현 데이터로 정상 성공 시연을 보장하지 않음|
|13-C3 조건부|실제 SCHEDULED·미래·비샘플 일정 자동 재평가|운영 자료·쿼터·주기 확정과 별도 활성화 승인. 기본 비활성/주기 미설정 유지|

13-C1은13-C 전체 또는 PRD의 능동 재계획 완성이 아니다. 1인5일 MVP의 남은 작업을 작은 검증 단위로 나누며 나머지 필수 요구 미달은 기록한다. 미구현 승인 API나 가짜 제안을 성공으로 보이게 만드는 버튼은 제공하지 않는다.

## 13-C1 구체 동작 제안

1. `monitor-observe-v1`을 평가 연결 정책 식별자로 제안한다. 연구/방문/저장 정책을 바꾸지 않는다. 설정의 자동 모니터링·제안 생성은 비활성이고 주기는 미설정이다. 임의1시간 타이머를 등록하지 않으며 미확정 설정으로 활성화를 시도하면 기동/실행을 거부한다.
2. `POST /api/plans/{id}/evaluate`는 isSample/expectedVersion을 명시한 사용자 수동 요청만 처리한다. 샘플은 별도 acknowledgeSampleEvaluation=true로 가상 수동 확인에 동의해야 한다. 샘플 자동 모니터링 제외 규칙은 유지한다. 없는/반대모드404, 취소·완료·지난 일정/낡은 버전409, bootstrap503이다. 클라이언트 점수/안전/환경 해시 입력은 받지 않는다.
3. 외부 조회/분석과 인증된 FastAPI evaluate는 일정 트랜잭션 밖에서 호출한다. 기존 AnalysisService와 환경 근거를 재사용하고 위험/운영/필수조건·미래 대기질이 없으면UNKNOWN을 보낸다. 날짜 범위 중 일부 슬롯만으로 전체 방문이 안전/안정적이라고 판단하지 않는다. 누락 슬롯/기준점/버전·프로필 불일치와 원천 참조를 검사한다.
4. 현재 데이터의 정상 결과는UNKNOWN/자료 부족·requiresReplan=false다. 기존 일정/버전/점수는 유지하고 새 제안·알림을 만들지 않는다. 승인된 위험 공급원이 없어 SAFE_CONFIRMED/UNSAFE/CONFIRMED를 합성하지 않는다. 명확한 상류 오류는502/503/504로 구분하며 정상 자료 부족으로 숨기지 않는다.
5. 짧은 저장 트랜잭션에서13-B와 같은 산림→일정 잠금·버전/상태/참조를 재검사한다. 실행 결과는 기존 agent_execution_logs의 EVALUATE·SUCCESS/FAILED와 명시 결과 요약만 저장한다. SUCCESS는HTTP 처리 성공이며 안전 판정 성공을 뜻하지 않는다. 샘플 lastEvaluatedAt/visitScoreId는null을 유지해 plan-storage-v1과 감사 규칙을 지킨다.
6. 평가 요약에는 정책/일정 버전·UNKNOWN 등 결과/명시 reason·검증된 참조ID/환경 지문·완료 시각만 허용한다. 비밀값/전체 공급원 응답/사용자 선호 원문/숨은 추론은 저장하지 않는다. 환경 지문은 원천ID/발표·대상 시각/위험·조건 상태/수종/모델·정책/정규화 선호를 포함하고 조회 시각만 달라져도 새 입력으로 취급하지 않는다. 설정 객체 전체 직렬화는 금지한다.
7. 같은 일정 버전/환경 지문/평가 정책의 완료 결과는 잠금 후 재사용을 검토한다. 외부 호출 전에 긴RUNNING 트랜잭션을 유지하지 않는다. 취소/수정 뒤 도착한 결과는 이전 일정 버전으로 구분하고 현재 상태를 덮지 않는다. 실패를 임의 시간 경과로 성공 처리하는 복구 규칙은 추가하지 않는다.
8. `GET /api/plans/{id}/evaluation`은 현재 일정 버전에 맞는 마지막 명시 평가 요약 또는 평가 없음 상태를 제공하는 보완안을 제안한다. 과거 버전 결과를 최신으로 표시하지 않는다. UI의 ‘수동 확인 시각’은 로그 완료 시각이며 sample lastEvaluatedAt과 혼동하지 않는다. loading은 일반 대기만 표시한다.
9. `POST /api/plans/{id}/reject`는 기존 proposalId/expectedVersion·모드·소속·현재PENDING·만료·활성 일정 검증 후REJECTED/decidedAt만 원자적으로 변경한다. 일정의 장소/시간/기준점은 유지한다. 만료/처리 완료·취소 일정의 결정을409로 거부한다. 만료된 행을 새6시간으로 연장하지 않는다.
10. `PATCH /api/notifications/{id}/read`는 isSample·연결된 제안/일정 모드를 확인하고 최초 readAt만 저장한다. 반복 읽음은 같은시각의200으로 멱등이다. 알림 내용을 근거 없이 변경하거나 새 행을 생성하지 않는다. 프런트는 서버 성공 후에만 읽음 표시를 갱신한다.

Controller에는 업무 로직을 두지 않는다. Frontend→공통 Axios→Spring→인증 FastAPI만 사용하고 evaluate는 LLM 없이 결정론적으로 실행한다. API_SPEC_STEP13에 DTO/허용 키/에러/평가 요약을 구현 전 보완한다. POST/PATCH 자동 재전송은 없으며 시간초과 후 서버 요약을 재조회한다. 기존 분석·요청 예산을 고려해 새 작업의 전체 deadline을 전파하고 무제한 후보/호출을 추가하지 않는다.

## 충돌·미확정과 이번에 정하지 않는 값

|항목|처리|
|---|---|
|15점 하락·10점 개선·6시간 만료·강수POP20%·주기1시간|초기 제안이며 미승인. C1에서 config/DB에 적용하지 않음. 수치 확정만으로 위험/대안 근거 부족이 해결되지 않음|
|실제 일정0·샘플5건 모두 취소|자동 평가 대상 없음. C1 수동 확인에는 API로 샘플 일정1건을 새로 명시 생성/평가/취소하는 검증 범위를 승인안에 포함|
|샘플 lastEvaluatedAt null 정책|수동 평가 시각/결과는EVALUATE 로그·별도DTO로 표시. 기존 열·정책/감사 규칙을 조용히 바꾸지 않음|
|notification 제안FK 필수|UNKNOWN/자료 부족 알림용 가짜PENDING 제안을 만들지 않음. 평가 요약으로 표시|
|실제 제안/알림0|거절/읽음의 정상 상태 전이는 행이 없으면 실행 미확인으로 남김. 임의SQL/가짜행으로 채우지 않음|
|새 합성 시나리오|C1에 포함하지 않음. 긍정 제안/승인 시연에 필요하면 입력·출처/가상표시·고정ID/기간·상태·영향/정리 방법을 구체화해 별도 승인|
|수동 평가의 범위|현재 정상 근거의UNKNOWN 경로와 입력/모드/버전·취소 방어 확인. 실제 안전/STABLE/점수개선·자동 재계획 완료 주장 금지|

## 변경 예정 파일·환경

|영역|예정 파일|
|---|---|
|Spring 경계|controller/{PlanController,NotificationController,DatabaseUnavailableController}; dto/{평가요청/평가요약/거절요청 DTO}; client/AiAnalysisClient에evaluate 허용 경로; config의모니터링 비활성·미확정 설정 차단|
|Spring 로직/저장|service/{PlanEvaluationService,PlanEvaluationStore,ProposalDecisionService,NotificationService}; repository/{평가로그,PlanRecommendationRepository,NotificationRepository}; model/{Notification,PlanRecommendation} 전이 메서드|
|Python|schemas/plan_schema.py 교차 검증·services/plan_service.py의 입력 경계. 기존 순수 평가·임계값 비활성 유지, 쓰기 도구 없음|
|Frontend|api/{planApi,notificationApi}; models/plan; controllers의평가/거절/읽음 흐름; views/{PlanDetailView,NotificationsView}; components의명시 확인/결과 요약|
|문서/수동 확인|API_SPEC_STEP13, MANUAL_SCENARIOS_STEP13_C1, PLAN/PROGRESS/VERIFICATION·정제 관측 기록. 고정 읽기 감사가 필요하면 기존 Step12Audit 확장|

새 패키지/DDL·seed/계정·권한/.env·공개 배포는 없다. 기존 Java21/Gradle·Node/React/TS·Python/FastAPI/LangGraph를 사용한다. .editorconfig/사용자 .gitignore/analysis_config.yaml·원본 설계/기존SQL은 보존한다. 자동 테스트·스타일 검사/CI/CD는 제외한다.

## 승인 후 수동 확인 기준

1. bootJar -x test·npm run build 및 변경된Python import/기존서버 기동을 직접 확인한다. 아래는 계획이며 이번에 실행한 결과가 아니다.
2. 기존5건 취소/제안·알림0과 원천을 읽기 확인한 뒤 API로 샘플1건 명시 생성→수동평가UNKNOWN→요약 조회→논리 취소를 확인한다. 버전/점수·sample lastEvaluatedAt null 유지·제안/알림 증가0·EVALUATE 최종 로그만 확인한다.
3. 취소/지난/다른 모드·낡은 버전·잘못된형식/안전·점수 주입·시각/모드 교차 불일치·bootstrap·상류 실패/동시 결과를 구분한다. 실행하지 못한 분기는 미확인으로 남긴다.
4. 거절/읽음의404·모드·버전 방어와 실제 빈 목록을 확인한다. 적법한PENDING/알림 행이 없으면 정상 거절/읽음 멱등·만료/원자성의 긍정 검증은 대기다. SQL을 임의 실행하지 않는다.
5. PC/모바일에서UNKNOWN 안내·기존일정 유지·오류/재조회·중복제출 차단을 확인한다. 자동 Scheduler/새제안 생성/승인에 의한 일정 변경이 발생하지 않는지 확인한다. 검증용 프로세스만 종료하고 감사/문서/로컬 커밋·비밀값 제외 소스 백업을 남긴다. GitHub/Drive 업로드는 기존 거절을 유지한다.

**이번 승인 요청은13-C1만이다.** 기존 규칙의 ‘다음 단계는 별도 승인’과 미확정 정책을 지키기 위한 구분이다. C2/C3의 수치·운영 활성화·새 합성 자료/SQL·연구 운영 승인은 포함하지 않는다.

## 2026-12-11 — C1 승인 후 실제 구현

위 범위를 제시한 후 사용자의 ‘다음 진행 해주세요’를13-C1 구현 승인으로 적용했다. monitor-observe-v1·Spring 명시 평가/로그·요약·거절/읽음·설정 활성화 차단과Python 교차검증·화면을 구현했다. API29회/화면·설정차단·bootstrap/입력대조·최종READ ONLY 감사를 확인했다. 검증 일정6/7은CANCELLED이며UNKNOWN 평가 로그70/71만 추가됐다. 공개 매핑/신선도 지문 보완 후7을 추가 생성·평가·취소한 이력도 보존한다. 실제제안/알림0으로 정상 거절/읽음의 긍정 검증과상류실패/동시변경 등 미수행 분기는미확인이다. 상세는API_SPEC_STEP13/MANUAL_SCENARIOS_STEP13_C1/VERIFICATION·step13_c1_verification.json을 따른다. C2/C3·임계값·만료·운영 활성화·새 합성자료/SQL은 포함하지 않는다.

## 2026-12-11 — C2-B 가상 수동 시연 확인

STEP13_C2B_REVIEW 제시 후 사용자가 가상 시연 구현·수동 확인을 명시 승인했다. 서버 소유 시나리오/기본false·별도 동의·제안/알림과 승인·거절/읽음을 구현했다. 일정9~11은 모두 취소했고 제안1=APPROVED,2=REJECTED,3=취소에 의한 EXPIRED다. 실제 UNKNOWN·종합null·기준점/평가null·연구 운영 차단과 자동 모니터링 비활성은 유지한다. 이전 절의 C2 전체 미승인 표현은 각 시점의 기록이며 현재 승인 범위/한계는 C2B_REVIEW와 VERIFICATION 최신 절을 따른다. C3는 승인 전이다.
