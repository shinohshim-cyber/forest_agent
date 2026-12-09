# Forest Agent — Codex 작업 규칙 v1.4
## 작업 시작
README.md, docs/PLAN.md, docs/PROGRESS.md, docs/DECISIONS.md 및 해당 단계의 설계 문서를 읽는다. 기존 git 상태와 파일을 확인하고 작업 범위/변경 예정 파일/수동 확인 방법을 제시한다. 사용자 승인된 단계만 수행한다. 다음 단계는 별도 승인. 충돌이나 불명확한 요구사항은 질문하고 임의로 확정하지 않는다. 최신 정책은 DECISIONS.md, API_SPEC.md v1.2, AGENT_DESIGN.md v1.3 우선; 원본 설계 v1.1 보존.
## 아키텍처
React TypeScript Vite Tailwind Axios React Router Recharts Kakao Maps SDK. frontend/src/{api,controllers,models,views,services,components,hooks,routes,utils,assets}. View 직접 HTTP 금지, Axios 공통 instance 사용. Spring Boot Java 21 Gradle MVC/JPA: controller/service/model/repository/dto/client/scheduler/config/exception. Python FastAPI LangGraph LangChain Pydantic: controllers/models/schemas/services/clients/llm/agents/engines/config/utils. Frontend → Spring → FastAPI; 지도 JS SDK 예외. Spring만 PostgreSQL 및 외부 REST 접근, FastAPI는 인증된 Spring 읽기 API만 사용. Controller 비즈니스 로직 금지. 외부 HTTP는 DB 트랜잭션 밖. Groq 또는 Ollama 환경변수 선택, 자동 전환 금지.
## 데이터와 분석
Cloudtype svc.sel3.cloudtype.app:31579 신규 forest_agent DB만 사용. 기존 DB 삭제/변경 금지. 생성 권한/SSL 확인 후 사용자 승인된 SQL 실행. JPA ddl-auto=validate. 실제/샘플 분리. 모델 DRAFT는 샘플만; 운영 승인 전 실제 계산 UNAVAILABLE. 연구 공식과 SI는 문서 기반, 임의 수정 금지. 1500 임시 정규화, 프로필 가중치는 analysis_config.yaml, 정책 변경 시 버전 변경. 미래 대기질 없으면 종합 점수 null. 위험 우선, 미확인은 안전 아님. LLM 수치 생성/SQL/임의 URL/쓰기 도구 금지. 일정 변경은 사용자 승인과 최신 조건/버전 검증 후 Spring 트랜잭션에서만. 숨은 추론 저장 금지.
## 범위 및 확인
1인 5일 MVP. ML/RAG/Redis/멀티 Agent/회원 인증/CI/CD/자동 테스트/스타일 검사 제외. 개인 시연 전용; 공개 배포 전 인증 필요. .editorconfig 원본 유지. Java/Python 4 spaces, 기타 2 spaces, UTF-8 LF. 수동 실행 및 API/화면 확인은 수행하고 실제 결과만 docs/VERIFICATION.md에 기록. 실행하지 않은 항목은 미확인. 의존성 버전은 호환성 확인 후 기록. 비밀값은 환경변수로만 관리, 로그/커밋/Drive 금지. .env 자동 로딩 가정 금지.
## 종료 및 저장
변경 요약, 수동 확인 결과, 미결 사항, 다음 단계 제시. PROGRESS.md와 VERIFICATION.md 갱신. git diff 확인, 사용자 승인 범위만 stage/commit, main 중심, force push 금지. 원격 https://github.com/shinohshim-cyber/forest_agent.git 확인 후 권한 있는 경우 push. 실패 시 성공 주장 금지. Drive https://drive.google.com/drive/folders/1nqOwBMQnK2nAjqvzuVJpAsEZ_VRK-D0Z 에 비밀값 제외 산출물/백업 저장, 커밋 ID 기록. Codex에 Drive 접근 수단 없으면 사용자에게 업로드 경로 안내. 다음 단계 자동 진행 금지.
