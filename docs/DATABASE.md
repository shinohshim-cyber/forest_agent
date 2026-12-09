# Forest Agent — 데이터베이스 상세 설계
STEP 06 | 2026-12-08 | v1.1 수정안
기준: PRD.md, ARCHITECTURE.md. Cloudtype svc.sel3.cloudtype.app:31579 / 신규 forest_agent / public / UTF-8 / Asia/Seoul. Spring JPA만 접근. ddl-auto=validate. 기존 DB 변경 금지. 실제 접속 및 SQL 실행 미수행.

## 테이블 및 관계
| 테이블 | 역할 | 주요 컬럼 |
|---|---|---|
| forests | 산림욕장 | id, name, latitude, longitude, source_url, is_sample |
| forest_species | 수종 면적 비율 | forest_id, species_name, forest_type, area_ratio, dataset_version |
| weather_forecasts | 예보 스냅샷 | forest_id, issued_at, valid_at, temperature_c, humidity_pct, wind_mps, rain_mm |
| air_quality | 관측 대기질 | forest_id, station_name, observed_at, pm10, pm25 |
| phytoncide_models | 모델 버전 등록 | model_version, source_url, configuration, status |
| phytoncide_indices | 추정 농도 및 상대 지수 | forest_id, weather_id, concentration_ng_sm3, score, status, inputs, model_version, species_version |
| visit_scores | 방문 적합도 | forest_id, phytoncide_id, weather_id, air_quality_id, score, status |
| chat_sessions | AI 대화 세션 | id, title, created_at, updated_at |
| chat_messages | 대화 메시지 | session_id, role, content, metadata |
| visit_plans | 승인된 일정 | forest_id, session_id, start_at, end_at, status, version, preferences |
| plan_recommendations | 대체 일정 | plan_id, base_plan_version, forest_id, environment_version, status, expires_at |
| notifications | 재계획 알림 | recommendation_id, title, message, read_at |
| agent_execution_logs | 실행 이력 | request_id, session_id, plan_id, execution_type, status, tool_summary |

```mermaid
erDiagram
  forests ||--o{ forest_species : contains
  forests ||--o{ weather_forecasts : has
  forests ||--o{ air_quality : has
  forests ||--o{ phytoncide_indices : estimates
  phytoncide_models ||--o{ phytoncide_indices : version
  forests ||--o{ visit_scores : evaluates
  weather_forecasts o|--o{ phytoncide_indices : input
  weather_forecasts o|--o{ visit_scores : input
  air_quality o|--o{ visit_scores : input
  phytoncide_indices o|--o{ visit_scores : input
  forests ||--o{ visit_plans : destination
  chat_sessions ||--o{ chat_messages : contains
  chat_sessions o|--o{ visit_plans : origin
  visit_scores o|--o{ visit_plans : baseline
  visit_plans ||--o{ plan_recommendations : proposes
  forests ||--o{ plan_recommendations : alternative
  plan_recommendations ||--o| notifications : alerts
  visit_plans o|--o{ agent_execution_logs : monitors
  chat_sessions o|--o{ agent_execution_logs : executes
```

## 데이터 정책
PK bigint identity, FK 및 CHECK 제약은 SQL에 정의. 시각 timestamptz, Java Instant/OffsetDateTime, 화면 KST. 점수 0~100, NULL은 산출 불가, 0과 구분. 모노테르펜 추정 농도와 상대 지수는 실제 측정값이 아니다. 수종 비율 0~1이며 동일 분석 범위/버전의 합계와 누락 면적은 Service에서 검증한다. 동일 산림의 입력 FK 일치, 유효시각, 데이터 신선도, 샘플 혼합 금지는 Service에서 검증한다. 예보 발행시각과 대상시각, 대기질 관측시각을 구분. 과거 기상 입력은 계산 inputs JSONB에 출처와 함께 기록하는 MVP 방식; 별도 과거 관측 테이블은 필요 시 확장. 원본 파일은 Drive에 보관. JSONB는 가변 입력/근거/메타데이터에 한정. 모델 버전과 입력 스냅샷 보존. 운영정보 미확인 시 NULL. 실제 이동시간 미확인 시 조건 충족 주장 금지.

