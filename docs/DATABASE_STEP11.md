# STEP 11 신규 DB 실행 준비

2026-12-09 | 모든 변경 SQL 미실행 | 기존 설계·SQL 보존

## 현재 차단 조건

루트 .env의 DB 항목을 명시적으로 프로세스 환경변수에만 주입하여 JDBC 읽기 전용 사전 점검을 두 차례 시도했다. 현재 엔드포인트는 SQLSTATE 08004, 고정 사유 TLS_NOT_SUPPORTED를 반환했다. 이는 해당 접속 엔드포인트가 SSL을 지원하지 않는다는 응답이며, PostgreSQL 전체의 설정을 조사한 결과는 아니다.

SSL을 끄거나 연결을 우회하지 않았다. 접속이 성립하지 않아 SELECT는 도달하지 않았고 서버 버전/계정 권한/forest_agent 이름 중복/앱 역할 분리는 모두 미확인이다. CREATE/ALTER/GRANT/seed는 실행하지 않았다. Cloudtype에서 현재 엔드포인트의 TLS 지원 접속 방식을 먼저 확인해야 한다. require는 서버 신원 검증을 보장하지 않으며 CA와 호스트명 검증 방식도 확인해야 한다.

## 수동 사전 점검

실행용 계정의 비밀값은 환경변수로만 전달한다. 프레임워크가 루트 .env를 자동으로 읽는다고 가정하지 않는다. 아래 -EnvFile 옵션을 지정한 경우에만 허용된 DB 변수의 리터럴 값을 임시 주입하고 종료 시 복원한다. 스크립트는 값 확장/명령 평가를 하지 않는다. 파일 내용·접속 문자열·비밀번호·상류 오류 원문을 출력하지 않는다.

```powershell
# 저장소 루트, Java 21 및 빌드된 backend JAR 사용. DB 변경 없음.
./scripts/Invoke-DbPreflight.ps1 -EnvFile .env -Jdbc
# 이미 환경변수가 설정된 터미널에서는 -EnvFile 생략 가능
./scripts/Invoke-DbPreflight.ps1 -Jdbc
# 호환 psql이 별도로 준비된 경우
./scripts/Invoke-DbPreflight.ps1 -PsqlPath '<psql 실행 파일>'
```

JDBC 진입점 DatabasePreflight는 Spring 서버를 시작하지 않으며 기존 42.7.11 드라이버를 사용한다. Connection readOnly/트랜잭션/5초 query timeout과 고정 SELECT 후 rollback만 수행한다. .runtime/db-preflight.json에는 정제된 상태/SQLSTATE/사유와 점검 시각만 기록한다. 실제 SSL 협상 실패 시 null 필드를 false나 성공으로 취급하지 않는다. 현재 psql은 설치하지 않았다. JDBC는 읽기 점검 대안이고 이후 psql 메타 명령을 실행하는 DDL 스크립트의 대체 실행기는 아니다.

## 준비된 SQL과 실행 순서

정확한 파일 해시는 [SQL_MANIFEST.sha256](../database/step11/SQL_MANIFEST.sha256)에 기록한다. 파일이 바뀌면 해시와 실행 승인을 갱신해야 한다. 이 문서 작성이나 코드 진행 승인이 SQL 실행 승인은 아니다.

1. 00_preflight.sql: maintenance DB에서 버전·생성 권한·대상 이름·SSL 여부만 읽는다.
2. 01_create_database.psql: 승인 변수, 고정 PGHOST/PGPORT, SSL, 대상 이름 부재·생성 권한을 검사한 뒤 트랜잭션 밖에서 forest_agent 생성 및 해당 신규 DB의 시간대만 변경한다.
3. 02_apply_schema.psql: 지정 엔드포인트/소유자/DB/UTF-8/KST/SSL 및 기존 사용자 테이블 부재를 검사한다. public search_path로 원본 02→03→04와 보완05를 실행한다. 각 파일은 별도 트랜잭션이라 일부 완료 가능성을 기록하며 실패 후 자동 재실행하지 않는다.
4. 05_policy_constraints.sql: 실행 래퍼를 통해 신규 DB에만 적용. UNSAFE score=null 추가 CHECK와 chat_sessions.is_sample NOT NULL/default false. 기존 세션이 있으면 중단한다.
5. 06_grants.psql: 별도로 확인·승인한 기존 앱 역할만 사용한다. 관리자와 같거나 privileged/member role이면 중단한다. 신규 DB의 PUBLIC 접속/임시 권한 및 public 스키마 CREATE를 제거하고 앱에 CONNECT/USAGE/전체 SELECT, 예보·관측 INSERT와 두 sequence USAGE/SELECT만 부여한다. 역할 생성 및 타 DB 권한 변경 없음.

