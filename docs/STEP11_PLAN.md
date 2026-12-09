# STEP 11 Spring MVC·DB·외부 API 상세 계획

2026-12-09 KST | 계획 작성 완료 / 구현 승인 대기
기준: AGENTS v1.4, DECISIONS, API_SPEC v1.2, AGENT_DESIGN v1.3. v1.1 설계 및 database/01~04 원본 보존.

## 1. 현재 상태와 이번 작업

- STEP 10 구현 및 수동 확인 완료. 시작 시 로컬 HEAD는 7b4158c, 원격 main은 77ffa555d53b63e795290fdea63812b4f82f77f5였다.
- 원격의 추가 변경은 루트 .env.example 삭제 한 건이었다. 같은 로컬 삭제를 복원하지 않고 fast-forward로 반영했다. 로컬 .gitignore 변경은 보존하고 이번 커밋 대상에서 제외한다.
- 현재 코드에는 health, 내부 토큰 경계, db/bootstrap 프로필과 DB 드라이버만 있다. Entity/Repository/산림·환경 API와 외부 Client는 아직 없다.
- 이번 실행 세션의 DB/API/내부 토큰 환경변수는 모두 미설정이었다. 다른 터미널·IDE 설정까지 없다는 뜻은 아니다. 실제 비밀값과 .env 내용은 읽거나 출력하지 않았다.
- PATH에서 psql을 찾지 못했다. DB 접속, SSL 협상, 권한 조회, SQL 실행, 외부 서비스키 호출, 서비스 기동은 이번 계획 작성 중 수행하지 않았다.
- 이번 변경은 이 계획과 PLAN/PROGRESS/VERIFICATION 문서뿐이다. 루트 예시 파일을 재생성하지 않는다. 기존 하위 두 .env.example의 추적 상태는 그대로 두며 삭제 여부를 임의로 확대하지 않는다.

## 2. 목표와 단계 경계

2일차 남은 개발 구간에서 신규 forest_agent DB와 Spring 읽기 API를 연결하고, 실제 권한이 있는 외부 공급원의 응답을 검증·저장한다. 순서는 DB 확인 → SQL 승인/생성 → JPA → 산림 조회 → 기상 → 대기질 → Kakao Local → 수동 확인이다. 권한 대기 시간은 기능 구현 시간과 분리해 기록하며 외부 연결 성공을 보장하지 않는다.

STEP 11 필수 대상은 산림 목록·상세, 기상 예보, 대기질 관측 및 동일 서비스에 위임하는 인증 내부 읽기 API다. Kakao Local은 키와 초기 장소 확인 후 연결한다. Mobility/실제 이동시간은 권한 조건부이며 성공 전에는 travelMinutes=null/UNAVAILABLE이다.

13개 테이블의 JPA 구조 매핑은 준비하되 일정·대화·알림의 Controller/CRUD/모니터링 기능을 함께 구현하지 않는다. 계산/분석·LangGraph·Provider 호출은 STEP 12, 지도 JS SDK와 사용자 기능 화면·일정 흐름은 STEP 13이다. Scheduler 자동 수집은 STEP 11에서 활성화하지 않고 요청 기반 조회·저장만 준비한다. 자동 테스트/스타일 검사/CI/CD/로컬 DB/ML/RAG/Redis/멀티 Agent는 추가하지 않는다.

## 3. 구현 승인과 SQL 실행 승인을 구분

|구간|작업|시작 조건 및 종료 기준|
|---|---|---|
|11-A|DB/API 접속 준비, 읽기 전용 사전 점검, SQL·보완 명세 작성|이 계획 승인 후. 실제 값은 OS/IDE 환경변수로 주입. 사전 점검 결과와 실행할 SQL/파일 해시를 사용자에게 제시|
|11-B|신규 DB 생성, DDL·인덱스·모델 등록·앱 권한 적용|대상/SSL/권한 확인 및 구체 SQL 별도 승인 후에만 실행. 기존 이름/테이블 존재 시 중단|
|11-C|JPA/Repository/Service/Controller 및 외부 Client 구현|계획 승인 후 독립적인 코드 준비 가능. 실제 DB 실행 검증은 11-B 완료 후|
|11-D|직접 API·오류·샘플 분리 수동 확인, 기록·커밋·push·백업|실행한 결과만 완료 표시. 막힌 외부 연동은 미확인/차단 원인 명시|

