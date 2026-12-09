# Forest Agent — MVC 시스템 상세 설계
버전 1.1 수정안 | 2026-12-08 | STEP 05 | 검토 대기
기준: PRD v1.0, UI_UX v1.0 및 후속 확정 사항(Frontend api 폴더, Axios).

## 1. 구성 및 책임
1인 5일 MVP, 단일 저장소 내 React, Spring Boot, FastAPI 세 애플리케이션. Spring Boot가 서비스 및 데이터의 소유자이며 FastAPI는 내부 AI 분석 서버이다. React는 TypeScript/Vite/Tailwind/React Router/Recharts/Kakao Maps SDK/Axios, Java는 21/Spring Boot 3.x/Gradle/MVC/JPA/RestClient/Scheduler, Python은 FastAPI/Pydantic/LangGraph/LangChain/Groq 또는 Ollama/GeoPandas. 자동화 테스트, 스타일 검사, CI/CD, 회원 인증, Redis, RAG, ML 학습 제외. 개인 시연 환경으로 제한.

```mermaid
flowchart TD
  R[React] --> A[Axios / api]
  R --> K[Kakao Maps SDK]
  A --> C[Spring Controller]
  C --> S[Service]
  S --> J[Repository / JPA]
  J --> D[(Cloudtype PostgreSQL)]
  S --> X[client]
  X --> E[공공 API / Kakao REST]
  X --> P[FastAPI Controller]
  P --> Q[Service / LangGraph]
  Q --> N[계산 엔진]
  Q --> L[LLM Factory: Groq 또는 Ollama]
  Q --> I[clients: 읽기 전용 내부 조회]
  I --> C
  T[Spring Scheduler] --> S
```

## 2. 디렉터리 구조
```text
forest_agent/
  .editorconfig
  AGENTS.md
  README.md
  .gitignore
  .env.example
  .vscode/settings.json
  docs/
    PRD.md
    UI_UX.md
    ARCHITECTURE.md
    DATABASE.md
    PHYTONCIDE_MODEL.md
    PHYTONCIDE_RESEARCH.md
    API_SPEC.md
    AGENT_DESIGN.md
    DATA_SOURCES.md
    PLAN.md
    VERIFICATION.md
    PROGRESS.md
  database/
    01_create_database.sql
    02_create_tables.sql
    03_create_indexes.sql
    04_insert_initial_data.sql
  frontend/
    .env.example
    package.json
    vite.config.ts
    src/
      api/
        apiClient.ts
        forestApi.ts
        weatherApi.ts
        airQualityApi.ts
        analysisApi.ts
        agentApi.ts
        planApi.ts
        notificationApi.ts
        kakaoMapApi.ts
      models/
      views/
      controllers/
      services/
      components/
      hooks/
      routes/
      assets/
      utils/
      App.tsx
      main.tsx
  backend/
    build.gradle
    settings.gradle
    src/main/java/com/forestagent/
      ForestAgentApplication.java
      controller/
      service/
      model/
      repository/
      dto/
      client/
      scheduler/
      config/
      exception/
    src/main/resources/application.yml
  ai-server/
    .env.example
    requirements.txt
    app/
      main.py
      controllers/
      models/
      schemas/
      services/
      clients/
      llm/factory.py
      agents/
        graph.py
        state.py
        nodes/
        tools/
        prompts/
      engines/
        base.py
        factory.py
        phytoncide/
          research_engine.py
          coefficients.py
          normalization.py
          validator.py
        visit_score.py
      config/
      utils/
  data/raw/
  data/processed/
  data/samples/
  scripts/
```
Frontend에만 api 디렉터리를 추가한다. Java client 및 Python clients/llm은 기존 유지. 원본 .editorconfig 그대로 복사한다. 대용량 원본 데이터는 Drive 관리, 비밀정보는 어느 저장소에도 등록하지 않는다.