앱 역할명/비밀번호가 확인되지 않았으므로 CREATE ROLE·역할 비밀번호 SQL은 작성하거나 실행하지 않았다. 실제 산림/샘플 INSERT도 작성·실행하지 않았다. 원본 04는 빈 파일이 아니라 DRAFT 모델 등록 INSERT다. 같은 모델 키가 있으면 덮어쓰지 않는다. 기존 이름이나 테이블이 존재하면 용도·소유권·부분 적용 결과를 검토하기 전까지 중단한다. DROP/TRUNCATE/force reset은 없다.

SQL 실행은 TLS·권한·이름 중복 확인 결과와 실제 앱 역할을 확인한 다음, 위 파일/해시 및 실행 계정을 명시해 별도 승인받는다. 현재는 이 선행 조건이 충족되지 않아 실행 승인 요청 단계에 도달하지 않았다.

## JPA 및 데이터 경계

13개 Entity를 SQL의 identity/bigint, numeric 정밀도, timestamptz, JSONB, FK 관계와 문자열 enum에 매핑했다. visit_plans.version은 @Version, ChatSession.isSample은 JPA update 제외다. 일정·대화·알림 Entity의 읽기 구조만 준비했으며 관련 쓰기 API를 추가하지 않았다. 실제 validate는 DB 미연결로 미확인이다.

## 후속: 기존 forest_agent 및 승인된 개발용 접속 예외

사용자는 DBeaver에서 forest_agent 생성 완료/SSL 미사용을 확인하고 개인 시연용 비암호화 접속 예외를 명시 승인했다. 최신 정책은 DECISIONS의 해당 항목을 따른다. 위의 TLS 실패/미생성 전제는 과거 점검 기록이며 DB 생성 래퍼는 재실행하지 않는다. 공개/운영 배포에서 이 예외를 사용하지 않는다.

```powershell
# 사용자 .env는 수정하지 않고 이번 읽기 점검 프로세스에서만 승인된 모드 선택
./scripts/Invoke-DbPreflight.ps1 -EnvFile .env -Jdbc -SslMode disable
```

JDBC 점검은 maintenance DB 대신 기존 forest_agent에 직접 접속해 이름/UTF-8/시간대/DB·public 소유권 여부/현재 역할의 관리자 권한 여부/public 테이블 이름/타 사용자 스키마 테이블 개수/SSL을 조회하고 rollback한다. 이름 불일치 시 중단한다. 비밀값·계정명·접속 문자열은 보고서에 기록하지 않는다. psql 점검 분기는 비암호화 예외를 지원하지 않으며 -Jdbc 사용을 요구한다.

Spring db 프로필도 지정 대상과 명시 DB_SSL_MODE=disable만 허용하도록 보완했다. 기본 require, 대상 제한/public/ddl-auto=validate/sql.init.mode=never/타임아웃은 유지한다. 이 변경은 서버 SSL을 끄거나 DB 객체를 생성하지 않는다. 실제 앱 기동은 기존 스키마 확인 후 수행하며 ddl-auto=create/update로 대체하지 않는다. 변경 SQL은 현 스키마와 앱 역할 확인 후 별도 승인 대상이다.

## 14:22 KST 직접 확인 및 다음 SQL 승인 범위

읽기 점검 결과: PostgreSQL 16.16, database=forest_agent, encoding=UTF8, timezone=Asia/Seoul, DB/public 소유권=true, public 테이블=[], 다른 사용자 스키마 테이블=0, ssl=false. 현재 접속 역할은 privilegedRole=true이므로 앱 최소권한 계정으로 간주하지 않는다. 비밀값·계정명은 기록하지 않았다. 변경 SQL은 0건이다.

다음 승인 대상은 기존 빈 forest_agent/public에 아래 파일만 순서대로 적용하는 것이다. DB 생성/삭제 및 앱 역할 생성/권한 부여는 포함하지 않는다. 원본 SQL과 해시는 변경하지 않았다.

|순서|파일|SHA256|효과|
|---|---|---|---|
|1|database/02_create_tables.sql|128966f261628fa75f21a1fb059788a9c4f022008234d41c801d0873dcd48bd8|13개 테이블·PK/FK/CHECK 생성|
|2|database/03_create_indexes.sql|e01e3e798b12b845641017c8dc0d1ff374c9713201172d6fb5e391bf672db43e|조회·가용 결과 유일 인덱스 생성|
|3|database/04_insert_initial_data.sql|634141d63c11694342d01ae38bea07569bb48acc69acc6c8a490dfed396e22ee|research-2021-v1 DRAFT 모델 1건 등록, 산림/환경 seed 없음|
|4|database/step11/05_policy_constraints.sql|8b334a269c9870604603d41cd57f33c31e4a028fe8f744689254026fa2d68334|UNSAFE score=null CHECK와 chat_sessions.is_sample 추가|

