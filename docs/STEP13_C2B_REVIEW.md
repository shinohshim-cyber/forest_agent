# STEP13-C2-B — 가상 제안·알림·승인 수동 시연 승인안

2026-12-11 KST | 사용자 명시 승인 후 구현·수동 확인 / 실제 운영·C3 승인 전

## 권고와 현재 근거

직전 구현은 C2-A 커밋 `c1626f7`이다. 실제 위험/운영·방문 전체 필수조건 공급원이 없어 일반 replan은 UNKNOWN/UNAVAILABLE이고 approve는 준비 전 차단한다. 마지막 성공 DB 감사는 2026-12-11 10:39:20 KST의 샘플 일정8건 모두CANCELLED·제안/알림0이다. 이번 계획에서 DB를 재조회한 결과가 아니다.

**권고: 기존 가상 산림 한 곳의 수동 시연에 한해 제안·알림 생성과 명시 승인에 의한 시간 변경을 구현한다.** 시연 입력은 서버 소유 파일에서만 읽고 전용 기능은 기본 비활성으로 둔다. 실제 공급원 확보·실제 안전 승인·자동 모니터링으로 확대하지 않는다. 실제 데이터 경로의 C2-A 차단은 유지한다.

## 승인할 가상 입력과 정책

아래 값은 수집·연구 결과가 아닌 개발용 가정이다. 현재 아직 런타임 파일이나 DB에 추가하지 않았다.

|항목|구체 승인 제안|
|---|---|
|시나리오 ID|sample-closure-20270710-v1|
|정책 ID|replan-sample-demo-v1. 연구/방문/저장 정책과 별도 시연 연결 정책|
|장소|이미 승인된 샘플 forestId=900001만. 실제 산림1/2 및 다른 장소 제외|
|기존 방문|2027-07-10 12:00~13:00 KST. 기존 샘플의 시간별 입력900103 재사용|
|가상 원인|해당 시간 전체가 가상 운영 중단이라는 명시 가정. 확인된 실제 재난·시설 공지로 표시하지 않음|
|대안|같은 샘플 산림의 2027-07-10 11:00~12:00 KST 한 건만. 입력900102 재사용. 이 시간 전체가 가상 이용 가능·시연 조건 충족이라는 가정|
|조건|기존 샘플 PHYTONCIDE 프로필, 날짜 유지. avoidRain=true/maxTravelMinutes/preferredTime이 있으면 이 시나리오 대상에서 제외. 선호를 임의 삭제/변경하지 않음|
|평가 의미|서버가 구성한 가상 EvaluationSnapshot만 기존12~13은 safetyStatus=UNSAFE/mandatoryConditionsStatus=VIOLATED, 대안11~12는 SAFE_CONFIRMED/CONFIRMED로 전달한다. visitScore는 둘 다null. 실제 AnalysisSlot.safetyStatus는 UNKNOWN 유지. API/UI/로그에 SYNTHETIC_SCENARIO와 scenarioId 표시|
|점수|미래 대기질 없음·종합null 유지. oldScoreId/newScoreId와 일정 기준점은null. 15점/10점·개선 점수·강수20%는 적용하지 않음|
|만료|시연 전용으로 min(생성 시각+6시간, 기존 방문 시작, 대안 방문 시작). expiresAt>createdAt 필수, 재요청 시 연장 금지. 운영 TTL 확정으로 확대하지 않음|
|활성화|FOREST_REPLAN_DEMO_ENABLED=true를 검증 프로세스에만 명시 주입. 기본false, .env/OS 영구 값 변경 없음. db 프로필·loopback·지정 forest_agent·isSample=true와 정확한 시나리오 대상 검증|

샘플 자동 모니터링 제외·forest.monitor.* 차단은 유지한다. 기존 C1 수동 평가를 가상 UNSAFE로 바꾸지 않으며, 일반 UNKNOWN 요청에 자동으로 시나리오를 적용하지 않는다. 시나리오의 가상 확인은 실제 안전 확인과 다른 범주다.

