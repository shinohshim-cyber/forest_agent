# STEP 10 프로젝트 초기화 작업 계획

2026-12-09 KST | 계획 작성 완료 / 구현 승인 대기

## 1. 기준과 현재 상태

AGENTS.md v1.4와 README, PRD, ARCHITECTURE, DATABASE, API_SPEC v1.2, AGENT_DESIGN v1.3, PHYTONCIDE_MODEL, DECISIONS, PLAN, PROGRESS, VERIFICATION을 확인했다. 환경 예시, YAML, SQL 4개와 .editorconfig도 확인했다. 최신 정책은 DECISIONS/API v1.2/Agent v1.3/YAML을 적용하고 v1.1 원본을 보존한다.

- 로컬 main은 최초 커밋 전이며 기존 문서/SQL/설정 전체가 미추적 상태다. 현재 기준 커밋 ID가 없다.
- origin은 https://github.com/shinohshim-cyber/forest_agent.git 이다. git ls-remote 및 HEAD 조회 성공, 반환 ref 없음. 조회 시점에 광고된 브랜치/태그/HEAD가 없으며 push 권한은 미확인이다.
- frontend와 backend는 .gitkeep만 있다. ai-server는 app/config/analysis_config.yaml만 있고 실행 가능한 소스/빌드 파일은 없다.
- docs에는 설계·Harness 문서가 있으며 database에는 생성/DDL/인덱스/모델 등록 SQL이 있다. data와 scripts는 자리표시자 상태다.
- 이번 작업은 계획 및 확인 기록만 작성한다. 서비스 초기화, 패키지 설치, DB 접속/SQL 실행은 하지 않았다.

## 2. 승인 요청 범위

STEP 10의 목표는 세 서비스가 로컬에서 기동하고 React → Spring → FastAPI의 최소 상태 조회를 수동 확인할 수 있는 기반이다. 5일 일정 중 2일차의 초기화 구간에 배치하며 반나절 내외를 목표로 한다. 환경 문제로 초과하면 원인과 미확인 항목을 기록하고 다음 단계로 자동 진행하지 않는다.

1. 공식 호환성 문서와 패키지 정보를 확인하여 의존성의 정확한 버전을 선정·기록한다. Spring Boot는 기존 설계의 3.x/Java 21 범위에서 검토하며 무단으로 4.x로 변경하지 않는다.
2. React/TypeScript/Vite, Tailwind, Axios, Router, Recharts의 최소 프로젝트와 MVC 폴더를 만든다. 기능 화면 대신 실행 상태 화면을 구성한다.
3. Spring MVC 애플리케이션, Gradle Wrapper, controller/service/dto/client/config/exception 기반을 만든다. 나머지 계층은 폴더만 준비하고 비즈니스 로직을 넣지 않는다.
4. FastAPI/Pydantic 최소 앱, health, 내부 토큰 검증, 오류 처리와 설계 폴더를 만든다. LangGraph/LangChain 의존성 호환성을 확인하되 그래프/도구/계산/LLM 호출 구현은 STEP 12로 남긴다.
5. OS 또는 IDE 환경변수 주입 방법을 명시한다. Vite의 프론트 환경 로딩과 Spring/Python 주입 방식을 구분하고 루트 .env 자동 로딩을 가정하지 않는다.
6. 수동 기동, API 호출, 브라우저 화면, 내부 인증 실패와 상류 서버 중단을 확인하고 실제 결과만 기록한다.

DB 생성/DDL/JPA 엔티티·CRUD/외부 REST는 STEP 11, 계산 엔진·LangGraph·Provider 실제 호출은 STEP 12, 지도·일정·알림 화면은 STEP 13 범위다. 로컬 DB, 자동 테스트, lint/formatter, CI/CD, 멀티 Agent, 인증 회원 기능, ML/RAG/Redis를 추가하지 않는다. 카카오 JS SDK는 구조와 공개 환경변수만 준비하고 지도 연결은 후속 단계다.

