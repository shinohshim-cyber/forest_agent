# 수동 기능 확인 기록
자동화 테스트 및 스타일 검사 제외. 아래는 계획이며 실행 결과 아님.
|항목|상태|실행 방법/결과|
|---|---|---|
|React/Spring/FastAPI 실행|미확인|5173/8080/8000, health 확인|
|신규 DB/DDL/SSL|미확인|권한 및 대상 확인 후 SQL 실행|
|외부 API 및 Axios|미확인|실제 키/응답/오류 확인|
|연구 엔진|미확인|7월 예시 직접 재계산, SI/결측/저온/포화/DRAFT 확인|
|Agent|미확인|자연어/다중턴/제한/오류/샘플 분리|
|추천 및 모니터링|미확인|미래 대기질 누락/위험/재계획/중복/승인/거절|
|GitHub 및 Drive|미확인|커밋 ID/백업 경로 기록|

## 2026-12-09 — STEP 10 계획 사전 확인 (실제 수행)

|항목|결과|근거/한계|
|---|---|---|
|규칙·설계·파일 확인|확인|AGENTS 및 요청한 11개 문서 읽음. frontend/backend는 .gitkeep, Python은 YAML만 존재|
|로컬 Git|확인|git status --short --branch: No commits yet on main, 기존 파일 모두 미추적. git log는 커밋 없음 오류|
|GitHub 원격|조회 성공|origin URL 일치. 최초 sandbox 접속 실패 후 권한 허용하여 git ls-remote origin 및 --symref origin HEAD 종료 0, 출력 없음. 광고 ref 없음, 쓰기 권한은 미확인|
|Node/npm|확인|node --version v24.22.1, npm --version 11.19.1|
|Java|확인|java -version 및 javac -version 21.0.13.1|
|Python|확인|python --version 3.12.6, C:\Python312\python.exe. py -0p는 No installed Pythons found! 반환|
|기타 CLI|확인|git 2.56.0.windows.2. 전역 gradle/uv/psql/gh 명령 없음|
|Ollama|일부 확인|ollama --version 0.40.21, list에 gemma4:e2b/gemma2:latest. 추론/도구/구조화 출력은 미확인|
|로컬 포트|조회 시 확인|Get-NetTCPConnection 수신 목록: 11434 localhost, 5173/8080/8000 결과 없음. 기동 검증 아님|
|원본 설정|확인|core.autocrlf=true. .editorconfig SHA256=6F5DF5B29B1149EB14E13B8260332EBEEF9E5DC9ED5CB7103B6D6F47EDBDF0C4, 파일 수정 안 함|
|Drive 폴더|조회 성공|프로젝트 루트에 하위 폴더 10개. 04_Harness_Engineering/07_소스코드_백업/08_개발_진행_이력 직접 자식 검색은 빈 결과. 업로드·쓰기 권한 확인 안 함|

소스 구현, 패키지 호환성 확인/설치/빌드, React/Spring/FastAPI 기동, API/화면, DB/SSL/SQL, 외부 API, 실제 LLM·계산 엔진은 수행하지 않았다. 위 기존 기능 확인 항목은 미확인 상태를 유지한다. 이번 작업에서 커밋/push/Drive 업로드는 하지 않았고 commit ID가 없다. 승인 후 실행할 수동 확인 절차는 [STEP10_PLAN.md](STEP10_PLAN.md)에 별도로 기록했다.
