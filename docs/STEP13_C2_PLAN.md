# STEP13-C2 — 수동 대안 요청·승인 경계 작업 계획

C2-A 이후의 구체 승인안은 [STEP13_C2B_REVIEW.md](STEP13_C2B_REVIEW.md)다. 기존 가상 산림에 한정한 수동 제안/알림·명시 승인 시연을 사용자 승인 후 구현·수동 확인했다. 시연 전용 TTL/출처 정책이며 실제 운영 정책 승인은 아니다. 실제 경로와 자동 운영은 차단을 유지한다.

2026-12-11 KST | C2-A 사용자 승인 후 구현·수동 확인 / C2-B·C3 별도 승인 전

## 현재 상태와 권고

C1 구현 커밋은 `64541e2`다. 명시 수동 평가·UNKNOWN 요약·로그 재사용과 기존 제안 거절·알림 읽음 경계가 구현됐다. 마지막 DB 감사는 2026-12-11 10:19:40 KST이며 샘플 일정 7건 모두 CANCELLED, 실제 일정·제안·알림 0건이다. 이번에는 DB를 다시 조회하지 않았다.

다음은 **C2-A: 근거 부족 시 쓰기를 차단하는 수동 대안 요청·승인 API와 화면 연결**을 권고한다. 현재 자료로 성공 제안이나 승인 전이를 시연할 수 있다는 뜻은 아니다. C2-B의 제안 생성·승인 성공과 C3 자동 운영을 분리한다. 연구 모델과 실제 저장 차단, 샘플 기준점·lastEvaluatedAt null 정책을 유지한다.

## 기존 설계와 충돌·미확정 사항

|항목|현재 제약|처리 제안|
|---|---|---|
|안전·운영·필수조건|Spring은 UNKNOWN만 구성하고 Python replan은 SAFE_CONFIRMED/CONFIRMED 후보를 요구한다.|UNKNOWN을 안전 확인으로 바꾸지 않는다. 근거 부족 결과와 일정 유지 경로를 연결한다.|
|실제 일정 승인|PlanPolicy.writable은 실제 저장·수정을 거부한다.|approve가 이를 우회하지 않는다. 실제 허용은 별도 저장 정책/공급원 승인 후다.|
|샘플 승인|기존 동의는 가상 UNKNOWN 일정 저장만 허용한다.|이를 안전 확인·위험 해소·제안 승인 동의로 재사용하지 않는다.|
|점수·임계값|미래 대기질이 없어 종합 점수·기준점은 null이다. 15점 하락/10점 개선은 미승인이다.|점수 비교를 활성화하거나 결측을 0점으로 채우지 않는다.|
|만료|6시간은 미승인 초기 제안이다.|C2-A는 새 제안을 저장하지 않아 TTL을 적용하지 않는다. C2-B 검토안은 min(생성+6시간, 기존 방문 시작, 대안 방문 시작)이며 별도 확정한다.|
|알림 FK|notification은 제안 FK가 필수다.|UNKNOWN/대안 없음은 요청 결과로 표시한다. 알림용 가짜 제안을 만들지 않는다.|
|제안 근거 저장|위험/운영의 구조화 근거 전용 열이 없다.|C2-B 전에 출처·대상 기간·발표/유효 시각·정책·원천 참조의 보존/재검증 계약을 확정한다. reason이나 점수 ID만으로 승인하지 않는다.|
|자동 설정|C1은 생성/모니터링 활성화와 주기 지정을 거부한다.|C2-A에서도 차단을 유지한다. 수동 요청이 자동 설정을 켜지 않는다.|
|긍정 검증|적법한 PENDING/알림 행과 검증된 안전 대안이 없다.|직접 SQL·가짜 행 없이 미확인으로 남긴다. 합성 시연은 입력/가상 표시/고정 기간/영향/정리의 구체안을 별도 승인받는다.|

## C2-A 구현 승인 범위 제안

