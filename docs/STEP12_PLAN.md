# STEP 12 — FastAPI·연구 계산 엔진·LangGraph 작업 계획

2026-12-10 KST | 사용자 구현 승인 후 샘플 AVAILABLE 저장·재사용 확인 / 전체 LLM 안정화 대기

계획 제시 후 사용자의 '네 진행해주세요'로12-A~12-C와 모델 조회/전용 deadline/세션409 제안을 승인받았다. 아래 계획 작성 당시의 미승인 표현은 이 후속 승인으로 대체한다. 샘플 SQL 실행·재계획 수치 정책 활성화·운영 모델 승인은 포함하지 않는다. 최신 실제 결과는 VERIFICATION/PROGRESS를 따른다.

후속 구체 샘플 등록안은 별도로 승인받아 SQL09 단일 적용/ID900001 매핑·AVAILABLE 저장/프로필 재사용을 확인했다. 재계획 수치 정책·연구 운영 승인은 여전히 포함하지 않는다. SQL09 재실행 금지, 결과는 DATABASE_STEP12/step12_sample_verification.json 참조.

## 현재 기준과 목표

AGENTS v1.4, API_SPEC v1.2, AGENT_DESIGN v1.3, PHYTONCIDE_MODEL 및 최신 DECISIONS를 적용한다. 설계 v1.1 원본과 .editorconfig는 보존한다. STEP 10 실행 기반과 STEP 11 조회 계층을 재사용한다. 현재 FastAPI는 health/내부 인증만, Spring→FastAPI는 AiHealthClient만 구현돼 있다. agents/engines/clients/llm 디렉터리는 초기 구조다.

STEP 11에서 승인된 실제 장소는 광교산 산림욕장 ID1·노적봉공원 ID2다. 2026-12-09 실제 확인에서 기상132행·대기2행 저장 및 동일 조회 중복 방지를 확인했다. 이 개수는 당시 기록이며 오늘 재조회한 현재 행 수가 아니다. public-env-20261209-v1 연결과10/240/120분 정책을 유지한다. 나머지3곳 좌표, 전체 수종·운영·위험, 미래 방문시점 대기질은 미확정이다.

이번 단계 목표는 샘플로 재현 가능한 결정론적 계산, 실제 자료 부족의 정직한 응답, 제한된 단일 Agent 실행이다. DRAFT 모델을 운영 승인하거나 실제 추천 가능으로 바꾸는 작업이 아니다. 초기5곳 전부 확보를 샘플 엔진 개발의 선행조건으로 삼지 않는다. STEP 11 전체 완료 여부는 별도로 유지한다.

## 구현 순서와 승인 범위

아래 12-A~12-C는 이번 구현 승인 대상으로 제안한다. 아직 승인되지 않았으며 이번 계획 작성에서는 소스·DB·환경변수를 변경하지 않는다. 각 묶음의 결과를 수동 확인하고 PROGRESS/VERIFICATION에 기록한다. 외부 미확정 조건에 의존하는 항목은 확인된 범위까지만 완료 처리한다.

|묶음|작업과 산출물|완료 판단|
|---|---|---|
|12-A 계산 기반|Pydantic 요청/응답, ResearchEngine/VisitScoreEngine, 내부 계산 API, 명시 샘플 요청 예제|같은 입력 재현, DRAFT 실제 차단, 결측·위험·단위/월 경계 확인|
|12-B Spring 연결|고정 Spring 읽기 Client, 모델 등록값 조회 보완, 분석 facade/결과 검증·저장, forecast/analysis 공개 경로|인증·sample/live·ID/FK·버전 검증, 실데이터 UNAVAILABLE, 동일 AVAILABLE 입력 재사용|
|12-C 단일 Agent|명시 Provider factory, 의도 스키마, chat/recommend·evaluate/replan 그래프, Spring 대화 facade/저장|준비된 모델로 구조화/도구 제한/오류·다중 턴 확인, 모델 미준비는 미확인 표시|

1인5일 계획의 3일차 범위로 위 순서를 사용한다. 경과한 달력 시간과 개발 일차를 동일시하거나 완료일을 보장하지 않는다. 화면 개발·Kakao 지도·일정 CRUD/승인·Scheduler·알림은 STEP 13에서 별도 승인받는다. evaluate/replan은 이번에 순수 판단/초안 반환까지만 구현하고 자동 실행·일정 변경은 하지 않는다.

## 계산 엔진 계약

