# STEP13 — React 화면·지도·일정·알림 개발 계획

2026-12-10 KST | **13-A·13-B 사용자 승인 후 구현·수동 확인 / 13-C 별도 승인 대기**

사용자는 step12-demo-v1 권고안 확정과 이 계획의 작성까지 승인했다. 시연은 Ollama gemma4:e2b 명시 실행·완전한 방문일 문장·기존 샘플 참고 비교를 기준으로 한다. .env 기본 선택/Provider·DB 계정/비밀번호·연구 모델은 유지한다. 후속 사용자 지시 “네, 13-A 화면 구현 진행해주세요.”에 따라13-A Frontend를 구현했다. 새 SQL·일정/알림 쓰기·13-B/C·정책 임계값 활성화는 승인 범위에 포함하지 않는다. 아래 계획의 예정 항목과 실제 결과는 구분하며 최신 수행 기록은 MANUAL_SCENARIOS_STEP13_A/VERIFICATION을 따른다.

## 현재 구현과 이번 목표

|영역|현재 확인한 파일/상태|STEP13에서 할 일|
|---|---|---|
|Frontend|App.tsx의 /는 HealthView, apiClient/healthApi/useHealth만 구현. MVC용 디렉터리는 존재|AppShell·라우트·DTO·기능별 API·화면 Controller/Hook·공통 상태/차트·지도 구현|
|HTTP|공통 Axios /api·30초·오류 변환, Vite→8080 proxy 존재|재사용하고 Agent 호출만120초. AbortSignal/요청 순서로 늦은 응답 차단|
|산림/분석/대화|Spring Forest/Analysis/Agent/Map Controller와 Service 구현|기존 공개 계약 연결. View 직접 HTTP·FastAPI/내부 API 직접 호출 금지|
|지도|Kakao Local 검색만 Spring에 존재, JS SDK 로더/마커 없음|실제2곳의 승인 WGS84 좌표만 지도 표시. 키/도메인 미설정·SDK 실패 시 목록 유지|
|일정/제안/알림|VisitPlan/PlanRecommendation/Notification 엔티티만 존재. 해당 Controller/Service/Repository 없음|별도 Spring 구현이 필요한 범위. 화면만 연결해 완료 처리하지 않음|
|모니터링|Spring Scheduler 없음. FastAPI evaluate/replan 순수 처리만 존재|기본 비활성인 Spring 실행 경계·최신 입력 검증·로그/제안 저장을 조건부 구현|
|데이터|마지막14:43:55 KST 기록:실제 산림2/가상 샘플1, 일정·제안·알림각0|과거 기록임을 보존. 새 DDL/seed 재실행 없이 구현 승인 후 현재 상태를 다시 확인|

목표는 기존 API를 정직하게 보여주는 개인 시연 화면부터 완성하고, 일정 쓰기와 능동 재계획은 필요한 정책/자료 확인을 거쳐 연결하는 것이다. 자유로운 자연어 정확성, 실제 연구 운영 검증과 남은3곳 확보는 STEP13 화면 완료와 구분한다.

## 실행 순서와 승인 경계

|단계|권고 범위|완료 기준/진입 조건|
|---|---|---|
|13-A — 우선 구현 권고|Frontend 조회·지도·상세/차트·비교·제한 샘플 AI. 일정/알림은 연결 대기 상태 표시|기존 API만 연결. 일정/제안/알림 쓰기·Scheduler·새 SQL 없음. 이 계획에 대한 사용자 승인 후 착수|
|13-B — 별도 승인|Spring 샘플 일정 CRUD와 목록/상세·알림 읽기 API, Frontend 일정 연동|아래 샘플 저장/UNKNOWN·중복 정책과 DTO 보완안을 검토한 뒤 승인. 실제 UNKNOWN 일정 저장은 기본 거부 제안|
|13-C — 조건부 승인|Spring 모니터링·제안·승인/거절·알림 연결|신뢰할 위험/필수조건·대안·만료/주기 정책 또는 별도 승인된 합성 시나리오 필요. 기본 비활성 유지|

1인5일 중 화면/연동 일차의 남은 시간을 기준으로13-A부터 작은 완료 단위로 진행한다. 13-B/C를 포함해 실제 변화→검증된 대안→승인까지 하루에 모두 완료한다고 약속하지 않는다. 자료·정책이 미확정인 기능은 명시적으로 연결 대기로 남기고 임의 데이터/점수로 메우지 않는다. 구현 단위별 PROGRESS/VERIFICATION·커밋/백업 후 다음 범위를 승인받는다.