1. `POST /api/plans/{id}/replan` 보완 API를 제안한다. 본문은 isSample, expectedVersion, acknowledgeSampleEvaluation만 받는다. 현재 일정의 모드·활성/미래·버전·샘플 동의를 먼저 검증한다. 클라이언트 후보/점수/안전/환경 지문은 받지 않는다.
2. C1의 서버 평가 근거를 재사용한다. 과거 로그만 믿지 않고 현재 버전/근거를 다시 확인한다. 현재 UNKNOWN이면 `UNAVAILABLE`/`REPLAN_NOT_JUSTIFIED`로 응답하고 제안·알림·일정을 변경하지 않는다. 상류 실패는 502/503/504로 구분한다. LLM 호출은 없다.
3. 확인된 위험/후보 공급원이 없으므로 공개 요청으로 SAFE_CONFIRMED 후보를 주입하지 않는다. AiAnalysisClient의 replan 허용·후보 수집·정상 PROPOSED 저장은 C2-B 근거 계약 승인 후다. C1 평가 재사용으로 생기는 기존 EVALUATE 최종 로그 외 새 실행 로그 유형은 도입하지 않는다.
4. 원본 설계의 `POST /api/plans/{id}/approve`를 연결한다. 본문은 proposalId, expectedVersion, isSample, acknowledgeApproval만 받으며 마지막 값은 true여야 한다. 없는 제안/잘못된 모드·소속·버전/만료·처리 완료/비활성 일정을 구분해 거부한다. 적법한 PENDING이 있어도 C2-B 정책·근거 검증이 준비되지 않으면 `PROPOSAL_APPROVAL_UNAVAILABLE`409로 거부한다. C2-A에서 APPROVED·일정 변경은 허용하지 않는다.
5. 외부 HTTP는 잠금 트랜잭션 밖이다. 필요한 짧은 검증 트랜잭션은 산림 ID 오름차순→일정→제안 순서를 지키고 Controller는 위임한다. 잘못된 요청은 평가 로그 생성 전에 거부한다.
6. Frontend 공통 Axios→Controller/Hook→View로 수동 요청 결과를 연결한다. UNKNOWN·근거 부족·일정 유지와 시간초과 후 재조회를 표시한다. 승인 기능 미제공을 설명하고 성공 가능한 승인 버튼을 표시하지 않는다. 기존 거절/읽음을 유지하고 쓰기 자동 재전송·중복 제출을 금지한다.

이 승인은 새 제안/알림 INSERT·APPROVED 전이·승인 일정 변경·합성 안전 자료·임계값/만료 확정을 포함하지 않는다. monitor-observe-v1/plan-storage-v1을 유지하며 새 운영 정책 버전은 C2-B에서 제안한다.

## C2-B·C3 별도 승인 조건

- 공식 위험/운영·전체 방문 기간의 필수조건·대안 공급원 또는 격리된 합성 시연 입력의 구체안이 필요하다. 가상 자료로 실제 안전을 승인하지 않는다.
- 동일 장소 다른 시간→다른 장소 순서와 유한 탐색 범위, 기존/대안 전체 기간, 환경 지문/최신성/동일 정책 비교·만료를 확정해야 한다. UNKNOWN은 일정 유지다.
- 생성은 잠금 후 일정 버전/환경 지문 중복을 확인하고 PENDING+알림을 원자적으로 저장해야 한다. 승인은 외부 최신 재검증 뒤 산림 순서 잠금→일정→제안, 버전/만료/모드/참조·중복 재검사와 APPROVED/일정 갱신/다른 PENDING 무효화를 하나의 트랜잭션에서 처리해야 한다. 이 문서는 해당 구현 승인이 아니다.
- 15점/10점·강수 POP20%·1시간 주기·연구 운영 승인·실제 일정 허용은 미확정이다. C3 Scheduler는 시작하지 않는다.

## 변경 예정 파일

|영역|C2-A 예정 파일|
|---|---|
|Spring API|controller/PlanEvaluationController.java 또는 전용 PlanReplanningController.java, DatabaseUnavailableController.java, dto의 재계획 요청/결과·승인 요청|
|Spring 업무/저장|service/PlanReplanningService.java, ProposalDecisionService.java의 승인 검증 위임, 기존 PlanEvaluationService/Store의 재사용 경계. 필요한 Repository 읽기/잠금만 확장|
|Frontend|api/planApi.ts, models/plan.ts, controllers/useEvaluationController.ts 또는 전용 Hook, components/EvaluationPanel.tsx, views/PlanDetailView.tsx|
|문서|API_SPEC_STEP13, MANUAL_SCENARIOS_STEP13_C2, STEP13_C2_PLAN, PLAN/PROGRESS/VERIFICATION 및 정제 수동 관측 JSON|

