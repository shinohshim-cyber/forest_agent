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

DedicatedDatabaseConfig는 고정 호스트/포트/DB만 허용하고 public 스키마, require/verify-ca/verify-full만 사용한다. CA 경로는 DB_SSL_ROOT_CERT로 선택 전달한다. 드라이버 연결·소켓 timeout=5초, pool 최대3, ddl-auto=validate/open-in-view=false/sql.init.mode=never 유지. bootstrap에서는 DB 계층이 비활성화된다.

외부 HTTP는 DB 트랜잭션 밖이며, EnvironmentStore의 짧은 별도 트랜잭션에서만 INSERT한다. 실제/샘플 조회 조건을 분리하고 실제 응답을 sample 산림에 저장하지 않는다. 동일 입력의 정정 수치는 기존 행을 덮어쓰지 않고 충돌 사유로 반환한다. 정책별 점수 캐시와 운영 모델 승인, 연구 공식·SI·가중치는 변경하지 않았다.