기존 일정의4일차는13-A 화면/연동 우선,5일차는 통합 수동 확인·수정·발표 기록을 확보하는 순서로 제안한다. 13-B/C는 별도 승인/자료 준비와 남은 시간을 확인해 배치한다. 이 단계 분리로 PRD 필수 FR-09~12가 완료되거나 선택 기능으로 바뀌는 것은 아니다. 일정/모니터링이 미구현이면 해당 필수 요구사항 미달을 그대로 기록한다.

## 13-A 화면과 MVC 연결

UI_UX의 자연색 계열·PC1440px/모바일375px·접근성 레이블/키보드 포커스를 기준으로 제안한다. 화면에 구현 파일명·DB명·내부 도구/추론은 노출하지 않고, 사용자에게 필요한 자료 상태·시각·출처·제약을 표시한다.

|경로|화면·데이터 흐름|
|---|---|
|/|대시보드. 실제/샘플 모드와 기준 날짜, 실제 산림 목록/연결 상태, 플래너 진입. 일정/알림 미구현을0건으로 꾸미지 않음|
|/forests|목록/지도. 검색·페이지·선택 동기화, 좌표/키·SDK 실패 시 목록 대체. 샘플 모드는 시연 배지와 가상 위치 안내, 실제 지도 마커로 오인시키지 않음|
|/forests/:id|상세. 산림/수종·환경·분석/예보·출처/버전/발표·대상·관측 시각. 실제 DRAFT 계산 UNAVAILABLE·운영/위험 미확인 표시|
|/compare|동일 모드/동일 대상 시각의 장소 최대3곳 비교 제안. 실제 현재2곳/샘플1곳 제약을 표시하고 서로 섞지 않음. 샘플3시간대 비교와3장소 비교를 구분|
|/planner|방문일 입력·조건 요약·승인된 예시 문장/새 시연 대화·참고 결과. 샘플 기본값2027-07-10/PHYTONCIDE. 실제 자유 대화는 실험적 상태와 오류/명확화를 표시|
|/plans, /notifications|13-A에서는 기능 연결 대기 화면. 미구현 API를 호출하거나 가짜 일정/알림·승인 버튼을 제공하지 않음. 13-B/C 승인 후 실제 연동|
|/health|기존 HealthView를 보존해 연결 상태 확인. 일반 사용자 화면의 가짜 Agent 진행 단계로 사용하지 않음|

View/Component → Controller 또는 Hook → 필요 시 Service → 기능별 src/api → apiClient의 흐름을 유지한다. 단순 조회는 불필요한 Service 래퍼 없이 Controller→api로 연결한다. 지도는 SDK 로더 Service/컴포넌트를 분리하며 Kakao REST는 Spring만 호출한다.

- bigint ID/version은 문자열로 보존한다. null은0/안전/건조/점수 없음과 구분한다. 숫자 표시는 포맷만 하고 SI·가중치·순위·점수를 브라우저에서 다시 계산하지 않는다.
- KST 일시를 명시적으로 ISO8601 +09:00으로 만들고 서버에서 다시 검증한다. 브라우저 로컬 시간대에 맡기지 않는다. 조회는 from 포함/to 제외·최대72시간과 실제 제공 범위를 지킨다. 샘플 차트는10~13시KST의 기존3개 슬롯을 사용한다.
- 차트 결측은 선을 끊고 표 대체를 제공한다. 추정 농도 ng/Sm³, 상대 추정 지수, 종합 방문 점수를 별도 표시한다. 현재 미래 대기질 미확보로 종합 점수null이며 실측/건강 기준/안전 보장으로 표시하지 않는다.
- 모드·날짜·선택 변경 시 진행 요청 취소와 요청 순서 검사를 수행하고 대화/선택/추천을 분리한다. 다른 모드 ID의404를 자동으로 반대 모드 조회로 재시도하지 않는다.
- sessionId 없는 새 대화는 사용자가 명시 시작한다. CLARIFICATION/missingFields는 그대로 보여주며 날짜를 임의 보충하거나 성공 문구로 바꾸지 않는다. 알려진 날짜 보충502는 원래 조건/일정을 보존해 오류로 표시한다.
- AI 중복 제출을 막고 실제 이벤트가 없는 단계별 진행 표시는 만들지 않는다. 409 SESSION_BUSY/SESSION_MODE_CONFLICT,429/502/503/504와 일반 네트워크 실패·취소를 구분한다. 변경 POST/PUT/DELETE의 자동 재시도는 하지 않는다.
- 폼 선택값과 해석된 응답 조건이 다르면 이를 명시하고 선택값을 조용히 덮어쓰거나 그 상태로 일정 저장하지 않는다. 사용자 응답/출처는 텍스트로 렌더링하고 LLM 생성 URL/좌표/수치를 지도·링크·계산 근거로 채택하지 않는다.