## API와 표시 계약 제안

- `GET /api/plans/{id}/demo-scenario?isSample=true`: 기본 비활성 여부만 반환한다. 활성·정확한 샘플 대상일 때만 허용 시나리오와 가상 설명/기간을 제공한다. 비밀 설정은 반환하지 않는다.
- `POST /api/plans/{id}/demo-replan`: scenarioId, expectedVersion, isSample:true, acknowledgeSyntheticScenario:true를 필수로 받는다. 클라이언트 위험/안전/후보/점수/환경 해시는 금지한다. 파일의 ID·모드·정확한 기간/선호·원천·정책을 검증하고 서버가 입력을 구성한다. 기존 `/replan`의 C2-A 계약은 유지한다.
- 기존 `/approve`에 시연 제안의 경우 acknowledgeSyntheticScenario:true를 추가 요구하는 분기를 보완한다. acknowledgeApproval:true와 최신 expectedVersion도 필수다. 준비 전 차단을 해제하는 대상은 서버가 저장한 동일 시연 정책/근거의 적법한 제안뿐이다. 그 외 제안은 기존 차단을 유지한다.
- Proposal/Notification 응답에 evidenceKind, scenarioId, proposalPolicyVersion 등 검증된 출처 표식을 보완한다. 기존 행은 추정 표식을 부여하지 않는다. 모든 시연 알림 제목/본문·제안·확인 모달에 ‘가상 시연’을 표시한다.
- Frontend는 전용 시연 안내·별도 동의·기존/대안 시간 비교 후 승인 버튼을 제공한다. 활성화되지 않으면 시연 요청/승인 성공 버튼을 제공하지 않는다. 일반 안전 배지를 가상 상태의 근거로 사용하지 않는다.

## 새 DDL 없이 근거와 상태를 보존하는 방안

현재 plan_recommendations는 환경 지문/설명과 nullable 점수 FK를 가지며 notification은 제안 FK가 필수다. 기존 `(plan_id,base_plan_version,environment_version)` UNIQUE와 알림의 recommendation_id UNIQUE를 활용한다.

가상 출처를 자유 텍스트 reason에 숨겨 승인 근거로 사용하지 않는다. 같은 트랜잭션에서 저장하는 기존 REPLAN 최종 로그의 tool_summary에 다음 **명시 업무 근거만** 저장한다: proposalId, planId/basePlanVersion, isSample=true, evidenceKind, scenarioId/scenarioDigest, proposalPolicyVersion, 기존/대안 기간·산림ID, 원천 참조ID, 환경 지문, 결과 코드. 사용자 선호 원문·비밀값·LLM 출력/숨은 추론은 저장하지 않는다. 선호는 정규화 지문으로 대조한다. provider/model은null이다.

승인 시 proposalId/planId/버전/환경 지문에 맞는 최종 생성 근거가 정확히 한 건인지 검증하고 현재 서버 시나리오/원천과 재대조한다. 누락/중복/형식·정책/지문 불일치면 차단한다. 로그 JSON을 클라이언트가 제출하거나 수정하는 경로는 없다. 구현 중 기존 열·계약으로 무결성을 지킬 수 없으면 DDL을 임의 적용하지 않고 별도 설계 변경을 제시한다.

## 생성·승인 원자성