실행 승인을 받으면 기존 JDBC 드라이버를 활용하는 고정 파일 전용 실행기를 준비한다. 임의 SQL/URL 입력, 다른 DB 접속, 재시도는 허용하지 않는다. 실제 실행 직전 대상/소유권/인코딩/시간대/빈 스키마 및 위 해시를 재검사하며, 명시 disable 예외를 그대로 표시한다. public search_path 고정 후 원본 파일의 BEGIN/COMMIT 경계로 순서 적용한다. 각 파일이 별도 트랜잭션이므로 뒤 파일 실패 시 앞 단계가 남을 수 있으며, 결과를 기록하고 자동 재실행/삭제하지 않는다. psql 설치나 기존 TLS 전용 래퍼 수정은 이 실행안에 필요하지 않다.

사후 확인은 public 테이블 수/구조/인덱스/보완 제약/모델 DRAFT 등록을 읽기 조회한다. 샘플/실제 산림·예보·관측은 등록하지 않는다. 최소권한 앱 역할 준비·GRANT는 별도 확인/승인 후 진행하고, 관리자 계정으로 앱 서버를 실행하지 않는다. 최종 JPA validate와 조회 API 확인은 앱 역할 준비 후 수행한다.

DedicatedDatabaseConfig는 고정 호스트/포트/DB만 허용하고 public 스키마, require/verify-ca/verify-full만 사용한다. CA 경로는 DB_SSL_ROOT_CERT로 선택 전달한다. 드라이버 연결·소켓 timeout=5초, pool 최대3, ddl-auto=validate/open-in-view=false/sql.init.mode=never 유지. bootstrap에서는 DB 계층이 비활성화된다.

외부 HTTP는 DB 트랜잭션 밖이며, EnvironmentStore의 짧은 별도 트랜잭션에서만 INSERT한다. 실제/샘플 조회 조건을 분리하고 실제 응답을 sample 산림에 저장하지 않는다. 동일 입력의 정정 수치는 기존 행을 덮어쓰지 않고 충돌 사유로 반환한다. 정책별 점수 캐시와 운영 모델 승인, 연구 공식·SI·가중치는 변경하지 않았다.

## 14:27 KST 승인 SQL 적용 완료

사용자가 위 4개 파일의 실행을 승인했고 고정 JDBC 실행기로 모두 적용했다. 실행 전 forest_agent/UTF8/Asia-Seoul/DB 소유권/사용자 relation 0/명시 SSL disable 및 승인 SHA256을 재검사했다. 원본 SQL 파일은 변경하지 않았다. 파일별 BEGIN/COMMIT을 유지했고 네 파일이 모두 성공했다. 실행기는 임의 SQL을 받거나 실패를 자동 재시도하지 않는다.

실행 명령은 아래와 같으며 **이미 완료했으므로 재실행하지 않는다**. 기존 스키마가 있으면 사전 검사에서 중단한다. 기본 점검 명령에는 변경 옵션이 없고 읽기 전용이다.

```powershell
./scripts/Invoke-DbPreflight.ps1 -EnvFile .env -Jdbc -SslMode disable -ApplyApprovedSchema
```

결과 APPLIED_AND_VERIFIED, 2026-12-09T05:27:59Z(14:27:59 KST). public 테이블13/PK13/FK21/CHECK29/인덱스29(추가10 포함), UNSAFE score=null CHECK, chat_sessions.is_sample boolean NOT NULL DEFAULT false, visit_plans.version bigint를 확인했다. research-2021-v1은 DRAFT 1건이며 URL과 configuration JSONB 전체가 승인된 원본04와 일치한다. 나머지12 테이블은 모두0행이다. 이후 새 연결에서도13 테이블/다른 사용자 스키마 테이블0을 확인했다.

정제된 상세 보고서는 로컬 .runtime/schema-apply.json에만 보관한다. 원본05의 NOT EXECUTED 주석과 이전 문서 문구는 실행 전 기록이며 현재 상태는 이 절과 VERIFICATION의 최신 기록을 따른다. SQL_MANIFEST는 해시를 보존하고 실행 상태 주석만 갱신했다. DB 재생성/삭제, 역할 생성·GRANT, 산림/환경 seed, 서버 설정·배포는 실행하지 않았다.

앱 최소권한 역할은 아직 준비하지 않았다. 관리자 계정으로 앱 서버를 실행하지 않았으므로 JPA validate와 실제 Repository/API 확인은 미수행이다. 다음은 앱 역할·권한의 구체 계획/별도 승인 후 이 검증을 진행하는 것이다. 이번 승인으로 STEP 12를 시작하지 않는다.

## 앱 역할 실행안 작성

