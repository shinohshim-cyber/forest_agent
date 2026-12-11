# STEP 10 개발 환경 및 의존성

2026-12-09 KST. 공식 패키지 저장소 조회 후 아래 조합을 설치·빌드했다. 현재 기능은 health까지이며 지도·차트·Agent·Provider 실제 호출은 미확인이다.

|영역|확인 버전|근거|
|---|---|---|
|환경|Node 24.22.1, npm 11.19.1, Java/Javac 21.0.13.1, Python 3.12.6|실행 파일 확인|
|React|React/react-dom/react-is 19.3.1, Router 7.18.7, Axios 1.22.0, Recharts 3.11.3|npm metadata 및 npm ls 정상|
|Frontend 빌드|Vite 8.4.2, plugin-react 6.3.1, TypeScript 7.0.2, Tailwind 및 @tailwindcss/vite 4.3.5|engines/peerDependencies 확인, npm run build 성공|
|타입|@types/node 24.19.4, @types/react 19.3.3, @types/react-dom 19.3.0|설치 결과로 직접 버전 고정|
|Spring|Boot 3.5.16, Gradle Wrapper 8.14.3, toolchain 21|공식 요구사항/Maven metadata, bootJar 성공 및 기동|
|Python HTTP/검증|FastAPI 0.166.0, Uvicorn 0.56.0, Pydantic 2.14.4, pydantic-settings 2.16.4, HTTPX 0.29.0|설치/health 수동 확인|
|Agent 기반|LangGraph 1.3.0, LangChain 1.5.3, langchain-core 1.9.2, langchain-groq 1.2.1, langchain-ollama 1.2.0|pip check/import 성공. 그래프/모델 호출 미수행|

npm 전체 의존성은 package-lock.json으로 고정하고 npm ci로 복원한다. Python requirements.in은 입력 목록, requirements.txt는 Python 3.12.6/Windows 가상환경의 전체 설치 버전이다. 다른 OS 설치는 별도 확인해야 한다. Spring 전이 의존성은 고정 Boot BOM에 따른다. LangSmith 등 전이 패키지는 설치됐지만 tracing을 구성하거나 호출하지 않았다.

Gradle Wrapper JAR SHA256은 7d3a4ac4de1c32b59bc6a4eb8ecb8e612ccd0cf1ae1e99f66902da64df296172로 공식 checksum과 일치한다. 배포 ZIP SHA256은 bd71102213493060956ec229d946beee57158dbd89d0e62b91bca0fa2c5f3531이며 Wrapper 설정으로 검증한다. 스크립트는 공식 GitHub v8.14.3에서 받았다. 전역 Gradle 설치는 필요 없다.

출처: [Spring Boot 3.5 요구사항](https://docs.spring.io/spring-boot/3.5/system-requirements.html), [Vite 시작 안내](https://vite.dev/guide/), [LangGraph PyPI](https://pypi.org/project/langgraph/1.3.0/). 실제 npm metadata에서 Vite의 Node ^20.19.0 또는 >=22.12.0, React plugin의 Vite ^8, Tailwind plugin의 Vite ^8 포함, Recharts의 React ^19 포함을 확인했다. 버전 변경 시 다시 설치·빌드·기능 확인을 기록한다.

## STEP 11 확인

새 패키지를 추가하지 않았다. runtimeClasspath 조회에서 Hibernate ORM 6.6.53.Final, PostgreSQL JDBC 42.7.11, HikariCP 6.3.3을 확인하고 JSONB/시간/enum 매핑 코드를 컴파일했다. JDBC 드라이버로 고정 SELECT 사전 점검 진입점을 실행했지만 엔드포인트 SSL 미지원으로 접속 실패했다. psql은 미설치이며 후속 psql 스크립트 실행 전 호환 클라이언트 준비가 필요하다. 이 버전 확인은 DB 스키마·실제 쿼리 호환성 검증을 대신하지 않는다.

## STEP13-B 확인

새 의존성/버전 변경 없이 기존 Spring Boot/JPA/PostgreSQL·React/TypeScript/Vite/Axios/Router/Recharts를 재사용했다. bootJar -x test 및 npm run build가 통과했고 지정 PostgreSQL에서 JPA validate·jsonb 선호도 비교·산림 행 잠금/버전·모드 필터 CRUD를 수동 확인했다. 자동 테스트·스타일 검사/CI/CD는 추가하지 않았다.

## STEP13-C1 확인

새 패키지나 버전을 바꾸지 않고 기존 Spring/JPA/JDBC·Pydantic/LangGraph·React/Axios를 재사용했다. bootJar -x test, npm run build, Python schema/graph import·수동 입력 대조 및 실제 공개 API/화면을 확인했다. 자동 테스트/스타일 검사/CI/CD는 추가하지 않았다.

## C2-B 수동 시연

새 의존성/버전 변경 없이 기존 Jackson/JPA/JDBC·React/Axios·FastAPI/LangGraph를 재사용했다. Java bootJar -x test와 Frontend tsc/Vite731모듈 빌드, 인증 순수 evaluate/replan HTTP 연동을 확인했다. Python 소스/분석 YAML은 변경하지 않았고 자동 테스트/스타일 검사/CI/CD는 추가하지 않았다.

## C3-A 비활성 읽기 진단

기존 Spring JDBC/트랜잭션·Jackson/JavaTimeModule·PostgreSQL JDBC·PowerShell을 재사용했고 새 패키지/버전 변경은 없다. Java21 bootJar -x test·bootstrap/db 기동과 실제 읽기 진단을 확인했다. Frontend/Python은 변경하지 않아 새 빌드를 실행하지 않았다. 자동 테스트/스타일 검사·CI/CD는 추가하지 않았다.

## C3-B 비활성 관측 코드

기존 Java21의 Duration/AtomicBoolean/LongSupplier·Spring/JDBC/Jackson·React/Axios를재사용했고새의존성/버전변경은없다. bootJar -x test·tsc/Vite735모듈, bootstrap/db·읽기API/화면과네트워크없는Java객체확인을수행했다. 로컬객체확인은기존빌드JAR의의존성만사용했고다운로드/자동테스트프레임워크·스타일검사/CI/CD·Python변경은없다.
