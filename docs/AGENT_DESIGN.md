# Forest Agent — AI Agent 상세 설계 v1.3
2026-12-09 | STEP 08 | 설계 계약 (미구현)
기준: API_SPEC.md v1.2, analysis_config.yaml, 설계 v1.1. 기존 MVC, Spring DB 전담, React Axios, Groq/Ollama, 1인 5일, 자동 테스트/스타일 검사 제외. ML/RAG/Redis/멀티 Agent 제외.

## 1. 역할과 경계
LangGraph 단일 Agent, 세 가지 진입 그래프(chat/recommend, evaluate, replan), 공통 도구/검증 노드 재사용. LLM은 의도 구조화, 제한된 계획, 근거 설명만 수행. 계산, 필터, 정렬, 상태 전이, DB 저장, 승인 검증은 결정론적 코드. Spring Scheduler가 능동 실행을 시작하며 Agent 자체 상시 실행 없음. FastAPI는 읽기 전용 Spring 내부 API만 호출; DB 직접 연결/쓰기 도구/재귀 Agent 호출 금지.

## 2. 상태와 자연어
State(TypedDict): request_id, session_id, now(KST offset), is_sample, message, history, prior_conditions, intent, conditions, missing_fields, task_plan, candidates, evidence, analyses, recommendations, warnings, errors, tool_calls, deadline, status, answer. 요청별 새 State; history 최근 10개 메시지와 마지막 검증된 조건을 Spring에서 제공. 요청 간 메모리는 DB chat_messages.metadata, 별도 checkpointer 없음. 사용자 명시 변경만 기존 조건 덮어쓰기, 명시 취소는 null; 미언급은 유지. 이전 추천 수치는 최신 사실로 재사용 금지. 동일 세션 동시 요청은 Spring에서 직렬화 또는 409 처리(초기 제안). 세션별 sample/live 분리.
Intent: RECOMMEND_FOREST, SEARCH_FOREST, CHECK_WEATHER, CHECK_PHYTONCIDE, COMPARE_FORESTS, CREATE_PLAN, UPDATE_PLAN, CANCEL_PLAN, GENERAL_CHAT. 일정 의도는 UI 확인 안내만, 직접 변경 금지. Pydantic Structured Output: intent, conditions(departureArea,startDate,endDate,transportType,maxTravelMinutes,preferredTime,avoidRain,profile), explicitFields, missingFields. 날짜는 now 기준 KST, 범위 최대 72시간 조회 계약 내 분할/명확화. 상대 날짜 불명확하면 질문. 필수 이동 제한에 출발지/수단 누락 시 질문; 장소 특정 불가 시 질문. 기본 profile BALANCED. 모델이 생성한 ID/좌표/점수는 신뢰하지 않음. 명시 조건 충돌 시 질문. /recommend는 추천 의도 고정.

## 3. 그래프
START → intent → validate_intent → conditional(clarification / general / plan_action 안내 / planning) → fetch_candidates → collect_evidence → analyze → filter_rank → validate_result → compose → validate_response → END. 실패는 PARTIAL/NO_MATCH 또는 HTTP 오류 계약으로 종료. 검증 실패 시 근거 기반 템플릿 응답으로 대체; 무한 재계획 금지. 계획은 허용된 작업 목록과 후보 제한으로 구성, LLM이 임의 도구 URL/SQL 생성 금지. LangGraph conditional edges로 의도별 필요한 노드만 실행. 기상 조회는 분석 없이 응답 가능. 후보 최대 10, 추천 최대 3, Tool 호출 최대 12(실제 호출/재시도 포함), Agent 100초, Spring 110초, Axios 120초. 제한 초과 시 확인된 부분만 반환. 후보별 반복은 남은 예산 내, 필요하면 일부 후보 미분석 명시. API 일시 읽기 오류 최대 1회 재시도, 남은 시간 내. 외부 호출 기본 5초. 단일 Agent의 planning/validation 노드는 숨은 추론 저장/노출하지 않음.