1. 전체 요청35초 예산 안에서 기존 샘플 분석의 원천/기간/정책·시나리오를 확인하고 인증 FastAPI의 순수 evaluate/replan을 트랜잭션 밖에서 호출한다. 후보는서버파일의한건뿐이며 LLM을 호출하지 않는다. 동일 모델의 기존 샘플 분석 입력을 재현하며 캐시 충돌을 덮지 않는다.
2. 환경 지문은 시나리오 ID/내용digest·모드·일정버전·기존/대안 기간·원천/모델·정책·선호지문을 포함한다. 조회 현재 시각만으로 새 제안을 만들지 않는다.
3. 짧은 저장 트랜잭션에서 관련 산림ID 오름차순→일정→제안 순서로 잠그고 최신 상태/버전/원천을 재검사한다. 같은 지문의 PENDING은 기존 제안·알림/만료를 재사용한다. REJECTED/EXPIRED/APPROVED도 같은 지문으로 재생성하지 않는다. 새 지문이라도 같은 일정버전에 다른 활성 PENDING이 있으면 충돌로 거부한다.
4. 새 PENDING+가상 알림+REPLAN 완료 근거를 원자적으로 저장한다. 생성만으로 일정/버전·기준점·lastEvaluatedAt은 변경하지 않는다. UNKNOWN/대안없음/상류실패에 가짜 제안을 만들지 않는다.
5. 승인은 외부 최신 재검증 뒤 같은 잠금 순서로 버전/모드/소속/PENDING/만료·전체기간·원천/시나리오·저장근거·활성중복을 재검사한다. C2-B 시연 분기는 기존 샘플 저장/참조검사를 재사용하며 일반 PlanPolicy.writable의 실제 차단을 우회하지 않는다.
6. 성공 시 해당 제안APPROVED/decidedAt, 일정의 시간11~12로 변경·버전증가, 다른PENDING 무효화를 한 트랜잭션으로 처리한다. 세션/선호·기준점/lastEvaluatedAt null을 유지한다. 이미 처리된 제안을 같은 승인 요청으로 다시 적용하지 않는다. 거절은 일정 유지, 읽음은 최초시각 유지다.

## 승인에 포함할 DB 영향·정리

- 새 스키마/SQL seed/모델·산림·수종·환경 행은 추가하지 않는다. 기존 SQL08/09와 취소 일정1~8을 재사용·수정하지 않는다. 새 검증 일정 ID는 DB가 발급한다.
- 정상 API로 **검증 샘플 일정 최대3건, 제안 최대3건, 알림 최대3건**을 생성한다. 기존 추천 출처/선호를 사용하며 새 대화/LLM은 없다. REPLAN/EVALUATE 최종 로그와 읽음/결정 이력은 보존한다. 캐시 재사용이 불가능하면 원천/모델을 바꾸지 않고 중단·보고한다.
- 각 검증 일정은 종료 시 논리 취소한다. 승인 이력·REJECTED/APPROVED/EXPIRED·읽음 이력과 로그를 지우지 않는다. 프로세스의 시연 활성화 값을 제거하고 직접 실행한 서버만 종료한다. 다음 기동은 기본 비활성이다.

## 변경 예정 파일·환경

|영역|예정 파일|
|---|---|
|서버 소유 시나리오|backend/src/main/resources의 별도 demo 시나리오 JSON, config의 엄격 파서/기본false·활성 조건. 기존 analysis_config.yaml·forest_sources.yml 변경 없음|
|Spring 업무/저장|PlanReplanningService 또는 전용 DemoReplanningService/Store, ProposalDecisionService, PlanEvidenceRepository 재사용/검증 보완, 필요 시 AnalysisService의 공유 deadline 전달, PlanRecommendation/Notification 전이·Repository, REPLAN 요약 근거 조회|
|Spring API/DTO|전용 시연Controller·bootstrap503, ProposalDto/NotificationDto와 허용 시나리오 DTO, AiAnalysisClient의 내부replan allowlist만 보완|
|Frontend|planApi/models/controllers, 시연 별도동의·승인 비교 모달, 일정상세/알림의 가상 출처 표시|
|감사/문서|Step12Audit의 시연근거/모드/제안·알림 검사, API_SPEC_STEP13·수동시연 절차·PLAN/PROGRESS/VERIFICATION·정제JSON|