사용자가 루트 .env를 참고해 진행하도록 요청했다. 지정 파일로 접속했으나 계정은 관리자이고 forest_agent_app은 없으며 별도 앱 비밀번호도 미준비다. [APP_DATABASE_PLAN.md](APP_DATABASE_PLAN.md)에 역할 생성·권한·비밀값 전달·JPA/API 확인안을 구체화하고 [07_create_app_role.sql](../database/step11/07_create_app_role.sql)을 별도 작성했다. SQL_MANIFEST에 승인용 해시를 추가했으며 아직 실행하지 않았다. 계정 생성은 클러스터 범위 변경이고 forest_agent PUBLIC 접속 제한도 포함하므로 구체 실행 승인을 먼저 받는다. 실제 값은 채팅으로 받지 않는다.

## 사용자 계정 유지 지시 및 JPA/API 확인 완료

사용자가 forest_agent_app 생성을 금지하고 기존 .env 그대로 사용하도록 지시해 역할 생성/GRANT 실행안을 철회했다. 계정·비밀번호·파일은 수정하지 않고 .env의 DB 변수만 메모리 내 자식 프로세스 환경에 명시 주입했다. 신규 역할/권한 SQL은 실행하지 않았다. 기존 계정은 관리자이며 최소권한 확인 완료로 표시하지 않는다. 과거 계정 분리 선행 조건은 이번 사용자 지시로 대체된다.

승인된 프로세스 SSL disable/SPRING_PROFILES_ACTIVE=db/ddl-auto=validate로 Spring을 실제 기동했고 JPA 초기화 및 산림 Repository 조회가 성공했다. 실제·샘플 목록 각각200/빈 목록, 미존재 산림404, 음수 page400, 내부 무토큰401/정상 토큰200/후보크기 초과400을 확인했다. health의 databaseStatus=NOT_CHECKED는 기존 계약 그대로이며, 실제 DB 확인 근거는 JPA 기동과 Repository 응답이다.

서버 출력은 비활성화하고 내부 토큰은 실행 메모리에서만 임시 생성했다. 원문 로그/비밀값은 출력·파일 저장하지 않았다. 검증용 서버를 종료했고8080 해제를 확인했다. 사후14:42:40 KST 조회에서도13테이블/forest_agent_app 없음/PUBLIC 권한 기존 상태를 확인했다. 원본 SQL·모델·데이터 및 연구 정책 변경 없음. 산림·수종 실데이터와 기상/대기질 실제 호출·저장 검증은 아직 대기다.

## SQL08 승인된 공식 장소2곳 등록 완료

직전 구체 SQL08/해시와 대표점2곳 승인 요청에 사용자가 다음 작업 진행을 지시해16:50:41 KST 적용했다. SQL08 원문 SHA256 d211b6cb52f2d03463d437ea36b51dc2cafaa88ac11deca229954c135ca23248 유지. 광교산 산림욕장 ID1·노적봉공원 ID2, 실제 모드/공식 주소·WGS84 좌표로 등록했고 운영정보·원본 갱신시각은NULL이다.

별도 PlaceRegistration은 고정 대상·파일/해시·사전 행 수·명시 적용 옵션을 확인하고 승인 파일 전체를 한 번 실행했다. 새 연결에서2행 값·다른 테이블 행 수를 검증했다.16:52:28 KST 읽기 점검에서도 forests2/모델1(DRAFT)/나머지11테이블0이다. 기존 스키마 실행기/SQL·계정/권한·서버 설정은 변경하지 않았다. SQL08은 이미 적용됐으므로 재실행하지 않는다.

등록 후 JPA validate/공개·내부 실제 목록·상세·샘플 분리 및 기상/대기 매핑 결측을 수동 확인했다. 환경 매핑·수종/환경 INSERT·계산/화면은 미수행이다. 자세한 결과는 VERIFICATION 최신 절을 따른다.

## 승인된 환경 스냅샷 첫 저장·중복 방지 확인

후속 사용자 승인으로 두 환경 매핑과10/240/120분 기준을 적용하고 기존 Spring Service의 On-Demand 조회/EnvironmentStore INSERT를 실행했다.17:09:22 KST 환경0행에서 첫 조회 후 기상132행(2곳66시각씩)/대기2행을 확인했으며, 재조회·내부 조회·정성 구간 조회 후17:09:42 KST에도132/2행으로 유지됐다. 동일 유일키의 DO NOTHING으로 기존 ID가 유지됐다. 다른 테이블은 forests2/모델DRAFT1/기타9테이블0이다.

SQL08/DDL·계정/권한·모델 변경은 하지 않았다. 외부 호출은 기존 트랜잭션 밖, INSERT만 기존 별도 짧은 트랜잭션으로 수행했다. 현재 DB 결과를 전체 원본 덤프로 백업하지 않고 비밀값 제외 소스/검증 근거만 로컬 백업한다. 상세 실제 결과/한계는 VERIFICATION과 ENVIRONMENT_MAPPING_REVIEW를 따른다.