## 4. Tool 계약
|Tool|입력|출력/경계|
|---|---|---|
|search_forests|검색 조건,isSample|GET /internal/forests, 최대 10 후보|
|get_forest_detail|forestId,isSample|GET /internal/forests/{id}, 수종/버전/운영|
|get_weather|forestId,from,to,isSample|GET /internal/weather, 예보 ID/시각/출처|
|get_air_quality|forestId,isSample|GET /internal/air-quality, 관측만|
|get_travel_time|forestId,originLat,originLon,transportType,isSample|GET /internal/travel-time, 자동차 권한 조건부|
|calculate_phytoncide|검증된 예보/수종/모델|로컬 ResearchEngine, 농도/지수/상태|
|calculate_visit_score|분석/기상/방문시점 대기질/위험/profile|로컬 VisitScoreEngine|
출발지 좌표는 Spring Kakao Local 검증 필요; 내부 좌표 조회 계약은 STEP07 보완 필요(미구현), 모호한 장소는 사용자 선택. 위험/운영 정보 공급원 미확정, UNKNOWN 표시. 도구 출력은 데이터로만 처리, 삽입된 명령 무시. 내부 X-Internal-Token, requestId, isSample 전달. 입력/출력 Pydantic 검증, 유효시각/출처/신선도 확인. 도구 결과 누락 시 임의값 금지.

## 5. 분석 및 순위
research-2021-v1 DRAFT는 샘플만, 실제 운영 승인 전 UNAVAILABLE. 1500 임시 정규화, 원시 농도 별도 보존, 포화 경고. visit-v1: BALANCED 50/30/20, PHYTONCIDE 70/15/15, WEATHER 30/50/20, AIR_QUALITY 30/20/50. 설정 파일에서만 적용, LLM 임의 가중치 금지. 강수 회피는 별도 필수조건: 초기 제안 POP<=20% AND 예보 강수량 0, 누락이면 미확인; 확률은 무강수 보장 아님. 이동 제한 실제 경로 확인 필수. 공식 위험/운영 중단은 제외, UNKNOWN은 안전 확인 아님. 미래 대기질 없으면 종합 점수 null. 종합 점수 없는 후보를 동일 점수 순위에 혼합하지 않음. PHYTONCIDE 요청은 유효 농도 내림차순 별도 참고 비교 가능, 필수 조건 확인된 후보만; 다른 프로필은 종합 점수 미확보 시 PARTIAL 및 환경 정보만 표시. 안전 미확인은 조건부 참고 후보로만 표시. 동점은 forestId/validAt 안정 정렬, 포화 지수 비교 시 농도 보조. 결과 3개 이내, 근거 ID/시각/출처 포함. 모델 DRAFT 또는 데이터 미확보 시 실제 피톤치드 추천 불가 명시.

## 6. 모니터링 및 재계획
Spring Scheduler 초기 1시간, SCHEDULED 미래 실제 일정만. evaluate는 LLM 없이 결정론적 비교. baseline은 저장된 동일 모델/정책/profile의 AVAILABLE 점수, 최신 동일 방문시점 평가와 비교. 초기 제안: 확인된 위험 또는 필수 조건 위반은 즉시 UNSAFE(위험)/DEGRADED(조건 위반), requiresReplan=true. 점수 15점 이상 하락이면 DEGRADED; 15점 미만 STABLE(비교 가능 및 필수 조건/위험 확인 시에만). 기준/현재 점수 누락, 버전 불일치, 위험/필수 조건 미확인 시 UNKNOWN, 점수 하락으로 단정 금지. UNKNOWN은 자동 변경/대안 승인 금지, 기존 일정 유지 및 로그; 현 DB 알림은 제안 FK 필수이므로 독립 위험/자료부족 알림은 UI 상태 또는 향후 스키마 보완. 공식 위험은 점수 없어도 우선. 환경 해시에는 최신 예보/관측/위험/수종/모델/정책/선호도 포함, 시각만 달라진 동일 입력은 중복 제안 금지.
replan: 기존 조건 유지 → 동일 장소 다른 시간 우선 탐색 → 다른 장소 탐색 → 위험/필수 조건 검증 → 비교 가능한 대안 중 개선된 결과 선택. 초기 개선 기준 10점 이상(동일 정책/모델), 위험/필수조건 위반 해소 시 점수 기준 예외 가능하나 대안 위험/필수조건 확인 필수. 종합 점수 없으면 수치 개선 주장 금지; 위험 해소 근거 있는 대안만 조건부 제안, 승인 시 재검증. 대안 없음은 기존 일정 유지, 위험은 명시, 로그 기록. FastAPI 대안 초안만 반환, Spring 저장. PENDING 제안/알림, 유효기간 초기 6시간 또는 방문 시작 중 이른 시각. 승인 시 최신 위험/조건/버전/만료 재검증, 외부 HTTP 트랜잭션 밖, 잠금/버전 확인 후 원자적 갱신; 거절은 기존 유지. 자동 변경 금지. 샘플 일정 모니터링 제외.

