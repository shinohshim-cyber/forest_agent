# 준비 B — 관측 시험 전용 정책·코드 구현 범위 및 승인안

2026-12-14 KST. 기준 HEAD `1455ea1c297abff5eb85f4c97659ab363d20161a`.

이번 사용자 요청은 정책 후보·구현 범위·승인 사항 정리까지다. **소스 구현·정책 적용·실제 일정 생성/취소·자동 활성화는 수행하지 않는다.** 준비 A는 [공통 토큰 진단](INTERNAL_AUTH_PREFLIGHT.md)으로 완료했으며, 이번 작업이 준비 B 구현 승인이나 준비 C/R2 실행 승인은 아니다.

## 1. 정책 선택과 충돌 해소안

기본 `plan-storage-v1`은 실제 생성/수정을 차단하고 샘플의 AVAILABLE 근거를 요구한다. 새 시험을 위해 이를 전역 완화하지 않는다. 현재 실제 적격0은2026-12-11 16:45:30KST의 마지막 진단이며 이번 재조회 결과가 아니다. 내부 인증 성공도 실제 일정 저장/안전 확인의 근거가 아니다.

|선택|효과|
|---|---|
|현행 정책 유지|토큰 준비 A까지만 유지. 적법한 실제 대상이 없으면 양성 R2 보류|
|새 관측 시험 전용 정책 승인|아래 제한을 만족하는 실제 관측 시험 행1건의 전용 등록 코드를 준비할 수 있음. 실제 행을 만드는 것은 준비 C 별도 승인|

권고 검토안은 `plan-observation-trial-v1`, 목적 `OBSERVATION_TRIAL`이다. 실제 산림·실제 관측을 사용하므로 isSample=false다. 가상 시연/방문 추천·예약·안전/운영 확인으로 해석하지 않는다. **UNKNOWN 상태의 실제 시험 행을 별도 목적에 한해 저장하도록 하는 정책 예외**이므로 이름·계약과 함께 명시 승인이 필요하다.

PlanPolicy.writable·PlanService.verify·PlanStore.create·PlanEvidenceRepository.current의 샘플 전제를 우회하는 공용 skip 옵션은 추가하지 않는다. 일반 POST/PUT·샘플 정책은 그대로 두고 시험 등록 전용 Service/Store가 자신의 근거를 검사하는 구조다. 연구 DRAFT/실제 UNAVAILABLE·방문 종합null·안전 UNKNOWN·SI/가중치와 monitor-auto-observe-v1은 유지한다. 저장량 산정·연구 운영 승인·일반 실제 저장 정책의 전면 검토는 제외한다.

## 2. 승인할 정책 계약 후보

|구분|제안 계약|
|---|---|
|진입점|공개 HTTP 생성 API 없는 로컬 Spring CLI. 기본 무실행, 명시 등록/취소 모드는 준비 C 승인 후에만 사용|
|입력|forestId, offset 있는 startAt/endAt, trialReference, acknowledgeUnconfirmed만. 날짜/장소·승인 참조는 실제 등록 카드와 일치해야 함|
|기간/수량|미래 KST 정시1시간, 최대 활성 시험1건. 정확한 산림·기간은 준비 C에서 확정하며 지금 선택/고정하지 않음|
|실제성/상태|실제 산림만, 신규 DB ID·SCHEDULED. 샘플/취소행 변환·과거ID 재사용·COMPLETED 자동 전환 없음|
|참조|sessionId/visitScoreId/lastEvaluatedAt=null. 추천 메시지/샘플 분석·안전/점수 입력 없음|
|조건|profile=BALANCED, startDate=서버가 KST 기간에서 유도. 나머지 nullable 조건은null. 이동/강수·선호 조건 충족을 주장하지 않음|
|등록 근거|실제 산림/현재 승인 매핑·등록 모델/정책·기간·중복/승인 참조·미확인 동의를 저장 경계에서 검증. 모델 DRAFT나 수종 미확인을 허위 AVAILABLE로 만들지 않음|
|등록 부작용|visit_plans의 전용 목적 행만. 등록 중 환경 수집·분석/방문 결과·EVALUATE/REPLAN·제안/알림 생성 없음|
|허용 조작|엄격한 읽기/현재버전 확인·명시 논리 취소. 자동 관측은 최종 R2 승인/Gate/대상 whitelist/예산이 모두 갖춰진 경로만|
|금지 조작|일반 편집·수동 evaluate/replan·제안 승인/거절·가상 시연 적용. 새 제안/알림 생성·자동 일정 변경 없음|