## 일정 및 동시성
Spring Scheduler가 예정 일정 조회 후 외부 HTTP를 트랜잭션 밖에서 실행. 저장 시 현재 version 확인. 환경 버전은 예보/관측/모델 버전 등 정규화된 입력의 해시로 생성. 제안 유일키(plan_id,base_plan_version,environment_version), 알림 recommendation_id unique. 승인 시 plan 행 잠금 또는 JPA @Version 검증, 제안 PENDING/만료/기존 일정 버전/최신 위험 검증, 일정 변경 및 제안 APPROVED를 한 트랜잭션에 저장하고 나머지 오래된 제안 EXPIRED. 거절은 기존 일정 유지. 삭제는 CANCELLED 논리 삭제. 실패 시 기존 일정 유지. 로그는 실행 상태/요약만 저장, 비밀값 및 내부 추론 기록 금지. 회원 인증 제외이므로 개인 시연 환경 전용. 대화 삭제 시 메시지 cascade, 일정 및 실행 로그 session FK는 SET NULL. 보존 기간은 별도 확정 필요.

## 생성 및 연결
1. 관리자 계정으로 maintenance DB 접속, SELECT version(), pg_database에서 forest_agent 존재 여부 확인. 기존 이름이면 소유권과 용도 확인 전 중단.
2. 01_create_database.sql은 psql 전용이며 CREATE DATABASE는 트랜잭션 밖에서 실행. 신규 DB 확인 후 ALTER DATABASE forest_agent SET timezone TO 'Asia/Seoul'; 실행.
3. 신규 DB로 다시 연결 후 02_create_tables.sql, 03_create_indexes.sql 순서 실행. 04_insert_initial_data.sql은 검증된 데이터 확보 전 빈 초기화 파일. 기존 테이블이 있다면 중단 후 검토. DROP/TRUNCATE 없음.
4. 관리자와 앱 계정 분리, 앱 계정에는 CONNECT, schema USAGE, 필요한 테이블 DML 및 sequence 권한만 부여. 실제 계정명/권한 확인 후 GRANT 작성. SSL 지원/CA 확인 후 verify-full 권장, 임의로 SSL 비활성화 금지.
5. SELECT current_database(), current_setting('TimeZone'); SELECT name,default_version,installed_version FROM pg_available_extensions WHERE name='postgis'; PostGIS 미지원 시 GeoPandas 사전 처리. 기본 DDL은 PostGIS 불필요.
6. JDBC jdbc:postgresql://${DB_HOST}:${DB_PORT}/${DB_NAME}?sslmode=${DB_SSL_MODE:require}; DB_USERNAME/DB_PASSWORD 환경변수. require는 암호화만 보장하며 서버 인증 검증은 별도 확인. JPA ddl-auto=validate, open-in-view=false. 비밀번호는 GitHub/Drive 금지.

## 수동 확인 및 미확정
DB 이름/시간대, 13개 테이블, FK/인덱스, JPA 매핑, 일정 저장/재평가/중복 제안/승인/거절/취소, 결측 및 샘플 분리 수동 확인. 자동화 테스트와 스타일 검사 제외. 실제 DB 권한/접속/SSL/PostGIS/SQL 실행 검증 미수행. 초기 장소와 연구식 적용 범위 미확정. 상세 컬럼 타입/제약의 기준은 02_create_tables.sql. GitHub 등록 대기. 다음 STEP 07 API 명세.

## STEP 06-3 변경 정책
연구 논문 기반 모델 research-2021-v1: https://doi.org/10.5668/JEHS.2021.47.6.548 식 (5), (6), 월별 SI는 PHYTONCIDE_MODEL.md 참조. 기온/습도/방문 월/수종 면적 비율 사용. -4°C 이하 모델상 불검출(0), 실제 0 보장 아님. 음수·결측·혼효림/미분류·적용 범위 미확정 시 운영 산출 불가. 검증 전 샘플 시연만 허용. 면적 가중합 및 1500 ng/Sm³ 정규화 기준은 실험적 정책이며 건강 기준 아님. 추정 농도와 상대 지수 별도 저장. 방문 적합도 50:30:20(피톤치드/강수/대기질)은 제안값; 미래 대기질 미확보 시 최종 점수 null, 관측은 참고 표시. 공식 위험/운영 중단은 추천 제외. ML/RAG는 향후 확장.
MVP는 모델 등록 테이블만 추가(13개). 실제 측정 및 과거 관측 전용 테이블은 ML 단계로 연기; 원본 자료는 Drive 보관. 모델 버전은 불변 설정으로 관리, 변경 시 새 버전. 운영 승인 전 DRAFT, 샘플만 계산. AVAILABLE은 농도와 점수 필수, UNAVAILABLE은 둘 다 NULL. 수종 버전/예보 ID/모델 버전/샘플 여부가 동일한 AVAILABLE 결과만 재사용. 예보 유일키에는 is_sample 포함. 미래 대기질 예보 저장 구조는 STEP 07에서 공급원 확인 후 결정; 현재 관측을 미래 예보로 사용 금지.