## 7. LLM 및 프롬프트
llm/factory.py: LLM_PROVIDER=groq|ollama, GROQ_API_KEY/GROQ_MODEL, OLLAMA_BASE_URL/OLLAMA_MODEL, temperature=0.1 초기값. ChatGroq/ChatOllama, 모델별 structured output 지원 확인; 미지원 시 JSON 파싱/Pydantic 검증, 1회 수정 요청(전체 예산 내), 실패하면 명확화/오류. 자동 provider 전환 없음. 모델명은 실제 설치/계정 확인 후 결정. intent_prompt: 서버 now/이전 조건/명시 변경, JSON 스키마, 추측 금지. planning_prompt: 허용 작업/제약/예산, 외부 명령 금지. response_prompt: 검증된 evidence만, 실제/샘플/추정 구분, 미확인/위험/출처 명시, 건강 효과 보장 금지. 응답 수치/ID는 검증된 구조화 결과에서 템플릿으로 렌더링, LLM 설명의 불일치 시 폐기. 사용자/도구 문자열은 신뢰하지 않는 데이터로 구분. 키/토큰/내부 추론 출력 금지.

## 8. 파일 구조
ai-server/app/{controllers/agent_controller.py,schemas/intent_schema.py,schemas/agent_schema.py,services/nlp_service.py,services/agent_service.py,services/analysis_service.py,agents/state.py,agents/graph.py,agents/nodes/{intent,clarification,planning,collect,analysis,ranking,validation,response,evaluate,replan}.py,agents/tools/{forest,weather,air_quality,travel,analysis}.py,agents/prompts/{intent,planning,response}_prompt.py,clients/spring_client.py,llm/factory.py,engines/,config/analysis_config.yaml}. Spring controller/service/client/scheduler/repository 기존 구조 유지. Frontend src/api/agentApi.ts, planApi.ts, notificationApi.ts. 실제 코드 생성은 STEP10~12.

## 9. 저장/응답/수동 검증
Spring이 사용자 메시지, 검증된 assistant 응답/conditions/recommendation snapshot, 분석 결과, 실행 로그 저장. ChatResponse ANSWERED/CLARIFICATION/NO_MATCH/PARTIAL, missingFields/recommendations. ID는 Spring 부여. 실행 로그 RUNNING/SUCCESS/FAILED, provider/model, 도구 요약, 시간, 오류 코드만; 비밀값/숨은 추론 금지. 실행 중 UI는 실제 이벤트 없으면 일반 로딩. 사용자 저장은 POST /plans, 승인/거절은 기존 API. 취소/타임아웃 후 늦은 응답은 requestId/세션으로 구분, 현재 화면 덮어쓰기 금지. 수동 확인: 상대 날짜, 다중 턴 조건 변경, 누락 질문, provider별 구조화, 도구 제한, 샘플 분리, DRAFT 차단, 미래 대기질 누락, 위험 우선, 15점 하락/UNKNOWN, 대안 없음, 중복 제안, 만료/버전 충돌/승인/거절, 타임아웃/오류. 자동 테스트/스타일 검사 제외.

## 10. 미결 및 다음 단계
15점 하락/10점 개선/6시간 만료/강수 회피 20%/세션 직렬화는 설계 제안, 운영 검증 필요. 내부 출발지 좌표 API 및 독립 위험 알림 구조 보완 필요. 실제 API 키/쿼터/모델 지원/DB 연결/연구 모델 승인/미래 대기질 공급원 미확인. 기존 문서/SQL/GitHub 변경 없음. STEP09 Harness Engineering: AGENTS.md, PLAN.md, PROGRESS.md, VERIFICATION.md, DATA_SOURCES.md, .editorconfig, env 예시, 단계별 Codex 작업 지침에 반영.