11-A~D는 STEP 11 내부 작업 순서이며 SQL 승인 대기를 해제하는 근거가 아니다. 계정 생성·GRANT·초기 자료 INSERT도 승인된 SQL에 포함한다. STEP 12는 별도 승인이다.

## 4. DB 사전 확인과 실행 순서

대상은 svc.sel3.cloudtype.app:31579의 신규 forest_agent/public/UTF-8/Asia/Seoul뿐이다. maintenance DB는 이름·권한·SSL 메타데이터 읽기에만 사용하며 기존 DB 객체/권한을 변경하지 않는다.

1. 서버 PostgreSQL 버전, 연결 가능한 maintenance DB, 관리자 역할/CREATEDB, 앱 역할 존재 여부, forest_agent 이름 중복, SSL과 CA/호스트명 검증 방식을 확인한다. CA 경로는 로컬 환경변수로 주입하고 비밀 자료는 저장소/Drive에서 제외한다.
2. psql은 서버 버전과 호환되는 공식 클라이언트를 준비한다. 아직 설치 승인·설치·버전 검증은 하지 않았다. 기존 DB 도구를 쓰는 경우에도 SQL/결과 확인 방식은 동일하게 유지한다.
3. 아래처럼 필요한 메타데이터만 읽는 SQL을 먼저 제시한다. 계정명·접속 문자열·비밀번호 전체를 실행 로그에 출력하지 않는다.

```sql
SELECT version();
SELECT rolcreatedb FROM pg_roles WHERE rolname = current_user;
SELECT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'forest_agent') AS target_exists;
SELECT ssl FROM pg_stat_ssl WHERE pid = pg_backend_pid();
```

4. 기존 01의 조건부 생성은 이름 존재 시 자동 실패하지 않으므로 승인용 새 실행 절차에서 존재 시 명시적으로 중단한다. CREATE DATABASE는 트랜잭션 밖에서 단독 실행한다. 중복이 없어도 생성 직전 다시 확인하고 동시 생성 충돌은 실패로 종료한다.
5. 생성 후 forest_agent로 재접속하여 current_database()/소유권/UTF-8/TimeZone과 public 사용자 테이블 부재를 확인한다. 승인된 시간대 설정만 신규 DB에 적용한다.
6. 원본 02 → 03 → 04 순서를 사용하되 승인된 보완 SQL을 명시 순서로 적용한다. 04는 빈 파일이 아니라 DRAFT 모델 INSERT다. 모델 키가 이미 있으면 임의 UPDATE/UPSERT하지 않는다.
7. 이미 적용된 단계가 있으면 목록·정의·결과를 비교하고 재실행 승인을 받는다. 실패했다고 기존 DB/테이블을 DROP/TRUNCATE하지 않는다. 단계별 트랜잭션과 별도 DB 생성의 부분 완료를 기록한다.
8. 앱 계정은 forest_agent CONNECT/public USAGE와 필요한 테이블·sequence 권한만 준다. 기존 역할 재사용을 우선 확인하고 신규 역할 생성이 필요하면 클러스터 범위 변경임을 별도 승인한다. 타 DB에 대한 REVOKE/GRANT를 실행하지 않는다.
9. db 프로필로 ddl-auto=validate/open-in-view=false/sql.init.mode=never를 유지한다. 앱 계정으로 정상 조회와 승인되지 않은 DDL이 불가능한지 확인한다. H2/로컬 컨테이너/create/update로 우회하지 않는다.
10. PostGIS는 사용 가능 여부만 조회한다. 기본 13개 테이블에는 필요 없으므로 확장 설치는 하지 않는다. 임상도 공간 분석과 GeoPandas 설치는 자료 확보 후 별도 범위로 둔다.

require의 암호화와 verify-full의 인증서·호스트명 검증을 구분한다. Cloudtype 실제 지원은 미확인이므로 SSL 비활성화나 검증 우회를 하지 않는다. CA/호스트명 지원이 확인되면 JDBC/psql 설정을 명시적으로 맞추고 실행 결과를 기록한다.