## 3. 초기화 전 선택이 필요한 사항

### DB 없이 Spring 기동

JPA와 ddl-auto=validate를 기본 활성화하면 아직 없는 신규 DB 때문에 기본 실행이 실패할 수 있다. 제안은 명시적인 bootstrap 프로필에서만 DataSource/JPA 자동 구성을 제외하고, DB 프로필에는 ddl-auto=validate/open-in-view=false를 설정하는 것이다. bootstrap health는 DB 미연결을 명시하고 DB 준비 완료로 표시하지 않는다. H2나 ddl-auto=create/update로 대체하지 않는다. 이 프로필 분리는 기존 문서에 없는 구현 선택이므로 STEP 10 승인에 포함해야 한다. 대안은 DB/JPA 의존성 자체를 STEP 11에 추가하는 방식이다.

### 최소 통신 확인 계약

FastAPI GET /health는 API v1.2의 status/providerConfigured를 사용한다. Spring의 GET /api/health(프로세스 상태), GET /api/health/ai(FastAPI 연결 상태)를 개발용 읽기 계약으로 추가하는 안을 제안한다. Spring Controller → Service → Client 순서로 호출하고 프론트는 공통 Axios → healthApi를 통해서만 접근한다. /internal/**에는 X-Internal-Token 검증을 적용하고 FastAPI health는 비밀값 없이 로컬에서만 제공한다. 이 추가 경로는 승인 후 기존 원본을 덮어쓰지 않고 API 보완 문서에 기록한다.

### 최초 Git 저장 범위

아직 HEAD가 없으므로 기존 Harness 전체도 커밋되지 않았다. 최초 커밋을 기존 문서/SQL/설정의 기준본과 STEP 10 구현으로 나누는 안을 제안한다. 기존 미추적 파일 전체를 무조건 stage하지 않고 승인된 파일 목록과 비밀값 제외를 확인한다. 원본 기준본 포함 여부는 승인 시 확정한다. 원격을 재조회하여 새 이력이 생겼다면 먼저 비교하고 force push하지 않는다.

## 4. 설계 충돌 및 후속 보완

|항목|확인 내용|처리 계획|
|---|---|---|
|가중치/1500 기준|구형 PRD·모델 문서는 단일 50:30:20 및 승인 대기로 표현하지만 API v1.2/YAML은 4개 profile과 임시 1500을 반영|최신 정책 적용, 운영 모델 승인은 별개로 유지|
|초기 데이터 SQL|DATABASE는 04 파일을 빈 파일로 설명하지만 실제 파일에는 DRAFT 모델 INSERT가 있음|빈 파일로 취급하지 않음. 원본 유지, STEP 11 실행 승인 시 모델 등록 및 재실행 충돌 확인|
|위험 점수 제약|API는 UNSAFE score=null이나 SQL CHECK는 UNSAFE의 숫자 점수도 허용|API 서비스 검증 필요. SQL 변경은 STEP 11 전 별도 보완 승인|
|캐시|API는 policy/profile 포함 키를 요구하나 visit_scores 조회 인덱스는 forest/validAt/시각만 포함|정책/profile을 inputs에서 검증하는 조회 설계 필요. 인덱스/컬럼 보완은 별도 승인|
|세션 샘플 분리|Agent는 세션별 sample/live 분리 요구, chat_sessions에는 전용 컬럼 없음|metadata 기반 검증 또는 스키마 확장 선택을 STEP 11~12 전 승인|
|독립 위험 알림|notifications는 proposal FK 필수여서 대안 없는 위험/자료부족 알림 저장 불가|최신 결정의 UI 상태 안내 유지, 독립 알림 스키마는 별도 승인|
|출발지 좌표|FastAPI 도구에 필요한 Spring 내부 좌표 조회 계약 없음|후속 API 보완 승인, 임의 경로를 구현하지 않음|
|미래 대기질/위험·운영 정보|공급원과 신선도 기준 미확정|미래 종합 점수 null, 안전 미확인은 UNKNOWN, 데이터 생성 금지|
|연구 모델|원문 표 이미지 대조·기온 적용 범위·실측 검증 미완료|DRAFT 샘플 전용, 실제 계산 UNAVAILABLE 유지|
|초기 정책|15점 하락/10점 개선/6시간 만료/강수 회피 20%/세션 동시성 선택 미확정|초기화에서는 실행하지 않고 해당 기능 단계에서 확정|
|환경 주입|루트 예시에 Ollama 기본값은 있으나 모델명 공란|모델/Provider 자동 선택·전환 금지. STEP 10 health는 설정 여부만 보고|
|진행 수치|PROGRESS의 12/18 표기와 PLAN의 STEP 01~15 분모 불일치|완료율 재계산 없이 STEP 09 완료/STEP 10 승인 대기로 기록|

## 5. 개발 환경 확인

|항목|실제 확인|STEP 10 준비|
|---|---|---|
|Git|2.56.0.windows.2, origin 일치, core.autocrlf=true|추가 파일 LF 보장 방안 검토. .editorconfig 원본 변경 금지|
|Node/npm|Node v24.22.1 / npm 11.19.1|선정 Vite/React 플러그인의 engines와 실제 설치·빌드 확인|
|Java|Temurin JDK/javac 21.0.13.1|Java toolchain 21, Boot 3.x와 호환되는 Gradle Wrapper 사용|
|Gradle|전역 명령 없음|전역 설치 없이 저장소 Wrapper 준비·검증|
|Python|C:\Python312\python.exe, 3.12.6|해당 실행 파일로 .venv 생성, python -m pip 사용. py -0p는 설치 없음 반환하므로 py에 의존하지 않음|
|uv/psql/gh|명령 없음|uv/gh는 필수 아님. psql은 DB 단계 전 별도 준비|
|Ollama|0.40.21, 127.0.0.1:11434 수신, gemma4:e2b 및 gemma2:latest 목록 확인|실제 추론/구조화 출력 지원 미확인. 기존 모델을 자동 채택하지 않음|
|포트|조회 시 5173/8080/8000 수신 없음|실행 직전 다시 확인, 각 서비스 localhost 바인딩|
|네트워크|권한 허용 후 GitHub ref 조회 성공|npm/Maven/PyPI 다운로드 가능 여부는 설치 시 확인|

패키지의 정확한 버전과 지원 상태는 아직 검증하지 않았다. npm lock, Gradle Wrapper/명시 버전, Python 버전 고정 파일에 호환 확인 후 기록한다. Groq 계정·키 또는 Ollama 모델 지원, 외부 API 키/쿼터/카카오 허용 도메인, DB 권한/SSL/CA/PostGIS는 후속 단계 전 확인한다. 비밀값을 채팅·문서·로그·Drive에 기록하지 않는다.

## 6. 변경 예정 파일

|영역|생성/변경 예정|
|---|---|
|Frontend|package.json, package-lock.json, index.html, tsconfig*.json, vite.config.ts, 버전에 맞는 Tailwind 설정, .env.example, src/main.tsx, App.tsx, 기본 CSS, api/{apiClient,healthApi}.ts, models/health.ts, controllers 또는 hooks의 상태 조회, views/실행상태 화면, routes 및 설계 폴더 자리표시자|
|Spring|build.gradle, settings.gradle, gradlew, gradlew.bat, gradle/wrapper/*, ForestAgentApplication.java, controller/HealthController.java, service/HealthService.java, client/AiHealthClient.java, dto/상태 DTO, config/HTTP·내부인증, exception/공통오류, application.yml 및 승인된 프로필 설정, 계층 자리표시자|
|FastAPI|requirements.txt 및 버전 고정 결과, .env.example, app/main.py, 패키지 __init__.py, controllers/health_controller.py, schemas/health_schema.py, services/health_service.py, config/환경·인증, 설계 폴더 자리표시자. 기존 analysis_config.yaml 보존|
|공통/문서|README.md, .env.example, 필요 시 .gitignore와 LF용 .gitattributes, docs/PLAN.md·PROGRESS.md·VERIFICATION.md, docs/DEPENDENCIES.md, docs/API_SPEC_STEP10.md|

현재 작성 범위는 docs/STEP10_PLAN.md 신규, docs/PLAN.md의 계획 링크, PROGRESS.md/VERIFICATION.md의 실제 확인 기록뿐이다. AGENTS.md, .editorconfig, v1.1 설계 및 SQL은 수정하지 않는다. 자동 테스트·lint가 들어 있는 기본 템플릿을 그대로 생성하지 않는다.

## 7. 승인 후 수동 완료 기준

1. .editorconfig SHA256(6F5DF5B29B1149EB14E13B8260332EBEEF9E5DC9ED5CB7103B6D6F47EDBDF0C4)이 동일하고 신규 텍스트가 UTF-8/LF인지 확인한다.
2. npm 설치/빌드, Gradle bootJar(-x test), Python 의존성 설치/환경 확인을 수행한다. 자동 테스트나 스타일 검사를 실행하지 않는다.
3. FastAPI를 localhost:8000에서 실행해 GET /health의 status/providerConfigured와 비밀값 비노출을 직접 확인한다. LLM 설정 여부와 실제 모델 호출 성공을 구분한다.
4. Spring을 승인된 bootstrap 방식으로 localhost:8080에 기동해 /api/health 및 /api/health/ai를 확인한다. DB 미연결 상태를 명확히 표시한다.
5. localhost:5173 화면에서 공통 Axios → Spring → FastAPI 조회 성공을 확인하고 브라우저 네트워크에서 FastAPI/외부 REST 직접 호출이 없는지 확인한다.
6. 내부 인증 누락/오류 시 거부, FastAPI 중단 시 Spring 공통 오류와 프론트 오류 표시를 확인한다. 토큰 원문은 출력하지 않는다.
7. 실행한 명령·결과·버전·미확인 항목을 기록한다. DB/지도/LLM/연구 엔진의 실제 기능 성공으로 확대 해석하지 않는다.
8. git diff 및 최초 커밋 대상 파일 본문을 검토하고 승인된 범위만 커밋한다. 원격 확인 후 push 결과와 commit ID를 기록한다. 백업을 저장한 경우 Drive에서 파일 존재·내용/대상 commit ID를 다시 확인한다.

## 8. GitHub 및 Drive 상태 확인

2026-12-09 확인: 로컬/원격에 확인 가능한 commit ID 없음. 이번 계획 작업에서 stage/commit/push는 하지 않았다. 최초 기준본 저장 범위는 위 승인 항목이다.

Google Drive 커넥터로 프로젝트 루트와 10개 하위 폴더 목록을 확인했다. 04_Harness_Engineering, 07_소스코드_백업, 08_개발_진행_이력의 직접 자식 조회는 모두 빈 결과였다. 조회 가능한 범위에 백업 파일이 확인되지 않았다는 뜻이며 다른 위치의 존재 여부나 쓰기 권한은 단정하지 않는다. 이번 작업에서 업로드하지 않았다.

- Harness 계획 문서 대상: https://drive.google.com/drive/folders/1F3HxH4ISfStl2pL6-wD8vsLZAgITMWmK
- 소스 백업 대상: https://drive.google.com/drive/folders/1hYgvAfhXQaaJFgFsq1kwFRrx8gIFBYGx
- 진행/검증 기록 대상: https://drive.google.com/drive/folders/1DAlfUGcrO3e4fRfGQg8H2mJre_eTd7oP

승인 후 구현 종료 시 비밀값·.env·가상환경·의존성/빌드 산출물을 제외하고 백업하고 commit ID를 함께 기록한다. 업로드가 불가능하면 위 폴더에 올릴 로컬 산출물 경로를 안내하며 성공으로 표시하지 않는다.
