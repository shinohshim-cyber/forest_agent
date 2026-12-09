# Forest Agent — Harness v1.4
연구 논문 기반 피톤치드 추정 및 능동형 산림욕 플래너. STEP 10 React·Spring MVC·FastAPI 실행 기반 구현. 현재는 서비스 연결 상태만 제공하며 DB·지도·계산·추천·일정 기능은 후속 승인 단계다.
## 시작
작업 전 AGENTS.md, docs/PLAN.md, PROGRESS.md, DECISIONS.md를 읽고 단계 승인을 받는다. 기존 파일을 무조건 덮어쓰지 않는다. .env.example은 변수 목록만 제공하며 Spring/Python은 .env를 자동으로 읽지 않는다. 비밀값은 환경변수로 주입하고 GitHub/Drive/로그에 기록하지 않는다.
## 저장소
GitHub: https://github.com/shinohshim-cyber/forest_agent.git
Drive: https://drive.google.com/drive/folders/1nqOwBMQnK2nAjqvzuVJpAsEZ_VRK-D0Z
## 문서
설계 v1.1 원본, API v1.2, Agent v1.3, 최신 정책 DECISIONS.md. database/ SQL은 신규 DB용이며 실행 미검증. 자동 테스트 및 스타일 검사 제외.

## 로컬 실행 (PowerShell)

Node 24, Java/JDK 21, Python 3.12가 필요하다. 정확한 의존성은 [DEPENDENCIES](docs/DEPENDENCIES.md)를 참고한다. 서버 두 터미널에 동일한 로컬 내부 토큰을 환경변수로 주입한다. 아래 안내용 문자열을 그대로 사용하지 않고 로컬에서 생성한 값을 사용한다. 토큰을 채팅/로그/스크린샷에 출력하지 않는다.

터미널 1 — FastAPI:

```powershell
cd D:\Projects\forest_agent\ai-server
python -m venv .venv
./.venv/Scripts/python.exe -m pip install -r requirements.txt
$env:INTERNAL_API_TOKEN = '<로컬 내부 토큰>'
./.venv/Scripts/python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

LLM_PROVIDER와 Groq/Ollama 모델은 실제 사용할 모델 확정 후 환경변수로 주입한다. 지금은 모델 없이 health만 확인할 수 있다. 자동 Provider 전환은 없다.

터미널 2 — Spring:

```powershell
cd D:\Projects\forest_agent\backend
$env:INTERNAL_API_TOKEN = '<FastAPI와 동일한 로컬 내부 토큰>'
$env:SPRING_PROFILES_ACTIVE = 'bootstrap'
$env:AI_SERVER_URL = 'http://127.0.0.1:8000'
./gradlew.bat bootJar -x test
java -jar build/libs/forest-agent-0.1.0.jar
```

bootstrap은 DB 자동 구성을 명시적으로 제외하며 DB 미연결을 표시한다. db 프로필은 승인된 신규 DB가 준비된 후에만 사용한다. ddl-auto=validate, open-in-view=false, SQL 자동 실행 비활성이다. bootstrap과 db는 정확히 하나만 활성화해야 한다. STEP 10에서 DB 접속/SQL 실행은 하지 않았다.

터미널 3 — React:

```powershell
cd D:\Projects\forest_agent\frontend
npm ci
npm run dev
```

브라우저: http://127.0.0.1:5173 . 프론트 빌드: `npm run build`. Vite는 frontend/.env의 VITE_ 변수만 공개한다. DB/REST 키나 내부 토큰에 VITE_ 접두사를 붙이지 않는다. 기본 /api 프록시는 127.0.0.1:8080이다. 세 서비스는 loopback에 바인딩하며 개인 시연 전용이다. 프록시 없는 정적 호스팅은 구성하지 않았다. 실행 터미널에서 Ctrl+C로 종료한다.

## 수동 상태 조회

```powershell
Invoke-RestMethod http://127.0.0.1:8000/health
Invoke-RestMethod http://127.0.0.1:8080/api/health
Invoke-RestMethod http://127.0.0.1:8080/api/health/ai
```

health는 프로세스 상태와 LLM 설정 여부만 제공한다. providerConfigured=true도 실제 추론 성공을 뜻하지 않는다. 내부 비즈니스 API는 아직 없고 인증 경계만 구성했다. [API 보완](docs/API_SPEC_STEP10.md), [수동 확인 결과](docs/VERIFICATION.md)를 참고한다.