기존 `preferences` JSON에 정확히 아래12키를 저장하는 안을 제안한다. 별도 테이블/컬럼·DDL은 추가하지 않는다.

```text
departureArea, startDate, endDate, transportType,
maxTravelMinutes, preferredTime, avoidRain, profile,
policyVersion, purpose, trialReference, acknowledgedUnconfirmed
```

policyVersion/purpose는 서버 상수다. trialReference는 승인 카드의 정규 UUID로 검증·정규화하며 retry마다 새로 생성하지 않는다. acknowledgedUnconfirmed는 엄격한 boolean true 동의가 확인됐을 때만 서버가 저장한다. startDate/profile 이외의 기존 nullable 조건6개는null로 한정한다. 다른 키·틀린 타입/표식 조합·샘플 모드·세션/기준점 참조·지원하지 않는 상태는 실패로 처리한다. 임의 preferences 객체를 CLI에서 받아 그대로 저장하지 않는다.

위 계약은 코드/DB에 아직 적용되지 않은 승인 후보다. 레거시 plan-storage-v1은 기존9키·모드/근거 계약을 유지한다. 새로운 정책을 알 수 없거나 표식이 불완전한 행을 일반 방문 일정으로 추정하지 않는다.

## 3. 코드 구현 범위

1. **전용 정책·요청 타입:** 등록 입력 검증, 저장용12키의 서버 구성/검증, 목적 해석과 등록/읽기/취소/관측의 허용 조건을 분리한다. 일반 PlanCommand/Preferences의 실제 차단을 풀지 않는다.
2. **등록 Service/Store:** 웹·Scheduler·AI Client가 없는 전용 Spring 문맥에서 실행한다. DB 연결은 지정 forest_agent/기존 계정·승인된 SSL 예외·JPA validate만 사용하도록 준비한다. 기본 CLI는 문법/범위 확인만 하고 DB에 연결하지 않는다.
3. **트랜잭션·중복/재시도:** 등록 경로끼리 공유하는 트랜잭션 advisory lock→산림→필요 일정 순으로 직렬화하는 안이다. DDL 없이 승인 참조의 전체 조회와 활성 시험 최대1건 검사를 함께 한다. 기존 경로에 advisory lock을 역순으로 추가하지 않는다. 실제 SQL/락 실행은 준비 C 전에는 하지 않는다.
4. **멱등 의미:** 같은 참조/산림/기간/동의의 기존 SCHEDULED 시험은 재사용 조회하고 새 행을 만들지 않는다. 같은 참조의 내용 충돌·CANCELLED/지원하지 않는 상태·다른 활성 시험·동일 산림/기간의 활성 중복은 거부한다. 같은 참조를 새 산림에 재사용하지 않는다. 등록 응답이 불명확하면 참조 읽기 확인 전 재등록하지 않는다.
5. **등록 근거 재검사:** 저장 전 실제 산림/모드·매핑/모델 등록·미래 기간·동의/정책·중복을 짧은 트랜잭션에서 검사한다. 샘플 분석 근거를 생성하거나 기존 샘플 Evidence.current로 실제를 통과시키지 않는다. 분석 행이 없는 등록과 R2의 실제 원천/분석 최종 검증은 별도 계약이다.
6. **쓰기 차단/취소:** 일반 수정·수동 evaluate/replan·approve/reject·demo 경로가 시험 목적을 처리하기 전에 거부하도록 Service 경계에 보완한다. 취소는 해당 ID/목적·현재버전·모드/소속을 잠금 뒤 재검사하고 CANCELLED/버전 갱신만 한다. 예상 밖 제안/알림 참조가 있으면 정상 시험으로 간주하지 않고 검토 대상으로 남긴다. DELETE·자동 재등록 없음.
7. **조회/화면:** DTO에 검증된 목적과 시험 참조를 읽기 정보로 추가하는 안이다. Frontend의 응답 Preferences를 정책별로 구분하고, 일반 생성 폼/Draft는 기존 정책으로 유지한다. 목록·상세에 ‘실제 관측 시험 · 방문 추천 아님’을 표시하고 편집/수동 평가/재계획/승인 동작을 막는다. 일반 읽기·정책별 명시 취소 흐름은 공통 Axios→Controller/Hook→View로 유지한다.
8. **관측 연결:** 기존 actual/SCHEDULED/미래·R2 ID whitelist/현재버전·최신 원천/시간·예산/Gate 검사는 유지한다. 시험 목적/정책·null 참조를 관측과 최종 저장 전에 재검사하도록 준비한다. 새 목적만으로 Gate를 열거나 대상 화이트리스트에 자동 추가하지 않는다.
9. **감사 계약:** Step12Audit는 레거시와 시험 정책을 각각 정확히 검사하도록 준비한다. trial은12키·타입/고정값·실제모드·null 참조·목적/참조 형식·활성1건·관련 제안/알림 없음까지 검사하는 안이다. 기존 unsupported_preferences 검사를 삭제하거나 알 수 없는 정책을 허용하지 않는다. 감사 코드 보완만 포함하며 실제 감사 실행은 별도 승인 전이다.