## API 재사용과 새 계약 제안

아래 새 API는 **계획이며 현재 구현/승인된 동작이 아니다.** 기준은 API_SPEC v1.2와 실제 STEP11/12 Controller다. 구현 전에 API_SPEC_STEP13.md에 구체 DTO/에러를 보완하고 원본 v1.1/v1.2를 보존한다.

|분류|경로/처리|
|---|---|
|13-A 기존 조회|GET /api/forests, /{id}, /{id}/weather, /{id}/air-quality, /{id}/analysis, /{id}/forecast. 실제 Service 응답의 배열/UNAVAILABLE 분기를 구분|
|13-A 기존 AI|POST /api/ai/chat, /recommend; GET /api/ai/sessions, /sessions/{id}/messages. 공통 Axios의 호출별120초·sample/live 분리|
|기존 지도 검색|GET /api/map/search만 구현됨. /api/map/route·이동시간 제공은 미구현/조건부, 직선거리·LLM으로 대체하지 않음|
|13-B 신규 일정|GET /api/plans, /{id}; POST /api/plans; PUT /{id}의 expectedVersion; DELETE /{id}의 quoted If-Match. 삭제는 CANCELLED 논리 취소|
|13-B/C 신규 조회|GET /api/plans/{id}/recommendations, /api/notifications; PATCH /api/notifications/{id}/read. notification 조회는 실제 테이블 결과만 제공|
|13-C 신규 결정|POST /api/plans/{id}/approve, /reject. proposalId/expectedVersion·현재 환경/상태/만료 재검증. FastAPI 쓰기 도구 추가 없음|

새 Plan/Proposal/Notification DTO에 연결된 forest/plan에서 유도한 isSample 표시와 목록의 모드 필터를 추가하는 보완안을 제안한다. visit_plans에 is_sample 컬럼은 없으며 forest FK로 구분하도록 API_SPEC에 이미 명시돼 있다. 세션/산림/분석/제안의 모드 일치와 변경 전후 모드 불변을 Service에서 검사한다. 필터 추가 없이 클라이언트가 일부 페이지를 필터링한 결과를 전체 개수라고 표시하지 않는다.

13-B의 CreatePlan은 기존 forestId/startAt/endAt/preferences/sessionId/recommendationMessageId/recommendationRank를 재사용한다. 클라이언트 농도/점수/안전 상태는 받지 않는다. recommendationMessageId/rank를 받으면 저장된 assistant 스냅샷 소유 세션/모드·장소/시간/조건 일치와 최신 근거를 서버가 확인한다. 임의 메시지 ID/다른 모드의 추천을 일정 근거로 쓰지 않는다.

## 13-B 저장 정책 제안과 트랜잭션

이 절의 동작은 구현 승인 전에 확정할 권고안이다. 기존 승인된 샘플 추천 범위를 일정 저장 승인으로 확대하지 않는다.