## 5. 기존 설계 충돌과 승인할 권고안

아래는 제안이며 이번 문서 작성으로 정책이나 SQL을 변경하지 않았다.

|항목|권고안|승인/적용 시점|
|---|---|---|
|UNSAFE 점수|원본 CHECK는 UNSAFE 숫자 점수를 허용한다. 새 보완 SQL에 UNSAFE이면 score IS NULL인 추가 CHECK, 서비스 동일 검증|구현 계획 및 구체 SQL 승인|
|세션 sample/live|chat_sessions에 is_sample boolean NOT NULL 추가를 제안한다. 신규 빈 DB에서 default false, 생성 시 요청 모드를 명시하고 이후 불변 검증|구현 계획 및 구체 SQL 승인. 기존 데이터 있으면 일괄 false 적용하지 않고 재검토|
|정책별 캐시|13개 테이블 유지, visit_scores.model_version=정책 버전, inputs의 profile/weights/원천 모델/환경을 모두 비교. 일단 서비스 조회 검증, 전용 컬럼/인덱스 확장은 실측 후|STEP 12 계산 저장 구현 전에 상세 키 확정|
|독립 위험 알림|현재 proposal FK 필수 유지. 대안 없는 위험/미확인은 UI 상태·로그로 안내하는 최신 결정 적용. 독립 알림용 스키마 추가 보류|STEP 13 기능 승인 전 표현 방식 확정|
|결측 응답|Weather[]/AirObservation만으로 UNAVAILABLE 사유를 표현하기 어렵다. 기존 정상 DTO는 유지하고 결측일 때 {status:UNAVAILABLE,reason,isSample} 응답의 union 계약 추가 제안|API_SPEC_STEP11 보완 승인 후. 호출자는 반드시 분기|
|내부 출발지 좌표|Kakao Local 검색 결과를 Spring에서 검증하며 자동 첫 후보 선택 금지. 내부 좌표 검색 API는 기존에 계약이 없어 STEP 12 전 별도 명세|이번 단계는 기존 /api/map/search까지만. 임의 내부 경로 구현 금지|
|출처·선택 매핑|weather 격자/air station/current speciesVersion 매핑 저장 위치가 없음. 5~10곳의 검증된 자료와 버전을 별도 forest_sources.yml에 기록하는 MVP 안 제안|초기 장소·출처 승인 후. 기존 문자열 버전을 임의 사전순 최신으로 선택하지 않음|
|신선도·쿼터|공급원 발표/지연과 실제 허용량 확인 후 설정값 확정. 미확정이면 최신성/정상 등급 주장 금지, 시간·출처와 UNAVAILABLE 사유 제공|각 Client 활성화 전|
|연구 모델/미래 대기질|DRAFT 실계산 UNAVAILABLE, 1500/프로필 정책 보존. 관측으로 미래 점수 계산 금지. 위험 공급원 없으면 UNKNOWN|변경 없이 유지|

세션 컬럼과 추가 CHECK도 테이블 수는 13개로 유지한다. 원본 설계·SQL은 덮어쓰지 않고 DATABASE_STEP11/API_SPEC_STEP11/DECISIONS에 승인 내용만 추가한다. 원본 가중치·SI·연구 공식은 수정하지 않는다.

## 6. Spring MVC/JPA 및 API 범위