## 3. 계층 및 의존성
Frontend: View/Component → Controller 또는 Hook → Service → 기능별 api → 공통 Axios. Model은 DTO 타입. 단순 조회는 불필요한 래퍼 없이 Controller에서 api 호출 가능하나 View 직접 HTTP 금지. apiClient.ts는 baseURL, timeout, interceptor, 오류 변환 담당. 기본 30초, Agent 120초는 초기 제안. 개발 Vite proxy /api → localhost:8080, 경로 유지. 운영은 동일 origin reverse proxy 또는 제한된 CORS. Kakao SDK는 별도 로더, REST/비밀 키는 Spring Boot만 사용. UI_UX의 services 직접 HTTP 책임을 이 규칙으로 구체화한다.
Spring: Controller는 입력 검증/응답, Service는 유스케이스 및 트랜잭션, Repository는 JPA, Model은 Entity, DTO는 API 계약, client는 외부 호출 및 변환, Scheduler는 실행 트리거, config/exception은 공통 처리. 외부 HTTP 호출 동안 DB 트랜잭션을 유지하지 않는다. Controller에서 client/repository 직접 호출 금지.
Python: controllers는 내부 HTTP, schemas는 Pydantic 계약, services는 Agent/엔진 실행, models는 내부 데이터, clients는 Spring 읽기 전용 조회, llm/factory는 환경변수 Provider 선택, agents는 그래프/상태/도구, engines는 결정론적 계산. DB 접근 및 일정 직접 변경 금지.

## 4. 통신 계약 초안
| 호출 | 경로 예시 | 책임 |
|---|---|---|
| React → Spring | GET /api/forests, /api/forests/{id}/forecast | 조회 |
| React → Spring | POST /api/ai/chat | 추천 |
| React → Spring | GET/POST /api/plans, PUT/DELETE /api/plans/{id} | 일정 |
| React → Spring | GET /api/notifications, POST /api/plans/{id}/approve | 알림/승인 |
| Spring → FastAPI | POST /internal/ai/chat, /internal/analysis/phytoncide, /internal/analysis/visit-score, /internal/plans/evaluate, /internal/plans/replan | 분석/추천 |
| FastAPI → Spring | GET /internal/forests, /internal/weather, /internal/air-quality | 추가 조회 전용 |
상세 DTO/경로는 STEP 07 확정. 내부 API 공유 토큰 또는 동등한 서버 인증, 외부 비공개, 재귀 Agent 호출 금지. JSON, ISO 8601 offset 포함 시각, UI KST. 오류는 code/message/requestId, 결측은 null 및 상태. 호출별 요청 ID, 데이터 출처/갱신/예보 시각, 모델 버전 포함. 읽기 요청에만 제한적 재시도, 변경 요청 자동 재시도 금지. 서버 타임아웃은 전체 요청 예산 안에서 조정. UI 진행 단계는 실제 서버 이벤트가 없으면 일반 로딩으로 표시(스트리밍은 후순위).

## 5. 핵심 흐름
추천: React 조건 입력 → Spring 검증 및 후보/환경 데이터 수집 → FastAPI LangGraph → 필요 시 인증된 Spring 조회 → 결정론적 엔진 → 후보 검증 → Spring 응답 → 사용자 승인 → Spring 저장. 모델이 값이나 이동시간을 생성하지 않는다. 조건 확인 불가 시 명시. 점수 산출 불가와 0 구분.
모니터링: Spring Scheduler(초기 1시간 제안) → 예정 일정 조회 → 최신 환경 수집 → FastAPI evaluate → 위험/저하 시 replan → Spring 제안 및 알림 저장 → 사용자 승인 요청 → 현재 일정 버전/제안 유효성 확인 → 단일 트랜잭션 변경. 중복 실행 방지, 일정/예보 버전 기준 중복 알림 방지, 취소/완료 제외. 실패 시 기존 일정 유지 및 재평가 실패 기록. 데이터 부족 시 위험 없음으로 처리하지 않는다.