- **샘플 일정:** 별도 acknowledgeSample=true 제안 필드를 요구하고 가상 일정/안전 미확인 안내 후 명시 확인으로만 저장한다. 이는 안전 추천 승인이 아니다. 현재 UNAVAILABLE 방문 점수는 비교 가능한 기준점으로 채택하지 않고 visitScoreId는null로 저장하는 안이다. 샘플 일정은 실제 모니터링 대상에서 제외한다.
- **실제 일정:** 현재 UNKNOWN/필수조건 미확인 상태에서는 저장을 거부하는 보수적 기본안을 제안한다. 미검증 실제 수동 일정 저장을 허용하려면 별도 정책 결정을 받는다. UNSAFE는 샘플 여부와 관계없이 저장/변경을 거부한다.
- preferences는 Conditions 기반 허용 키/타입·현재 버전만 사용하고 임의 가중치/숨은 추론·키를 저장하지 않는다. 날짜/시간/모드·추천 근거·예보 제공 범위를 검증한다. 상태는 기존 SCHEDULED/CANCELLED/COMPLETED를 유지하고 UI의 '재검토 필요'를 새 DB enum으로 만들지 않는다.
- 외부 HTTP/분석 확인은 DB 트랜잭션 밖에서 수행한다. 저장 직전 짧은 트랜잭션에서 산림/세션·참조 분석 스냅샷/모드·expectedVersion을 재확인한다. JPA @Version/필요 잠금을 사용하며 Controller에 비즈니스 로직을 넣지 않는다.
- 같은 산림/시각/세션/정규화 선호도의 활성 일정 중복 저장은409로 거부하는 안이다. 모든 생성/관련 변경 경로가 같은 산림 행 잠금 순서를 따르고 잠금 뒤 중복을 재조회하도록 설계한다. 신규 인덱스/테이블 없이 가능한지 구현 시 확인하며, 불가능하면 SQL 검토안을 별도로 제출한다. 단순 버튼 비활성화나 메모리 캐시를 영속 중복 방지라고 주장하지 않는다.
- 변경/취소는 버전 충돌409, 없는 일정404를 구분한다. 취소 후 모니터링/승인을 막고 기존 제안을 무효화한다. 네트워크 타임아웃이 저장 실패를 보장하지 않으므로 자동 재전송 대신 서버 목록/상세로 상태 확인을 안내한다.

13-B 수동 실행은 새 샘플 일정/취소 기록을 만들 수 있는 별도 범위다. 승인되면 API를 통한 대상·증가량·참조 FK·모드·버전을 확인하고 이력을 보존한다. 이전 SQL08/09·스키마·계정/권한 SQL은 재실행하지 않는다. DDL이 필요해지면 이유/대상/구체 SQL과 영향 확인 후 별도 승인받는다.

## 13-C 모니터링·알림·승인 설계 제약

1. Scheduler는 Spring에 두고 초기 enabled=false를 권고한다. 실제 SCHEDULED·미래·비샘플 일정만 대상이다. 주기/일회 실행 경계·외부 API 쿼터를 확인해 명시 승인 전 운영 스케줄을 활성화하지 않는다.
2. 최신 분석·위험·필수조건을 수집하고 FastAPI 순수 evaluate/replan 계약을 재사용한다. 점수/기준 누락·위험/운영·이동 조건 미확인은 UNKNOWN으로 남기며 기존 일정과 점수null을 유지한다. 신뢰할 수 있는 위험 자료 없이 SAFE_CONFIRMED/UNSAFE를 만들어 보내지 않는다.
3. 15점 하락/10점 개선/6시간 만료/강수 회피 POP20%·주기1시간은 확정 정책이 아니다. 새로 승인된 설정/버전이 없으면 관련 분기는 비활성으로 둔다. 연구 SI/1500/visit-v1 가중치는 그대로다.
4. 환경 해시는 실제 예보/관측·유효시각·위험 근거·수종/매핑·모델/정책·프로필/선호도에서 정규화해 생성한다. 단순 조회 시각 변경만으로 새 제안을 만들지 않는다. 기존 UNIQUE(plan_id,base_plan_version,environment_version)와 notification의 recommendation_id UNIQUE를 사용한다.
5. UNKNOWN은 제안을 만들어 알리지 않는다. notifications는 recommendation FK 필수이므로 단순 자료 부족 알림을 가짜 제안에 연결하지 않는다. UI의 평가 상태를 기존 EVALUATE 실행 로그의 명시 결과 요약/lastEvaluatedAt에서 제공하는 DTO 보완안을 검토한다. 숨은 추론이나 새 PlanStatus를 저장하지 않는다.
6. 검증된 대안이 있을 때만 만료 정책에 따라 PENDING 제안/알림을 짧은 트랜잭션에서 생성한다. 만료 정책 미승인 상태에서는 expires_at NOT NULL을 임의 시간으로 채우지 않는다. 현재 자료만으로 실제 정상 제안 생성 시연이 가능하다고 가정하지 않는다.
7. 승인 전 최신 환경 확인을 트랜잭션 밖에서 수행하고, 안에서는 plan/proposal 잠금·버전·PENDING·만료·환경 지문/참조 스냅샷·모드/조건을 재검증한다. 일정 갱신·버전 증가·제안 APPROVED·다른 오래된 PENDING 무효화를 원자적으로 수행한다. 재검증 실패/UNKNOWN이면 일정 변경 없이409/자료 불가를 반환한다.
8. 거절은 기존 일정의 장소/시간을 유지하며 제안 상태만 변경한다. 만료/이미 처리된 제안·취소된 일정의 결정을 차단한다. PATCH read는 읽음 시각을 멱등 처리한다. SMS/메일·자동 일정 변경·공개 배포는 추가하지 않는다.

