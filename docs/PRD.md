# Forest Agent – AI Agent 기반 능동형 산림욕 플래너

버전 1.1 수정안 | 2026-12-08 | STEP 03 | 사용자 검토 대기

## 1. 목적 및 범위
산림욕장별 환경정보를 기반으로 피톤치드 상대 추정 지수와 방문 적합도를 제공하고, 자연어 요청에 따라 장소와 시간을 추천하며 저장된 일정의 환경 변화에 능동적으로 대응한다. 1인 5일 MVP로 산림욕장 5~10곳을 목표로 한다. 회원 인증, RAG, Redis, 다중 Agent, ML 학습, CI/CD, 자동화 테스트 및 코드 스타일 검사/Formatter는 제외한다. 첨부 .editorconfig 원본은 유지한다.

## 2. 사용자 흐름
출발지·날짜·이동 제한·선호 입력 → Agent 계획 → 산림·기상·대기질·이동정보 조회 → 지수 계산 → 후보 비교 및 검증 → 추천 → 사용자 승인 후 일정 저장 → 주기적 재평가 → 대안 알림 → 승인 후 변경. 정보 부족 시 추가 질문 또는 확인 불가 표시.

## 3. 기능 요구사항 및 수동 완료 기준
| ID | 기능 | 완료 기준 | 우선순위 |
|---|---|---|---|
| FR-01 | 산림욕장 목록/상세 | 실제 출처, 좌표, 수종 정보 또는 미확인 표시 | 필수 |
| FR-02 | 기상/대기질 | 조회 시각, 예보 대상 시각, 관측소 및 출처 표시 | 필수 |
| FR-03 | 피톤치드 추정 | 계산 엔진으로 재현 가능한 상대 지수 산출, 모델 버전 표시 | 필수 |
| FR-04 | 산림욕 적합도 | 기상 위험, 대기질, 운영정보 반영; 위험 시 추천 제한 | 필수 |
| FR-05 | 지도 | Kakao Maps SDK로 위치와 지수 표시 | 필수 |
| FR-06 | 시간대별 예보 | 예보 제공 범위 내 시간별 점수 비교 | 필수 |
| FR-07 | AI 플래너 | 자연어 조건 추출, Tool 실행, 근거 있는 후보 추천 | 필수 |
| FR-08 | 후보 비교 | 점수와 이동 조건 비교; 실제 이동시간 미확인 시 명시 | 필수 |
| FR-09 | 일정 관리 | 등록/조회/수정/삭제, 승인된 일정 저장 | 필수 |
| FR-10 | 모니터링 | Spring Scheduler로 예정 일정의 최신 환경정보 재평가 | 필수 |
| FR-11 | 재계획 | 위험 또는 적합도 저하 시 대안 제안, 기존 일정 유지 | 필수 |
| FR-12 | 알림/승인 | 중복 알림 방지, 승인 시에만 변경 | 필수 |
| FR-13 | 길찾기 | Kakao Mobility 권한 확보 시 실제 경로/소요시간 | 조건부 |
| FR-14 | 관심 장소 | 일정 여유 시 구현 | 선택 |

## 4. 기술 및 아키텍처
React/TypeScript/Vite/Tailwind/Recharts/Axios → Spring Boot 3.x(Java 21, Gradle, Spring MVC, JPA, RestClient, Scheduler) → Python FastAPI(Pydantic, LangGraph, LangChain, Groq 또는 Ollama). Frontend는 서비스 API를 Spring Boot로만 호출하며 지도 SDK 렌더링은 예외이다. Spring Boot는 DB, 공공데이터, Kakao REST API, 일정 및 알림을 관리한다. FastAPI는 AI 및 계산 엔진을 담당하고 DB에 직접 접근하지 않는다. 필요한 추가 조회는 인증된 읽기 전용 내부 API로 제한한다. LLM_PROVIDER 및 모델명은 환경변수로 선택한다. 모델의 Tool Calling 지원 확인 필요.

## 5. 데이터베이스
Cloudtype PostgreSQL svc.sel3.cloudtype.app:31579에 forest_agent 신규 생성, public 스키마, UTF-8, Asia/Seoul. 기존 DB 변경 금지. 관리자 권한과 이름 중복 여부 확인 후 별도 SQL 실행. 애플리케이션은 최소 권한 계정 사용, Hibernate ddl-auto=validate. DB 인증정보는 환경변수로 관리. SSL 지원 및 인증서 검증 방식 확인. PostGIS 사용 가능 여부 확인, 미지원 시 GeoPandas로 임상도 사전 분석. 로컬 DB 컨테이너 제외. 현재 실제 DB 생성/접속 미수행.

## 6. 데이터 및 분석 정책
기상청 단기예보, 과거 관측, 에어코리아, 산림청 임상도, 산림욕장 위치/운영정보, Kakao Local 및 조건부 Mobility 활용. 실제 API 키, 이용조건, 응답 스키마, 수종 공간 매칭 확인 필요. 수종 면적 비율은 나무 개체수 비율과 구분한다. 원본 자료의 출처와 갱신일 기록.