- ResearchEngine Protocol/버전 factory를 두고 research-2021-v1만 등록한다. 문서 식 (5), (6)과12개월 SI를 그대로 버전 관리한다. `MCC=(31.669*T+11.027+0.2*21.935*H)*SIc`, `MCD=(9.587*T+19.804+0.2*6.867*H)*SId`다. 상대습도65%는65, 출력은 ng/Sm³이며 풍속·강수를 연구식에 추가하지 않는다.
- validAt을 Asia/Seoul로 변환해 월을 고른다. 유한값/습도0~100/면적비0~1/합1(오차1e-6)/동일 수종 버전·출처를 확인한다. 혼효림·미분류 잔여 면적을 재정규화하지 않는다. -4°C 이하 모델상0은 실제 불검출 보장이 아니며 다른 필수 검증과 DRAFT 차단을 우회하지 않는다. 나머지 음수 결과는 UNAVAILABLE다.
- 합계가 설명되는 침엽/활엽 면적만 가중합한다. `100*min(max(C,0)/1500,1)`과 포화 경고, 원시 농도를 분리한다. 1500/계수/SI/analysis_config.yaml 가중치·visit-v1을 바꾸지 않는다. 숫자 계산에 Decimal 등 명시적 정밀도를 사용하고 표시/DB 반올림 경계를 문서화한다. 원시 값과 반올림된 저장값을 같은 정밀도로 주장하지 않는다.
- DRAFT는 isSample=true에만 허용한다. 실제 요청은 수종이 추가돼도 운영 승인 전 농도·점수 null/UNAVAILABLE다. 모델 상태/등록 설정 불일치·미지원 버전·누락 자료를 분리하고 승인된 모델이 없다는 이유로 다른 버전으로 전환하지 않는다.
- VisitScoreEngine은 분석/강수/방문시점 대기질/위험과 profile을 검증한다. 미래 대기질이 없으면 종합 점수 null이다. 참고 관측을 미래 입력으로 복제하지 않는다. UNSAFE가 점수·일반 결측보다 우선하며 score=null, UNKNOWN은 안전 확인이 아니다. 등급 기준/적용시점 미확정이면 종합 수치 산출을 보류한다.
- 내부 계산 예제는 가상 입력/가상 참조 ID와 isSample=true를 명시하고 DB 행으로 오인시키지 않는다. 실제 산림 ID에 가상 날씨/수종을 붙여 저장하지 않는다. 단독 FastAPI 계산 확인은 Spring 저장/FK 검증을 대신하지 않는다.

## API·저장·도구 경계

API_SPEC의 `/internal/analysis/phytoncide`, `/internal/analysis/visit-score`, `/internal/ai/chat`, `/internal/ai/recommend`, `/internal/plans/evaluate`, `/internal/plans/replan`을 사용한다. Spring 공개 경로는 `/api/forests/{id}/analysis`, `/forecast`, `/api/ai/chat`, `/recommend`, `/sessions`, `/sessions/{id}/messages`다. camelCase/문자열 bigint/offset 시각/requestId·내부 토큰 계약을 유지한다. 정상 자료 부족200과 잘못된 DTO422, 인증401, 상류/시간초과 오류를 구분한다. FastAPI 초안에는 DB ID를 생성하지 않고 Spring이 저장 후 부여한다.

FastAPI는 고정 Spring base URL과 읽기 전용 allowlist만 호출한다. 기존 forests/detail/weather/air-quality 응답의 정상 DTO·UNAVAILABLE union을 모두 파싱한다. 읽기 API가 내부적으로 환경 스냅샷을 갱신할 수 있다는 기존 계약은 유지한다. FastAPI가 SQL·DB 자격증명·쓰기 API를 갖지 않으며 도구가 Agent를 재호출하지 않는다. Groq/Ollama 통신은 지정 Provider Client에만 두고 공공 API 접근은 Spring에 둔다.

**추가 계약 제안:** `GET /internal/phytoncide-models/{modelVersion}`을 인증된 Spring 읽기 경로로 추가한다. DTO는 modelVersion/status/configuration/sourceUrl만 제공하고 Pydantic으로 재검증한다. Python 고정 계수/SI/정규화와 DB 등록값의 의미상 일치를 검사하고 불일치 시 계산하지 않는다. 새 DDL 없이 기존 모델 repository를 사용한다. bootstrap의 해당 경로는503이다. API_SPEC_STEP12 보완 문서에 계약을 먼저 기록하고 원본 API v1.2는 보존한다.