현재 실제 위험/필수조건 및 미래 대기질 공급원이 없어 실제 변화→안전한 대안→승인의 정상 흐름은 미확인이다. 긍정 시나리오 확인이 필요하면 별도 명시 샘플 시나리오/구체 SQL·정책 승인안을 먼저 제시한다. 임의 seed·위험 신호·프로필 점수를 생성해 전체 완료로 표시하지 않는다.

## 충돌·미확정 사항

|항목|대응|
|---|---|
|원본 문서의 DB 미접속/앱 계정 분리/루트 env.example 계획|역사적 설계로 보존. 최신 DECISIONS의 지정 DB·기존 계정/비밀번호·승인된 SSL disable 개발 예외를 적용. 루트 env.example 재생성 없음|
|UI 단계 진행/안전색/빈 숫자|실제 이벤트 없는 진행 단계를 표시하지 않고, null/UNKNOWN을0/안전/빈 일정0건으로 바꾸지 않음|
|시연 모델 vs 기본 환경|시연 표준은 명시 gemma4:e2b. .env 기본 gemma2 그대로. 새 모델 설치/자동 fallback 없음|
|짧은 날짜·후속 대화502|전체 방문일 문장/명시 새 시연 대화로 제한하고 미해결로 표시. 입력을 몰래 고치거나 자유 대화 완료로 평가하지 않음|
|Kakao JS 키/등록 도메인|REST 키와 별개. 현재 값/권한 미확인. 브라우저 공개용 JS 키만 명시 제공하고 실제 지도 검증 전 미확인 표시|
|일정의 모드·평가 상태|mode는 forest FK 유도, status enum은 유지. mode 필터/DTO·평가 요약 확장은 STEP13 계약 제안으로 승인 후 반영|
|샘플/UNKNOWN 저장·중복 정책|13-B 권고안은 별도 결정 필요. 원본 API의 추천 저장 검증을 생략하지 않음|
|주기/임계값/만료·알림 FK|13-C 별도 결정. 승인 없는 값을 config/DB에 넣지 않으며 자료 부족 알림용 DDL을 자동 생성하지 않음|
|남은 실제3곳·수종·운영/위험·이동·미래 대기질|기존 미결 유지. 클라이언트 생성 값·직선거리·과거 관측으로 대체하지 않음|

## 개발 환경과 변경 예정 파일

기존 Node24/Java21/Python3.12 환경과 package-lock/requirements·Gradle을 유지한다. 설치 확인값은 package.json/DEPENDENCIES 기준 React19.3.1/Router7.18.7/Axios1.22.0/Recharts3.11.3/Vite8.4.2/TypeScript7.0.2/Tailwind4.3.5다. 새 버전/패키지는 권고하지 않았으며 SDK 타입은 필요한 최소 범위로 선언하는 안이다. 실제 빌드/SDK 호환성은 구현 시 확인한다.

Frontend5173·Spring8080·FastAPI8000·Ollama11434의 loopback 실행을 사용한다. Frontend에는 VITE_API_BASE_URL=/api와 지도용 VITE_KAKAO_MAP_JS_KEY만 제공한다. 내부 토큰·DB/공공 REST/Groq 키를 VITE_ 이름으로 전달하지 않는다. 설정 파일 자동 로딩을 가정하지 않고 제공 위치/실제 주입을 확인하며 비밀값을 출력하지 않는다. 두 서버는 동일 내부 토큰·Spring db 프로필·기존 개발 SSL 예외를 사용한다. 실제 환경 조회가 필요한 실행에만 기존 승인된10/240/120분 참고 관측 정책을 명시 주입한다.