연구 논문 기반 모델 research-2021-v1: https://doi.org/10.5668/JEHS.2021.47.6.548 식 (5), (6), 월별 SI는 PHYTONCIDE_MODEL.md 참조. 기온/습도/방문 월/수종 면적 비율 사용. -4°C 이하 모델상 불검출(0), 실제 0 보장 아님. 음수·결측·혼효림/미분류·적용 범위 미확정 시 운영 산출 불가. 검증 전 샘플 시연만 허용. 면적 가중합 및 1500 ng/Sm³ 정규화 기준은 실험적 정책이며 건강 기준 아님. 추정 농도와 상대 지수 별도 저장. 방문 적합도 50:30:20(피톤치드/강수/대기질)은 제안값; 미래 대기질 미확보 시 최종 점수 null, 관측은 참고 표시. 공식 위험/운영 중단은 추천 제외. ML/RAG는 향후 확장.

## 7. Agent 동작
Planning → Tool Calling → Analysis → Recommendation → Validation → Response. Tool 후보: search_forests, get_forest_species, get_weather_forecast, get_weather_history, get_air_quality, get_travel_time, calculate_phytoncide_index, calculate_visit_score, validate_plan. 반복 횟수 및 타임아웃 제한, 실패 시 명시적 오류 반환. Scheduler가 재평가를 시작하며 기존 일정 변경은 사용자 승인 필수. 재평가 주기 1시간은 초기 제안값이며 API 한도 확인 후 확정. 동일 일정/예보 버전의 중복 알림 방지. 날짜/시간은 KST 기준으로 표시한다.

## 8. 화면 요구사항
대시보드(오늘/예보/추천), 지도(마커/상세), 산림 상세(수종/시간대별 지수/출처), AI 플래너(조건 입력/추천 근거), 내 일정(조회/수정/삭제), 알림(대안/승인). 모바일 대응. 샘플 데이터에는 명확한 표시. API 실패/로딩/빈 결과 화면 제공.

## 9. 비기능 및 보안
MVC + Service + Repository, 외부 Client 분리. 내부 API 인증 및 외부 비공개, 타임아웃과 제한된 재시도. API 키/DB 비밀번호/.env는 GitHub 및 Drive 업로드 금지. 지도 JS 키는 허용 도메인 제한. 회원 인증 제외 MVP는 개인 개발 환경으로 제한하고 공개 배포 전 접근 통제 필요. 사용자 출발지 등 개인 정보는 최소 저장. 로그에 인증정보 금지. 자동화 테스트 및 검사 도구 없이 수동 실행/기능 확인 기록.

## 10. 5일 계획
| 일차 | 작업 | 완료 기준 |
|---|---|---|
| 1 | PRD, UI/UX, 시스템/DB/API/Agent 설계, 데이터 확보 확인, Harness | 문서 확정 및 데이터 위험 확인 |
| 2 | Spring Boot, 신규 DB, 공공 API, 산림정보 | DB 연결 및 실제 API 수동 확인 |
| 3 | FastAPI, LLM Provider, 계산 엔진, LangGraph | 추천 및 재평가 응답 확인 |
| 4 | React, Kakao Map, 일정, Scheduler, 알림 | 전체 사용자 흐름 실행 |
| 5 | 통합 실행 확인, 오류 수정, README, 발표 | 추천→저장→변화→대안→승인 시연 |

## 11. Harness 및 저장소
GitHub: https://github.com/shinohshim-cyber/forest_agent.git (소스 및 Markdown 기준 저장소). Google Drive: https://drive.google.com/drive/folders/1nqOwBMQnK2nAjqvzuVJpAsEZ_VRK-D0Z (문서, 데이터, 참고자료, 단계별 백업, 발표). AGENTS.md, .editorconfig 원본, docs/PRD.md, UI_UX.md, ARCHITECTURE.md, DATABASE.md, PHYTONCIDE_MODEL.md, PHYTONCIDE_RESEARCH.md, API_SPEC.md, AGENT_DESIGN.md, DATA_SOURCES.md, PLAN.md, VERIFICATION.md, PROGRESS.md 관리. 단계별 계획→구현→수동 확인→진행 기록→커밋/푸시→Drive 백업. 기존 변경 보존, 강제 푸시 금지. 승인 후 다음 단계 진행.

## 12. 미확정 사항 및 완료 판단
연구 예측식 후보 확보 완료; 적용 범위 검증, 측정 데이터, 임상도 확보/매칭, 초기 산림욕장 선정, API 인증/쿼터, Groq/Ollama 모델, DB 계정/생성 권한/SSL/PostGIS, GitHub 쓰기 권한은 확인 대기. 실제 데이터가 부족하면 샘플 시연과 실서비스 기능을 구분한다. 5일 안에 모든 외부 연동 성공을 보장하지 않으며 핵심 추천 및 재계획 흐름을 우선한다. 현재 PRD 작성 단계이며 구현 및 실제 연결 검증은 미수행.