- 13개 Entity의 PK identity/bigint, numeric 정밀도, timestamptz, JSONB, FK, enum CHECK, visit_plans @Version을 SQL과 맞춘다. JSON을 일반 문자열 컬럼으로 대체하지 않는다. Entity를 HTTP에 직접 노출하지 않는다.
- 산림·수종·예보·관측·모델 등록 Repository와 읽기 Service를 우선 구현한다. 나머지 Entity는 구조 검증만 하며 임의 쓰기 API를 추가하지 않는다.
- 모든 bigint ID/version은 DTO에서 십진 문자열, 시각은 offset ISO8601이다. 목록은 page=0/size=20/최대100. 잘못된 범위/ID/시각/파라미터는 400, 대상 산림 없음 또는 모드 불일치는 404로 구분한다.
- 외부 공개 읽기: GET /api/forests, /api/forests/{id}, /api/forests/{id}/weather, /api/forests/{id}/air-quality. q/page/size/isSample 및 기존 명세의 from/to를 검증한다.
- 인증 내부 읽기: GET /internal/forests, /internal/forests/{id}, /internal/weather, /internal/air-quality. isSample 필수, 내부 산림 후보 최대 10. 동일 Service에 위임하고 Agent를 다시 호출하지 않는다.
- /api/map/search는 실제 Kakao Local 권한이 있을 때 구현한다. /api/map/route 및 /internal/travel-time은 Mobility 권한이 없으면 미구현/UNAVAILABLE을 명확히 구분하며 허구 시간을 반환하지 않는다.
- /forecast와 /analysis의 계산 조정, 대화·일정·승인·알림 API는 다음 기능 단계다. 이번 단계에서 임의 샘플 점수나 실제 계산값을 만들지 않는다.
- bootstrap에는 DB Repository 의존 bean을 활성화하지 않도록 프로필을 분리해 STEP 10 상태 조회를 보존한다. db health의 기존 NOT_CHECKED를 임의 READY로 바꾸지 않는다. DB 준비 상태가 필요하면 별도 계약 승인 후 추가한다.

외부 수집 Service는 DB 트랜잭션 없이 Client를 호출한 뒤 짧은 저장 트랜잭션으로 검증·저장한다. 예보 유일키와 관측 유일키를 사용해 중복 삽입 경쟁을 처리하되 기존 스냅샷을 덮어쓰지 않는다. Controller는 Repository/Client를 직접 호출하지 않는다.

## 7. 외부 데이터 검증 순서

|공급원|구현/검증할 내용|완료 증거|
|---|---|---|
|기상청 단기예보|공식 발표·제공 시각과 격자 변환 근거, base_date/base_time, TMP/REH/WSD/PCP/POP, 페이지 전체 수집, KST issuedAt/validAt 분리|권한 있는 실제 요청의 정제 응답, 예보 행 저장, 같은 입력 재조회 시 중복 없음|
|에어코리아 관측|초기 산림별 측정소 매핑 근거, observedAt, PM10/PM2.5, '-'·점검/통신 장애·등급과 단위 구분|정제 관측·시각/측정소/출처 표시, 미래 예보로 사용하지 않음|
|Kakao Local|검색어 인코딩, REST 키 헤더, x=경도/y=위도, 모호한 후보 사용자 선택|실제 검색 결과와 빈 결과/권한 오류 확인. 출발지 개인정보 저장 금지|
|Kakao Mobility|별도 권한/요금·사용 조건 확인 후 자동차만|권한 없으면 실제 경로 확인 완료로 기록하지 않음|
|산림/임상도|초기 5~10곳의 명칭·주소·WGS84 좌표·운영 출처 확인. 수종/분석반경/시점/자료 버전은 확보된 것만|출처/수집일/버전 및 미확인 필드. 임의 수종 비율 생성 금지|

강수량 범주(예: 미만/이상)를 임의 숫자나 무강수 0으로 바꾸지 않는다. 원천 표현과 파싱 상태를 구분하며 현재 숫자 DTO로 표현할 수 없는 값은 null/사유 처리한다. 상대습도/단위/범주와 관측 등급의 적용 시간은 실제 기술문서 및 응답으로 확인한다.

Client별 고정 base URL/허용 경로만 사용하고 사용자/LLM이 URL을 지정하지 못하게 한다. 연결·읽기 제한 초기 각 5초, 일시적 읽기 오류만 최대 1회 재시도하며 남은 전체 요청 예산 내 제한한다. 인증 오류/형식 오류/쓰기 요청을 자동 재시도하지 않는다. 세 Client를 병렬·순차로 호출할 때도 Axios 30초를 초과하는 무제한 누적을 피하고 시간 예산을 명시한다.

키 누락은 FEATURE_NOT_CONFIGURED(제안 코드, HTTP 503), 상류 실패는 502, timeout은 504, 공급원 제한은 429로 공통 오류에 매핑하는 안을 보완 명세에 제시한다. 키가 쿼리에 실리는 공공 API는 URI/예외 원문/raw_data에 serviceKey가 남지 않도록 정제하고 wire/debug logging을 활성화하지 않는다.