Kakao 공식 [Web 가이드](https://apis.map.kakao.com/web/guide/)에서 JavaScript 키/등록 도메인·위도/경도 순서를 확인했다. [Vite 환경변수 안내](https://vite.dev/guide/env-and-mode.html)의 VITE_ 클라이언트 노출과 실행 시 주입 우선순위를 확인했다. 실제 키 값이나 현재 도메인 등록 상태를 확인한 것은 아니다.

|범위|예정 파일/역할|
|---|---|
|13-A 진입/라우트|frontend/src/App.tsx, routes/AppRoutes.tsx, components/layout/{AppShell,Sidebar,MobileNav}.tsx, styles.css. 기존 main/HealthView 재사용|
|13-A API/타입|api/{apiClient,forestApi,analysisApi,agentApi}.ts; models/{api,forest,environment,analysis,agent}.ts. 기존 healthApi/models 보존·공통 오류 타입 필요한 경우 분리|
|13-A 흐름|controllers/{useForestController,useForestDetailController,usePlannerController,useCompareController}.ts, 필요 hooks/서비스. 상태·취소·모드/조건 일치 검사|
|13-A 화면/표현|views/{DashboardView,ForestsView,ForestDetailView,CompareView,PlannerView,PlansView,NotificationsView}.tsx; components/{ForestCard,ScoreCard,SourceInfo,DataStatus,ForecastChart,SpeciesChart,RecommendationCard,ConfirmDialog}.tsx|
|13-A 지도/유틸|services/kakaoMapLoader.ts, components/KakaoMap.tsx, models/kakao.d.ts, utils/{dateTime,format}.ts. 공개 JS 키/좌표 검증과 실패 시 목록 유지|
|13-B Backend|controller/{PlanController,NotificationController}.java; service/{PlanService,PlanStore,NotificationService}.java; repository/{VisitPlanRepository,PlanRecommendationRepository,NotificationRepository}.java; dto의 일정/알림 요청/응답/Preferences; 기존 model의 상태 전이 메서드·bootstrap503 보완|
|13-B Frontend|api/{planApi,notificationApi}.ts, models/{plan,notification}.ts, controllers/{usePlanController,useNotificationController}.ts, 해당 View/확인 모달|
|13-C Backend|scheduler/PlanMonitorScheduler.java, service/{PlanMonitoringService,ProposalService,ProposalStore,EnvironmentVersionService}.java, 모니터링 설정/DTO·후보 제한 수집. 기존 AiAnalysisClient/순수 evaluate/replan 재사용|
|문서/수동 실행|API_SPEC_STEP13/MANUAL_SCENARIOS_STEP13, 필요 실행기/DEPENDENCIES/README/DECISIONS/PLAN/PROGRESS/VERIFICATION. 정책 파일은 명시 승인된 값만 별도 버전으로 추가|

이 목록은 예상 파일이며 작은 관련 타입은 합칠 수 있다. .editorconfig와 원본 설계/기존 SQL·사용자 .gitignore/.env를 보존한다. Frontend2spaces/Java·Python4spaces·UTF-8 LF를 적용한다. 자동 테스트/스타일 검사/CI/CD 파일은 추가하지 않는다.

## 구현 후 수동 확인·완료 기준

아래는 **앞으로 수행할 계획**이다. 이번 문서 작성에서 서버/화면/DB를 실행한 결과가 아니다.

1. 13-A:기존 npm run build(tsc/Vite) 후5173/8080/8000을 명시 실행한다. PC1440px/모바일375px·키보드 탐색·로딩/빈 값/오류/상태 표시를 브라우저에서 직접 확인한다. Java 변경이 없다면 불필요한 재빌드를 하지 않는다.
2. 실제2/샘플1 목록·상세·반대 모드404, 실험적/UNAVAILABLE/null·출처/시각/단위를 확인한다. 모드/날짜를 빠르게 전환해 늦은 응답이 최신 상태를 덮지 않는지 확인한다. 차트와 대체 표의 결측 표현을 대조한다.
3. 실제 지도2마커·목록 선택 동기화, 키 없음/도메인 오류/SDK 차단 시 목록 유지, 샘플 가상 위치 오인 방지를 확인한다. 키/권한이 없으면 지도 정상 표시 검증은 미확인으로 남긴다.
4. 승인된 전체 문장으로 샘플 참고3개·정렬/기존 ID·기존 calculatedAt·종합null/안전UNKNOWN을 대조한다. 짧은 날짜·후속502·SESSION_BUSY/모드 충돌·시간초과/중복 클릭을 성공으로 포장하지 않는 화면을 확인한다. 13-A 확인은 기존 AI 메시지/실행 로그와 환경 캐시 저장을 발생시킬 수 있으나 일정/제안/알림 쓰기는 수행하지 않는다.
5. 13-B 승인 후:bootJar -x test 및 DB/API 실제 실행으로 샘플 명시 확인 저장→목록/상세→버전 수정/논리 취소, 이중 클릭/동시 생성·버전 충돌/잘못된 참조/모드 혼합·실제 UNKNOWN 거부를 확인한다. API 정상/실패와 FK·증가량·기존 데이터 유지, 개인정보/추론 미저장을 기록한다.
6. 13-C 승인 후:기본 비활성/샘플·취소·지난 일정 제외·UNKNOWN/기준 결측 유지·동일 환경 중복 방지·만료/버전 충돌·읽음 멱등성을 확인한다. 검증된 긍정 대안 자료/만료 정책이 없으면 제안 생성/승인 성공은 미확인으로 남긴다. 별도 합성 시나리오는 승인 후에만 수행한다.
7. 검증용 프로세스만 종료하고 포트 해제/지정 DB·모델/샘플 경계·보호 파일을 확인한다. 실제 수행 결과/미수행 항목을 PROGRESS/VERIFICATION에 구분해 저장한다. 승인 파일만 로컬 main 커밋·비밀값 제외 ZIP/manifest로 백업하며 기존 거절에 따라 GitHub push/Drive 업로드는 재시도하지 않는다.

## 다음 승인 요청

우선13-A의 Frontend 조회·지도·상세/비교·제한 샘플 플래너 구현을 권고한다. 이 승인은13-B의 일정 쓰기/새 저장 정책,13-C 운영 모니터링/제안 생성·정책 활성화, 새 SQL/모델 변경을 포함하지 않는다. 단계별 미결을 확인한 뒤 각 범위를 별도로 승인받는다.

## 2026-12-10 — 13-B 승인·구현 결과

사용자가 “네, 13-B 일정 저장 정책·CRUD 구현 진행해주세요.”로 이 계획의 샘플/UNKNOWN·중복·버전 정책과 CRUD를 승인했다. 위 제안/미승인 표현은 계획 당시 기록이다. 최신 확정 계약은 API_SPEC_STEP13.md의 plan-storage-v1을 따른다. 샘플 명시 동의·실제 저장 거부·null 기준점·허용 preferences·추천 참조/최신 근거 검사·DB 행 잠금 중복 방지·JPA 버전 수정/논리 취소와 화면을 구현했다. 제안/알림은 읽기만 연결했고 새 DDL·seed·13-C 동작은 없다. 직접 추가/추천 저장/수정/취소와 동시 요청·모드/참조 오류를 수동 확인했다. 상세 결과/미수행 항목은 VERIFICATION.md와 MANUAL_SCENARIOS_STEP13_B.md를 따른다. STEP13 전체/PRD FR-09~12 완료가 아니며 다음13-C는 별도 결정이다.

2026-12-11 확인 제한: 마지막 근거 검사 보강 후 JAR 빌드는 성공했지만 지정DB 연결08001/TCP시간초과로 새 생성·취소 재확인이 남아 있다. 기존36회/화면 검증을 보강 분기의 성공으로 주장하지 않는다. 다음은 DB 접속 복구 후13-B 최종 재확인이며13-C는 별도 승인 전이다.

2026-12-11 후속: 지정 DB의 JDBC 접속이 성공해 최종 보강 JAR에서 샘플 일정5 생성·논리 취소/재조회를 확인했다. 최종 정상 경로 재검증은 완료됐으며 상세 시각/개수/남은 미확인은 VERIFICATION의 최신 절을 따른다. 정책·소스는 그대로이며13-C는 별도 승인 전이다.

2026-12-11 다음 범위 검토: [STEP13_C_PLAN.md](STEP13_C_PLAN.md)에13-C1 수동평가·UNKNOWN 표시/로그·거절/읽음, C2 제안/승인, C3 자동운영을 분리했다. C1도 아직 소스 구현 승인 전이다.15/10점·6시간·1시간·강수20%와 새 합성자료/SQL을 일반 진행 지시로 확정하지 않는다.