## 6. DB 및 환경
Cloudtype svc.sel3.cloudtype.app:31579, 신규 forest_agent DB, public, UTF-8, Asia/Seoul. 생성 권한/중복 확인, 기존 DB 변경 금지. Spring JPA ddl-auto=validate, SQL 별도 관리, 최소 권한 계정. SSL 인증서 검증 방식 확인. PostGIS 지원 확인 후 선택, 미지원 시 GeoPandas 사전 처리. 로컬 DB/Docker DB 제외.
개발 포트 React 5173, Spring 8080, FastAPI 8000, Ollama 11434. DB_HOST/DB_PORT/DB_NAME/DB_USERNAME/DB_PASSWORD/DB_SSL_MODE, AI_SERVER_URL, INTERNAL_API_TOKEN, LLM_PROVIDER/GROQ_API_KEY/GROQ_MODEL/OLLAMA_BASE_URL/OLLAMA_MODEL, KMA_API_KEY/AIRKOREA_API_KEY/KAKAO_REST_API_KEY, VITE_API_BASE_URL=/api, VITE_KAKAO_MAP_JS_KEY. Mobility 권한 확보 시 별도 설정. VITE 변수는 공개 가능 값만. .env.example에는 비밀값 금지. Spring 환경변수는 OS/IDE에서 주입.

## 7. Harness 및 수동 완료 기준
GitHub https://github.com/shinohshim-cyber/forest_agent.git 에 소스/문서 관리. Drive https://drive.google.com/drive/folders/1nqOwBMQnK2nAjqvzuVJpAsEZ_VRK-D0Z 에 단계별 문서/데이터/백업. AGENTS/PRD/PLAN/PROGRESS 읽기 → 단계 계획 → 구현 → 수동 실행 확인 → 기록 → 커밋/푸시 → Drive 백업 → 승인. 기존 변경 보존. 자동화 테스트/스타일 검사 추가 금지. 수동 확인: Axios→Spring→FastAPI, DB CRUD, API 오류/결측, 추천→저장→재평가→대안→승인, 중복 승인/알림, 지도 오류. 실제 검증 미수행.

## 8. 미확정 및 다음 단계
예측식 적용 범위, 임상도, 초기 장소, API 권한/쿼터, 모델 Tool Calling, DB 생성/SSL/PostGIS, GitHub 쓰기 권한 미확인. 30/120초 타임아웃, 1시간 주기, 내부 토큰 방식은 설계 제안. 다음 STEP 07 API 명세. 현재 소스 구현 및 DB 생성 없음.

## 9. 계산 엔진 및 수집 정책 (STEP 06-3)
연구 논문 기반 모델 research-2021-v1: https://doi.org/10.5668/JEHS.2021.47.6.548 식 (5), (6), 월별 SI는 PHYTONCIDE_MODEL.md 참조. 기온/습도/방문 월/수종 면적 비율 사용. -4°C 이하 모델상 불검출(0), 실제 0 보장 아님. 음수·결측·혼효림/미분류·적용 범위 미확정 시 운영 산출 불가. 검증 전 샘플 시연만 허용. 면적 가중합 및 1500 ng/Sm³ 정규화 기준은 실험적 정책이며 건강 기준 아님. 추정 농도와 상대 지수 별도 저장. 방문 적합도 50:30:20(피톤치드/강수/대기질)은 제안값; 미래 대기질 미확보 시 최종 점수 null, 관측은 참고 표시. 공식 위험/운영 중단은 추천 제외. ML/RAG는 향후 확장.
Spring Scheduler + On-Demand 조회, 최신 예보 캐시 확인 후 새 발표 시각별 저장. 수집 주기/보존 기간은 API 한도 확인 후 확정. FastAPI Strategy Pattern, DB 접근은 Spring만. 모델 설정은 코드와 DB 등록본 일치 확인.