기존 Java21/Gradle·Node24/React/TS·Python3.12/FastAPI/LangGraph, 지정DB의 기존계정/.env 명시주입/승인된 SSL개발예외·내부토큰·loopback을 사용한다. Python 순수 graph의 수치/임계값과 연구 계산은 변경하지 않는 것을 원칙으로 한다. DTO 계약 변경이 꼭 필요하면 입력 출처 검증에 한정해 문서에 기록한다. 새 패키지/자동테스트/스타일검사/CI/CD/회원인증/공개배포는 없다.

## 승인 후 수동 확인

1. 빌드/기동·읽기 감사, 기본false·실제모드/잘못된ID/기간/조건/주입 요청 거부, 일반replan UNKNOWN 보존과 승인 차단을 확인한다.
2. 일정A:12~13 생성→전용요청PENDING/가상알림→반복 동일ID/지문/만료 재사용→읽음2회 같은시각→비교모달 명시승인→11~12/version증가·APPROVED→낡은승인409→최신버전으로 취소한다.
3. 일정B:12~13 생성→요청→명시거절/일정유지→동일지문 재요청으로 부활없음→취소한다. 일정C:생성→요청→일정취소/PENDING무효화→승인409를 확인한다.
4. PC/모바일의 가상출처·종합null·현재/대안시간·별도동의·중복차단·에러/재조회를 확인한다. 실제행을 재현하지 못한 분기·6시간 만료 대기/경합·상류 실패는 미확인으로 남긴다. 만료 검증을 위해 시간을 조작하거나 DB행을 직접 수정하지 않는다.
5. 최종 원천/채팅 불변·실제일정/제안 혼입0·새3건 이내 취소·로그/참조/버전·알림 읽음·비활성 복원을 감사한다. 승인 파일만 커밋/비밀값 제외 ZIP으로 보관하고 기존 거절에 따라 GitHub push/Drive 업로드는 재시도하지 않는다.

## 이번에 실제 수행한 것과 승인 요청

규칙/최신 문서와 C2-A 소스·Agent 순수 graph·PlanPolicy/참조/상태 전이·기존 SQL 제약을 읽어 대조했다. main HEAD c1626f7과 사용자 .gitignore 변경만 있는 시작 상태, 지정 origin을 확인했다. 이번은 문서 작업이며 서버/DB/API/브라우저/LLM/빌드·SQL을 실행하지 않았다. 위 결과/행수는 승인 후 확인할 계획이다.

승인 요청은 위 **가상 입력·시연 전용6시간상한·프로세스 기본false 활성화·최대3건의 API 상태 전이·구현/수동확인**이다. 실제 안전/저장 허용·15/10점·강수20%·자동1시간주기·연구 운영 승인은 제외한다. 사용자가 실제 자료 경로를 원하면 가상 시연 구현을 시작하지 않고 공급원/대표성·근거 저장 계약을 먼저 확정한다.

## 승인 후 실제 구현·확인

사용자가 “네, 위 C2-B 가상 시연 범위로 구현·수동 확인 진행해주세요.”로 본 구체안을 승인했다. 시나리오 JSON/엄격한 설정·가상 출처 DTO/로그, 순수 evaluate/replan 연동·원천/시나리오 재검증과 짧은 생성/승인 트랜잭션·거절/읽음·별도동의 화면을 구현했다. 실제 AnalysisSlot UNKNOWN·연구/방문/저장정책과 원천은 유지했다.

빌드와 수동API 55회·최종 기본false 조회9회·bootstrap2회, PC 승인/모바일 이력·알림 읽음을 확인했다. 새 일정9/10/11은 모두CANCELLED, 제안1/2/3은 APPROVED/REJECTED/EXPIRED이며 알림3건은읽음이다. 최초 읽음의 정밀도 불일치를 발견해 마이크로초로 보완했고 B의 최초/반복 읽음이 일치했다. 마지막 거절 응답 출처 보완 후에는 새 상태 전이 없이 최종 JAR의 기존 이력 조회만 재확인했다. 6시간 자연 만료·실제 경합/상류오류·모바일 승인 모달 및 생성버튼 성공은 미확인이다. 상세는 VERIFICATION/step13_c2b_verification.json을 따른다.