Spring AnalysisService가 입력 수집 → FastAPI 호출 → 결과 검증 → 짧은 저장 트랜잭션을 조정한다. 외부 HTTP는 DB 트랜잭션 밖이다. forest/weather/air/model/species의 모드·ID·시각·버전 일치를 검증하고 Python 응답의 임의 ID·값·상태를 그대로 저장하지 않는다. AVAILABLE 재사용은 기존 유일키 forest/weather/validAt/speciesVersion/modelVersion/isSample와 완전한 입력 일치에 한정한다. 방문 점수는 policyVersion/profile/weights/환경·위험·선호도 입력까지 일치해야 하며 현재 조회 인덱스만으로 캐시 적중을 판단하지 않는다. 최신 UNAVAILABLE을 과거 AVAILABLE로 대체하지 않는다. 모델/정책 변경 시 새 버전, 기존 결과는 불변이다.

기존 13테이블과 승인된 UNSAFE-null CHECK를 사용한다. 이번 계획은 새 SQL 실행을 승인하지 않는다. 샘플 산림/수종/환경 DB는 현재0건이다. 전체 샘플 그래프·저장 시연에 필요한 seed는 별도 SQL/행 수/해시 검토안을 만들고 사용자 승인 후에만 실행한다. 승인 전 단독 샘플 계산과 실제 조회의 결측 응답을 먼저 확인한다. 기존 스키마/SQL08 재실행·운영 모델 승인·역할/권한 변경은 하지 않는다.

## Agent와 LLM

요청별 State를 만들고 AGENT_DESIGN의 intent→검증→계획→조회→분석→정렬→검증→응답 흐름을 사용한다. 단일 Agent/공통 노드만 사용하며 별도 checkpointer·멀티 Agent·RAG를 도입하지 않는다. 최근10개 메시지와 검증된 조건을 Spring에서 받아 명시 변경·취소만 반영한다. 일정 생성/변경/취소 의도는 사용자 UI 확인 안내를 반환한다.

후보 최대10/추천 최대3/도구 실제 호출과 재시도 합계12/Agent100초/Spring110초/Axios120초 계약을 유지한다. 후보별 호출로 예산이 부족하면 남은 후보 미분석을 표시한다. 읽기 일시 오류만 최대1회, 남은 전체 시간 안에서 재시도하며 응답 늦음·취소 이후 결과는 저장하지 않는다. 현재 Spring AI RestClient의 읽기5초는 health용으로 유지하고 Agent 전용 Client에 전체 deadline을 반영한다. 내부 Spring 환경 조회의 공유20초 예산도100초 안에 포함한다.

LLM_PROVIDER=groq|ollama를 명시 선택하고 해당 모델만 사용한다. 모델 미설정/실패 시 자동 Provider 전환이 없다. 자연어 구조화/Pydantic 검증·최대1회 수정 요청은 전체 예산 안에서만 수행한다. ID·좌표·숫자·점수·순위는 검증된 데이터와 결정론적 코드만 제공한다. 도구 문자열의 명령/임의 URL/SQL/쓰기 요청을 실행하지 않는다. 응답 불일치는 검증된 템플릿으로 대체하되 Provider 실패를 추론 성공으로 표시하지 않는다. 로그에는 상태·도구명/횟수·오류코드·소요시간만 남기고 숨은 추론/원문 인증 URI/비밀값·LangSmith tracing을 저장하지 않는다.

evaluate는 LLM 없이 동등한 버전·profile·방문시점 평가를 비교한다. 위험 우선, 기준/최신 자료·필수조건·위험 미확인은 UNKNOWN이다. replan은 동일 장소 다른 시간→다른 장소 순으로 검증된 초안만 반환한다. 비교 불가한 점수로 개선을 주장하지 않고 대안 없음/위험을 명시한다. Spring 일정 변경·알림 저장·Scheduler 실행은 STEP 13 범위다.

## 충돌·미확정 및 구현 승인 시 선택할 제안