## 8. 실제·샘플 및 초기 데이터

실제 초기 장소는 사용자 선택 또는 검증 가능한 공공 목록을 제시한 뒤 확정한다. 현재 지역/장소 목록은 미확정이다. 장소 이름만으로 좌표·운영·수종을 추정하지 않는다.

실제 산림이 없으면 목록은 빈 결과로 반환하며 샘플로 자동 대체하지 않는다. 별도 data/samples와 승인된 샘플 INSERT에 is_sample=true를 지정해 시연한다. 외부 실제 응답을 샘플 산림의 값으로 조용히 저장하지 않는다. sample/live 조회·FK 연결과 내부 요청의 모드를 Service에서 검사한다.

04 모델 DRAFT 등록과 초기 실제 산림 INSERT, 샘플 INSERT는 서로 다른 승인 단위로 제시한다. 공개 출처 파일만 GitHub/Drive로 백업하며 키·원본 인증 요청 URL·개인 출발지와 가상환경/빌드 파일은 제외한다.

## 9. 변경 예정 파일

|영역|예정 파일|
|---|---|
|DB 실행/보완|database/step11/00_preflight.sql, 01_create_database.psql, 02_apply_schema.psql, 05_policy_constraints.sql, 06_grants.sql, 검증된 실제/샘플 seed 별도 파일. 정확한 SQL·해시는 실행 승인 직전 제시|
|JPA|backend/.../model/{Forest,ForestSpecies,WeatherForecast,AirQuality,PhytoncideModel,PhytoncideIndex,VisitScore,ChatSession,ChatMessage,VisitPlan,PlanRecommendation,Notification,AgentExecutionLog}.java 및 필요한 enum|
|Spring 계층|repository/산림·수종·예보·관측·모델 Repository, service/ForestService·WeatherService·AirQualityService·MapService 및 분리된 저장 Service, controller/ForestController·InternalReadController·MapController, dto/조회·환경·오류 DTO|
|외부 Client/설정|client/{WeatherClient,AirQualityClient,KakaoLocalClient}.java, 외부 DTO, config/ExternalApiProperties·RestClient 설정, utils/격자·시간 변환, resources/forest_sources.yml, application-db.yml 및 공통 오류 처리 보완|
|검증/문서|docs/DATABASE_STEP11.md, API_SPEC_STEP11.md, DATA_SOURCES_STEP11.md, 승인 후 DECISIONS.md, README 환경 주입·실행법, PLAN/PROGRESS/VERIFICATION, 필요 시 DEPENDENCIES|
|현재 계획 작성|docs/STEP11_PLAN.md 신규, PLAN/PROGRESS/VERIFICATION만 수정|

원본 AGENTS/.editorconfig/v1.1 설계/기존 SQL/YAML은 보존한다. 사용자 .gitignore는 이번 문서 커밋에 포함하지 않는다. 신규 env 예시/자동 로딩/스키마 자동 생성 도구는 추가하지 않는다. 프론트 기능 화면과 Python 기능 코드는 STEP 11 변경 대상이 아니다.

## 10. 필요한 환경과 승인 입력

|항목|필요 내용|현재|
|---|---|---|
|DB|DB_HOST/PORT/NAME/USERNAME/PASSWORD/SSL_MODE, 관리자와 앱 역할, maintenance DB, CA 경로/지원 방식|현재 세션 미설정, 연결·권한·SSL 미확인|
|API|KMA_API_KEY/AIRKOREA_API_KEY/KAKAO_REST_API_KEY, 이용 승인/쿼터. Mobility는 조건부|현재 세션 미설정, 서비스키 호출 미수행|
|내부 연결|INTERNAL_API_TOKEN, 기존 Java 21/Gradle Wrapper|토큰 현재 세션 미설정. 의존성 기반은 STEP 10 구축|
|DB 클라이언트|호환 psql 및 비밀번호 안전 주입|psql 명령 없음. 전역 설치는 아직 하지 않음|
|초기 데이터|지역/5~10곳 선정, 출처·좌표·수종 버전, 기상 격자·관측소 매핑|미확정|