Python/연구 엔진/YAML·새 의존성·DDL/seed·.env/계정/비밀번호·.editorconfig/사용자 .gitignore는 변경 대상이 아니다. 구현 중 범위를 넘어서는 정책 충돌은 임의로 확정하지 않는다.

## 필요한 환경과 승인 후 수동 확인

기존 Java21/Gradle, Node24/React/TypeScript, Python3.12/FastAPI와 설치된 의존성을 사용한다. 지정 forest_agent DB의 기존 .env를 허용 변수만 명시 주입하고 승인된 개발 SSL disable 예외만 사용한다. 루프백 Spring/FastAPI/Vite와 동일 내부 토큰이 필요하며 LLM은 호출하지 않는다. 새 도구·자동 테스트·스타일 검사·CI/CD는 없다.

1. Java bootJar -x test, Frontend npm run build와 서버 기동을 확인한다. 계획 단계에서는 실행하지 않는다.
2. 읽기 감사 후 기존 승인 샘플·기간·추천 출처로 API 일정 1건을 생성한다. 대안 요청의 UNKNOWN 기반 UNAVAILABLE·제안/알림 증가 없음·기준점/lastEvaluatedAt null·일정 버전 불변을 확인하고 명시 논리 취소한다. 새 LLM/SQL seed는 없다.
3. 낡은 버전·다른 모드·동의 누락·후보/점수 주입·취소 일정, 없는 제안의 승인, bootstrap503을 확인한다. 적법한 PENDING 승인 차단/만료/경합·상류 실패는 실제 실행할 수 없으면 미확인으로 남긴다.
4. PC/모바일에서 대기·중복 차단·근거 부족/일정 유지·오류/재조회를 확인한다. 자료 없는 정상 생성/승인/거절/읽음 성공을 주장하지 않는다.
5. 검증용 프로세스만 종료하고 최종 읽기 감사·결과/미확인을 문서화한다. 승인 파일만 커밋하고 비밀값 제외 ZIP/manifest를 만든다. 기존 거절에 따라 GitHub push/Drive 업로드는 재시도하지 않는다.

## 이번 계획 작성의 실제 확인

AGENTS/README/PLAN/PROGRESS/DECISIONS, STEP13_C_PLAN·API/Agent 설계와 C1 평가·PlanPolicy/PlanStore·제안 모델/거절·Python 순수 재계획·YAML을 대조했다. main HEAD64541e2와 사용자 .gitignore 변경만 있던 시작 상태를 확인했다. 소스 구현·DB/API/브라우저·빌드·LLM·SQL은 새로 실행하지 않았다. 위 수동 확인 목록은 실행 결과가 아니다.

## C2-A 승인 후 실제 결과

사용자가 “네, 위 C2-A 범위로 소스 구현 진행해주세요.”로 승인했다. Spring PlanReplanningService/DTO·공개 replan/approve·bootstrap503, 기존 거절 트랜잭션의 승인 준비 전 차단과 Frontend 대안 요청/결과 표시를 구현했다. 기존 evaluate의 최신 근거/버전 검사와 EVALUATE 로그만 재사용하며 Python replan 허용/새 제안·알림/일정 승인 변경은 추가하지 않았다.

Java/Frontend 빌드·공개 API27회(초기 생성 충돌1회 포함)·bootstrap2회·PC1280/모바일375를 확인했다. 샘플8은 생성/요청 후 CANCELLED/v1이며 UNKNOWN 로그72만 추가됐다. 초기 실행기의 신선도 추가 주입은 기존 샘플 분석과 충돌해409로 차단됐고 데이터 변경 없이 이전 C1과 동일한 실행 설정으로 재현했다. 실제 PENDING이 없어 승인 최종 차단·만료/소속/경합의 행 기반 검증은 미확인이다. 상세는 VERIFICATION·step13_c2a_verification.json을 따른다.