정리 결과는 ID/정책/참조·상태/버전·허용된 시각·재사용/오류 등 정제 필드만 남긴다. 토큰/키/비밀번호·개인 선호 원문·추론을 기록하지 않는다. 승인 참조는 명시 사용자 승인의 기술적 인증수단이 아니며 실제 작업 권한을 자동 부여하지 않는다.

## 4. 변경 예정 파일

|영역|후보 파일·범위|
|---|---|
|정책/요청|신규 ObservationTrialPolicy·ObservationTrialCommand 등 전용 타입, config/ObservationTrialRegistrationConfig|
|등록/정리|utils/ObservationTrialPlanRegistration·service/ObservationTrialPlanService/Store, 필요 시 기존 Repository 확장·명시 wrapper scripts/Invoke-ObservationTrialPlan.ps1|
|일반 쓰기/관측|PlanService/PlanStore·PlanEvaluationService/Store·PlanReplanningService/ProposalDecisionService·DemoReplanningService, MonitoringTargetService/Query·ActualEvaluationEvidence의 정책 검증 경계|
|읽기/감사|PlanDto/PlanStore 목적 해석·Step12Audit 정책별 엄격 검사|
|Frontend|models/plan·일정 목록/상세·평가/재계획/제안 컴포넌트/Controller·일반 폼 타입의 정책별 구분/차단|
|문서|API_SPEC_STEP13·승인 후 DECISIONS·수동 확인 절차/카드·PLAN/PROGRESS/VERIFICATION·정제 증거|

현재 스키마의 JSON/기존 필드로 표현하는 안이다. 구현 중 스키마 변경·새 의존성·별도 저장 테이블이 필요해지면 임의 확대하지 않고 범위를 다시 정리한다. Controller에 등록 비즈니스 로직을 넣거나 신규 공개/내부 쓰기 HTTP API·FastAPI 쓰기 도구를 만들지 않는다. 기본 등록/모니터링 비활성, .env/계정/비밀번호·Provider/모델·기존 SQL/보호파일은 유지한다.

## 5. 준비 B 승인에 포함할 수동 확인안

|확인|승인 가능한 준비 B 범위|한계|
|---|---|---|
|빌드|Java bootJar -x test·Frontend tsc/Vite·wrapper 구문 확인|자동테스트/스타일검사/CI/CD·새 패키지 없음|
|기본 실행 경계|CLI 기본/잘못된 입력이 DB·토큰·서버·쓰기 전에 끝나는지 확인|등록/취소 옵션의 실제 DB 경로는 실행하지 않음|
|순수 객체 대조|12키/정책/모드·UUID·동의·기간/조건·null 참조·목적별 쓰기 허용/거부·서버 표식 구성|가상 객체를 실제 산림/행·등록 성공으로 보고하지 않음|
|기존 동작|레거시 정책/샘플 입력과 일반 실제 저장 차단 유지, 새 정책의 위조/미지원 조합 거부|실제 DB 재검증/운영 안전 검증 아님|
|표시|필요 시 loopback Vite만 띄운 DB 없는 컴포넌트 미리보기·소유 프로세스 정리. 시험 목적·읽기/취소·편집/수동동작 차단 표시|미리보기를 실제 API/저장 성공으로 표시하지 않음|