비밀값은 채팅이나 문서로 요청하지 않는다. 실제 작업을 실행하는 터미널/IDE에서 주입해야 한다. 현재 이 계획 승인은 권고 보완안과 코드 준비 범위를 승인하는 것이며 구체 SQL 실행 승인을 대신하지 않는다. 장소 선정 답변이 없으면 후보 제시·검증까지 진행하고 실제 INSERT는 하지 않는다.

## 11. 승인 후 수동 확인 및 완료 조건

1. DB 사전 점검: 버전/전용 이름/권한/SSL/CA 확인, 존재 시 중단, 정확한 SQL과 해시 승인.
2. 신규 DB: current_database=forest_agent, UTF-8/Asia/Seoul, 13개 테이블/FK/인덱스/보완 제약 확인. 모델 research-2021-v1은 DRAFT.
3. db 프로필 JPA validate 성공. bootstrap health 유지. 스키마가 맞지 않으면 자동 수정 없이 실패하고 원인을 기록.
4. 산림 목록/상세: 빈 결과·페이지·검색·유효 ID·없는 ID·실제/샘플 모드 불일치 확인. ID 문자열과 시각 계약 확인.
5. 예보/관측: 실제 공급원 호출·저장·재조회·중복 경쟁·72시간 상한/offset 누락/월일 경계·결측/오염 플래그·오래된 데이터 표시 확인.
6. 내부 API 토큰 누락/오류 401, 정상 토큰 읽기 성공, 미허용 쓰기 경로 없음, isSample 누락 거부 확인.
7. 키 미설정/권한 거부/timeout/429/상류 오류를 실제 재현 가능한 항목부터 직접 확인. 호출하지 못한 것은 미확인으로 기록.
8. DRAFT/미래 대기질/위험 UNKNOWN 정책을 응답·데이터에서 유지. 분석 함수 미구현을 실제 계산 성공으로 기록하지 않음.
9. SQL 수동 확인용 쓰기가 필요하면 승인된 신규 DB의 명확한 sample 행만 사용. 삭제/롤백도 대상과 SQL을 먼저 제시하며 다른 DB 접근 없음.
10. 승인 범위 diff·비밀값 제외 확인 → 해당 파일만 commit/push → commit ID별 Drive 백업과 readback. 사용자 미커밋 변경은 계속 보존.

외부 권한이 없어 sample 경로만 확인하면 STEP 11 전체 완료로 표시하지 않는다. 장소/키/DB가 준비되지 않아도 독립적인 명세·코드는 진행 가능하나 실제 연동 완료와 분리한다.

## 12. 계획 근거와 이번 저장

공식 문서 조회는 수행했지만 Cloudtype 접속이나 서비스키를 사용한 외부 요청은 수행하지 않았다.

- [PostgreSQL CREATE DATABASE](https://www.postgresql.org/docs/current/sql-createdatabase.html): CREATE DATABASE는 트랜잭션 블록 밖에서 실행. Cloudtype 실제 버전은 미확인.
- [pgJDBC SSL](https://jdbc.postgresql.org/documentation/ssl/): require와 verify-full의 인증서/호스트명 검증 차이. Cloudtype 지원을 증명하는 자료는 아님.
- [기상청 단기예보](https://www.data.go.kr/data/15084084/openapi.do): 발표/예보 시각·격자 기반 호출을 확인. 실제 키/응답/쿼터 미검증.
- [에어코리아 대기오염정보](https://www.data.go.kr/data/15073861/openapi.do): 측정소 실시간 관측과 예보통보 기능을 구분. 예보통보 존재만으로 산림별 방문시간 미래 대기질이 확보된 것은 아님.
- [Kakao Local 개발 가이드](https://developers.kakao.com/docs/ko/local/dev-guide): 서버 REST 키 인증과 좌표 표현 확인. 실제 앱 권한은 미확인.

문서 커밋은 77ffa55 이후의 계획 작성분만 포함한다. 최종 커밋 ID·push·Drive 백업 결과는 종료 응답 및 백업 manifest에 기록한다. 사용자 로컬 .gitignore 변경은 해당 커밋/스냅샷에 포함되지 않는다.