|항목|현재 근거/차이|이번 계획의 처리|
|---|---|---|
|연구 SI 설명|RESEARCH는 월 평균을 추가 가정으로 표현, MODEL은 원문 동일 월 평균으로 설명. 원문 표 이미지/학습 범위 검증 미완료|문서의 고정 숫자는 샘플에만 재현하고 원문 해석·운영 타당성은 미확정으로 남김|
|옛 문서의 DB 미접속·빈 매핑|최신 DECISIONS/STEP11 보완에는 실제 접속·2곳 등록/환경 저장 완료|역사 문구를 현재 미구현으로 해석하지 않음. 오늘 재실행 결과로도 표시하지 않음|
|모델 등록값 확인 경로 없음|API v1.2는 설정/DB 일치 요구, 기존 내부 GET에는 모델 없음|위 모델 읽기 API 추가 제안. 모델 상태를 요청자가 임의 승인 불가|
|일반 AI Client5초|Agent100초 계약과 차이|health Client 유지/Agent 전용 deadline 분리 제안|
|세션 동시성|직렬화 또는409가 설계 제안|개인 단일 Spring 프로세스에서 세션 진행 중409 제안. 잠금 범위·해제/타임아웃 문서화. 세션 sample/live 불변|
|재계획 정책|15점 하락·10점 개선·최대6시간·강수회피 POP≤20 AND 강수0은 제안값|미확정값으로 표시. 승인 시 별도 버전의 Agent 정책 설정에 기록하며 visit-v1 가중치와 분리. 승인 전 임의 활성화 금지|
|대기질 등급/위험·운영 공급원|공식 적용시간/등급 변환·미래 대기질 미확보|관측 참고/미래 종합null/위험UNKNOWN. 샘플 등급은 가상으로 명시하고 실제 환산은 근거 확보 후|
|출발지/이동|공개 map/search만 구현, 내부 출발지 선택 및 travel-time 미구현|이동 조건 미확인은 질문/조건부 응답. Haversine·LLM으로 소요시간 대체 금지. Mobility 연동은 후속 별도 범위|
|독립 위험 알림|notifications 제안 FK 필수|이번에는 평가 결과 상태로 표현, 스키마 추가·독립 알림 저장은 보류|
|LLM Provider/모델|설정 스키마만 존재, 실제 추론 미확인|기존 명시 환경 설정을 우선 확인. 선택값 부재 시 엔진/DTO는 계속하고 실제 모델 호출은 보류, 임의 모델 선정·다운로드 금지|
|샘플 전체 흐름|샘플 DB0건|샘플 seed 승인 전 전체 저장/다중 턴 시연 완료 주장 금지|

구현 승인 요청은 12-A~12-C와 모델 읽기 API·전용 deadline·세션409 제안을 포함한다. 재계획 임계값의 활성화, 샘플 SQL 실행 및 운영 모델 승인은 별도 명시 결정이 필요하다. 미확정 수치 정책을 묵시적 승인으로 확정하지 않는다.

## 필요한 개발 환경과 변경 예정 파일

환경은 기존 Java21/Gradle, Python3.12 가상환경, loopback Spring8080/FastAPI8000을 사용한다. 설치 버전은 DEPENDENCIES/requirements.txt의 기존 고정 조합을 유지한다. 새 패키지·최신 버전 권고는 이번에 추가하지 않았으며 설치/import·실제 graph/structured output 호환성은 구현 시 확인한다. Ollama 선택 시 기존11434 프로세스/모델을 확인하고 사용자 프로세스를 종료하거나 새 모델을 자동 다운로드하지 않는다.

내부 토큰을 양쪽 프로세스에 동일하게 주입하고 Python용 SPRING_API_BASE_URL(신규 설정 제안), Spring용 AI_SERVER_URL을 고정한다. DB·공공 API 키는 Spring에만 제공한다. LLM_PROVIDER와 해당 GROQ_API_KEY/GROQ_MODEL 또는 OLLAMA_BASE_URL/OLLAMA_MODEL만 Python에 전달한다. 명시 EnvFile/허용 변수 임시 주입·복원을 사용하고 .env 자동 로딩·비밀값 출력/영구 저장을 하지 않는다. 기존 계정/비밀번호·승인된 지정 DB_SSL_MODE=disable 예외와 환경 신선도 정책을 유지한다.

