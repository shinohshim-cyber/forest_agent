# STEP 11 앱 계정 분리 및 JPA 확인 실행안

> 철회됨: 사용자가 forest_agent_app 생성을 금지하고 기존 .env 계정 유지를 지시했다. 아래는 과거 제안이며 실행하지 않는다. SQL07은 미실행이며 JPA/API 확인은 기존 계정으로 완료했다. 최신 정책은 DECISIONS/VERIFICATION을 따른다.

2026-12-09 KST | .env 참고 및 읽기 확인 완료 | 변경 SQL 승인 전

## 현재 직접 확인

사용자가 지정한 D:/Projects/forest_agent/.env의 DB 변수만 명시적으로 임시 주입해 접속했다. 값/계정명/접속 문자열은 출력하지 않았다. 14:35:33 KST 확인: forest_agent/PostgreSQL16.16/UTF8/Asia-Seoul/13테이블, 접속 계정 privileged=true/canCreateRole=true, forest_agent_app 없음, PUBLIC schema CREATE=false/DB CONNECT=true. DB_APP_USERNAME/DB_APP_PASSWORD 등 별도 앱 설정은 파일에 준비되지 않았다. 사용자 파일은 수정하지 않았다.

현재 DB_USERNAME/DB_PASSWORD는 관리자용이므로 앱 실행에 그대로 사용하지 않는다. 관리자 계정으로 앱 서버를 실행하지 않는 최신 DECISIONS를 유지한다. DB 존재/스키마 적용은 완료됐으며 이번에도 생성 SQL을 재실행하지 않았다.

## 승인할 SQL과 효과

[database/step11/07_create_app_role.sql](../database/step11/07_create_app_role.sql) 1개를 제안한다. 해시는 SQL_MANIFEST.sha256의 해당 줄을 기준으로 한다. 기존06 psql 래퍼는 수정·실행하지 않는다.

승인용 SHA256: `4b404f0179bac2fc61671175484133712d7bff6588ef2a4163b83afe55e87e50`. 새 비밀번호는 트랜잭션 로컬 password_encryption=scram-sha-256 설정 아래 서버에서 저장한다.

- 클러스터 범위에서 forest_agent_app LOGIN 역할 1개를 신규 생성한다. SUPERUSER/CREATEDB/CREATEROLE/INHERIT/REPLICATION/BYPASSRLS 권한은 없다. 이미 같은 역할이 있으면 재사용·비밀번호 변경하지 않고 중단한다.
- 기존 forest_agent의 PUBLIC 접속·임시 객체 생성 권한을 제거하고 public CREATE를 제거한다. 현재 앱 외 일반 사용자 접속이 제한될 수 있는 변경이다. 관리자/소유자는 유지한다. 다른 DB 권한·기존 역할은 변경하지 않는다.
- 앱에 이 DB CONNECT, public USAGE, 명시13테이블 SELECT, weather_forecasts/air_quality INSERT 및 두 identity sequence USAGE/SELECT만 준다. UPDATE/DELETE/DDL/다른 테이블 INSERT/default privileges는 부여하지 않는다. 이후 일정·대화 쓰기는 후속 승인 범위다.
- 역할은 PostgreSQL 클러스터에 생성된다. 다른 DB에서 PUBLIC을 통해 상속되는 기본 권한까지 제거하는 것은 이번 범위가 아니다. 따라서 이 설정만으로 클러스터 전체의 타 DB 접속 차단을 보장하지 않는다.

## 비밀값과 실행기

승인 후 앱용 임의 비밀번호를 최소24자 이상으로 로컬 환경변수 DB_APP_PASSWORD에 준비한다. 채팅에 보내지 않는다. DB_APP_USERNAME은 forest_agent_app으로 고정한다. .env에 사용자 본인이 설정했다면 -EnvFile을 명시해 허용된 해당 변수만 주입하며 자동 로딩·기존 관리자 변수 덮어쓰기는 하지 않는다. 비밀번호 생성/파일 자동 저장·새 키 외부 전송을 임의 수행하지 않는다.

고정 JDBC 실행기를 준비해 지정 host/port/DB/명시 SSL 모드/DB 소유권/13테이블 이름과 역할 부재/SQL 해시를 재검사한다. 승인된 개발용 disable 예외를 유지하고 자동 전환하지 않는다. 실행기는 autocommit=false로 단일 트랜잭션을 시작하고 set_config의 바인딩 파라미터로 비밀번호를 트랜잭션 로컬 설정에만 전달한다. 결과/SQL/파라미터·원문 예외는 출력하지 않는다. secret 설정값은 commit/rollback 시 해제된다. 비밀번호를 소스·파일·명령 인수·로그·Drive에 쓰지 않는다.

파일은 실행기 관리 트랜잭션용이며 단독 DBeaver 실행용이 아니다. 역할 생성·권한·메타데이터 확인 후 commit, 실패 시 rollback하며 자동 재시도/기존 역할 덮어쓰기/삭제는 하지 않는다. 비밀번호 미준비 시 DB 변경 전에 중단한다. 실행 후 결과가 불명확하면 역할/권한을 읽기 조회해 복구안을 검토한다.

## 승인 후 수동 확인

1. 앱 비밀번호로 새 JDBC 접속: current_database=forest_agent, 관리자 플래그/역할 멤버십 없음, 소유자 아님을 확인한다. 이름/비밀번호는 보고서에 기록하지 않는다.
2. has_database_privilege/has_schema_privilege/has_table_privilege/has_sequence_privilege로 정확한 SELECT·두 INSERT·두 sequence와 DDL/UPDATE/DELETE/기타 INSERT 부재를 조회한다. 실제 변경 SQL을 시도하는 권한 시험은 하지 않는다.
3. 앱 계정만 프로세스 환경변수로 Spring db 프로필에 주입해 ddl-auto=validate 기동을 확인한다. 내부 토큰은 로컬 임시 생성·같은 실행 범위에서만 사용하며 출력하지 않는다. 원문 시작 로그의 비밀값 노출을 방지하고 정제된 성공/실패만 기록한다.
4. GET /api/forests 실제·샘플 빈 목록, 미존재 ID 404, 내부 인증 누락401/정상 토큰200, DB 미연결 표시의 계약 한계를 확인한다. 기상/대기질 실제 호출은 미설정 키/산림 매핑 때문에 성공으로 기록하지 않는다. 산림 seed/데이터 쓰기는 하지 않는다.
5. 띄운 검증 프로세스만 식별 후 종료한다. 실제 결과를 PROGRESS/VERIFICATION에 기록하고 코드/SQL/문서를 커밋·push·비밀값 제외 Drive 백업한다.

신규 런타임 의존성·자동 테스트·스타일 검사·CI/CD는 추가하지 않는다. 역할 생성/권한 SQL과 앱 실행은 아직 수행하지 않았다. 이번 제안은 STEP 12/13 기능이나 실제 산림·계산 데이터 등록을 승인하는 것이 아니다.