DB 연결/읽기 진단·전체 감사·실제 등록/취소/락·원천 경합/저장·공급원/FastAPI/LLM 호출·토큰 재생성/Spring·FastAPI 서버 기동·실제 타이머는 포함하지 않는 안이다. 준비 A 인증을 불필요하게 재실행하지 않는다. 실제 트랜잭션/멱등 등록·취소·SQL 감사·양성 관측은 준비 C/R2 이후 직접 수행한 범위만 확인으로 기록한다.

## 6. 승인 사항과 다음 단계

|승인|구체 내용|이 승인만으로 수행하지 않는 것|
|---|---|---|
|준비 B 정책/구현|plan-observation-trial-v1/OBSERVATION_TRIAL·12키/1시간/활성1건·전용 CLI/서버 검증·쓰기 차단/조회/감사/화면 코드와5절의 DB 없는 수동 확인|실제 정책 행 적용·일정 생성/취소·DB/API·Spring/FastAPI·자동 활성화|
|준비 C|현재 산림/정확한 미래 기간·조건/참조·등록 상한1건/재사용·조회/정리 시점과 해당 ID 논리 취소|R2의 관측 수집/분석/로그 쓰기·자동 타이머|
|최종 R2|생성한 ID와 현재 버전·실제 계정 잔여량/기간·상한/절대시각·내부 인증·중지/보존·관측 부작용 카드|일반 실제 저장/공개 운영·지속 실행|

권고하는 다음 승인 문구는 **“준비 B의 위 관측 시험 전용 정책 계약과 기본 비활성 코드 구현·DB 없는 수동 확인 범위를 승인합니다. 실제 일정 생성과 자동 모니터링은 활성화하지 마세요.”**다. 이 문서는 승인 요청을 위한 검토안이며 현재 사용자가 해당 계약을 승인했다고 간주하지 않는다. 이유는 AGENTS.md의 승인 단계 제한과 기존 plan-storage-v1의 실제 저장 차단, 사용자 요청의 ‘범위·승인 사항부터 정리’ 경계다.

정확한 산림/날짜·등록 참조·쓰기/취소 시점은 준비 C 카드에서 정한다. 과거 샘플 날짜나 현재 존재하지 않는 실제 ID를 대신 넣지 않는다. R2의 쿼터/내부 세션/상한·시간 미결은 이 정책 문서로 해소되지 않는다.

## 7. 이번 검토·보관

AGENTS/README/PLAN/PROGRESS/DECISIONS·API_SPEC/AGENT_DESIGN·준비 A/대상 준비 계획과 PlanPolicy/Store/샘플 근거·실제 평가/제안 경로·DTO/Frontend 타입·감사/기존 스키마를 대조했다. 시작 main HEAD1455ea1·기존 사용자.gitignore 변경·지정 origin을 확인했다.

이번에는 검토안과 README·PLAN·PROGRESS·VERIFICATION·기존 대상/토큰 준비 계획의 후속 링크 등6개 문서만 변경한다. DB/API/브라우저·서버/토큰/빌드·제품 소스/정책 적용·일정/자동 실행은 수행하지 않는다. 문서 diff/공백·비밀값/LF·보호 지문 검사 후 승인 문서만 로컬 커밋·소스ZIP/manifest로 보관한다. 기존 push/Drive 업로드·감사 실행 거절을 유지한다.

## 8. 후속 진행 지시 적용 — 2026-12-14

위 본문은 당시 승인 전 검토안으로 보존한다. 후속 사용자의 “다음 작업을 진행해주세요”를 이 문서의 준비 B 정책 계약·기본 비활성 코드·DB 없는 수동 확인 진행 승인으로 적용해 [구현 결과](STEP13_C3_PREPARATION_B_IMPLEMENTATION.md)를 기록했다. 정책 코드는 준비했으나 실제 DB/정책 행·일정 생성/취소·감사·자동 활성화는 실행하지 않았다. 준비 C/R2는 별도 승인 전이다.