|영역|변경 예정 파일/역할|
|---|---|
|Python 진입/DTO|app/main.py, controllers/{analysis,agent,plan}_controller.py, schemas/{analysis,intent,agent,plan}_schema.py, models/ 분석 입력·결과 타입|
|Python 계산|engines/base.py, factory.py, phytoncide/{research_engine,coefficients,normalization,validator}.py, visit_score.py|
|Python 조정/접근|services/{analysis,nlp,agent}_service.py, clients/spring_client.py, config/settings.py, llm/factory.py|
|Python 그래프|agents/state.py, graph.py, nodes/{intent,clarification,planning,collect,analysis,ranking,validation,response,evaluate,replan}.py, tools/{forest,weather,air_quality,analysis}.py, prompts/. travel 도구는 계약 확보 전 사용 불가를 명시|
|정책 설정|config/analysis_config.yaml 원래 가중치 유지, 필요 시 config/agent_policy.yaml에 승인된 재계획 설정 별도 버전 관리|
|Spring DTO/Client|dto/ 분석·대화·모델 DTO, client/AiAnalysisClient.java·AiAgentClient.java, config/HttpClientConfig.java 분석/Agent 전용 설정|
|Spring 서비스/조회|controller/AnalysisController.java·AgentController.java·InternalReadController.java, service/AnalysisService.java·AgentService.java·ModelService.java, 관련 repository 저장/조회 및 Entity 생성 경계|
|실행/문서|scripts/ 명시 주입 수동 실행 도구, docs/API_SPEC_STEP12.md·MANUAL_SCENARIOS_STEP12.md·샘플 요청 JSON, README·PLAN·PROGRESS·VERIFICATION·필요 시 DECISIONS|

목록은 기존 MVC 디렉터리 내 예상 파일이며 작은 관련 타입은 합칠 수 있다. 원본 설계 v1.1/기존 SQL/.editorconfig/사용자 .gitignore/.env를 수정하지 않는다. Frontend 구현과 자동 테스트·스타일 검사·CI/CD는 추가하지 않는다. 의존성 변경이 실제로 필요할 때만 이유/호환성 확인 후 requirements를 갱신한다.

## 수동 확인 방법과 완료 조건

자동 테스트 코드를 만들지 않고 실행한 요청/시각/상태/한계만 기록한다. 아래 항목은 **계획이며 아직 실행 결과가 아니다.**

1. FastAPI 인증 실패401, 잘못된 DTO422, 문자열 ID/offset/camelCase 및 공통 requestId 확인. Python 기동/기존 health 회귀 확인.
2. 직접 샘플 요청으로 7월25°C/65%·침엽/활엽·70:30 계산을 문서 예제와 대조하고 정규화/포화/재현성 확인. -4°C 경계·다른 월·KST 월 경계·습도101·비율 합/혼효림·결측·음수·비유한 입력의 상태 확인. 실측 정확도 검증과 구분.
3. 실제 모델 DRAFT 차단, 설정 불일치, 샘플 혼합 금지, 실제2곳 수종 결측/종합null 확인. 미래 대기질 부재와 UNSAFE 우선/UNKNOWN 응답을 서로 구분.
4. Spring→FastAPI 분석 후 승인된 입력만 저장되는지 확인. AVAILABLE 샘플 저장/재사용은 샘플 SQL 별도 승인·등록 후 수행하며 승인 전에는 미확인으로 남김. UNAVAILABLE과 기존 AVAILABLE 대체 금지, 기존 유일키·다른 테이블 영향 확인.
5. 준비된 Provider 한 종류로 상대 날짜/조건 유지·명시 변경/누락 질문·추천 고정 의도·일정 안내·구조화 실패 확인. 미준비 Provider를 성공으로 기록하지 않음. 실제 도구 근거·응답 숫자 일치/삽입 명령 거부/12회·100초 제한·취소·오류 확인. 전체 샘플 그래프는 별도 seed 준비 이후.
6. evaluate/replan에 위험·버전 불일치·기준/대안 없음을 입력해 UNKNOWN/UNSAFE·기존 일정 유지 확인. 미확정 임계값 시나리오는 정책 명시 승인 후 확인. 일정 승인/알림/모니터링 전체 흐름은 STEP13 미확인으로 남김.
7. 검증용 프로세스만 종료하고8000/8080 해제 확인. DB 대상/모델 상태/샘플 분리·비밀값 제외를 확인하고 PROGRESS/VERIFICATION에 실제 결과 기록. Spring은 bootJar -x test, 필요할 때 기존 화면 빌드만 수행하며 자동 테스트/스타일 검사를 추가하지 않음.

저장은 승인 범위만 로컬 커밋하고 비밀값 제외 git archive ZIP/manifest를 생성한다. GitHub push와 Drive 업로드는 이전 사용자 거절을 유지해 재시도하지 않는다. 원격 최신 동기화/Drive 업로드 완료로 표시하지 않는다. 원격 주소와 로컬 추적 상태만 확인하고 최종 커밋/백업 경로를 안내한다. STEP13은 자동 진행하지 않는다.
