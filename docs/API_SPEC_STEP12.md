# STEP 12 API 보완

2026-12-10 | 구현 계약. API_SPEC v1.2/AGENT_DESIGN v1.3 원본 보존.

## 구현 경로

|서비스|경로|계약|
|---|---|---|
|FastAPI|POST /internal/analysis/phytoncide|PhytoncideInput → PhytoncideResult. DRAFT 샘플 계산/실제 차단|
|FastAPI|POST /internal/analysis/visit-score|VisitInput → VisitResult. 위험 우선/미래 대기질 없음 null|
|FastAPI|POST /internal/ai/chat, /recommend|AgentInput → ChatDraft. recommend는 추천 의도 고정|
|FastAPI|POST /internal/plans/evaluate, /replan|입력 스냅샷 → 평가/대안 초안. DB·일정 쓰기 없음|
|Spring|GET /internal/phytoncide-models/{modelVersion}|{modelVersion,status,configuration,sourceUrl}, 내부 인증 필수. DB 미연결503|
|Spring|GET /api/forests/{id}/analysis|validAt,profile=BALANCED,isSample=false → AnalysisSlot 또는 UNAVAILABLE|
|Spring|GET /api/forests/{id}/forecast|from,to,profile,isSample → AnalysisSlot[] 또는 UNAVAILABLE, 최대72시간|
|Spring|POST /api/ai/chat, /recommend|{sessionId?,message,isSample=false} → Spring ID가 부여된 대화 응답|
|Spring|GET /api/ai/sessions, /sessions/{id}/messages|page/size → {items,page,size,total}|

FastAPI 내부 경로는 X-Internal-Token 필수다. 인증 실패401, DTO 형식422, 정상 자료 부족200 UNAVAILABLE, 연동/모델 미설정503, 상류 실패502, 제한429, 시간초과504. 원문 오류·인증 URI·키는 반환하지 않는다. 요청 ID는 FastAPI 및 Spring 내부 GET에서 유효 UUID를 전달하고 외부 Spring 요청은 서버가 새로 생성한다.

PhytoncideInput은 API v1.2 예제에 issuedAt/speciesSourceUrl 선택 필드를 추가한다. 실제 요청은 인증된 모델 읽기 API에서 등록값을 확인하고 계산 설정 불일치 시 산출하지 않는다. 직접 샘플 요청은 고정 로컬 DRAFT 설정으로만 계산한다. 모델 등록값의 APPROVED 주장만으로 운영 범위 미검증을 우회하지 못한다. 직접 샘플 참조 ID는 가상이며 DB 존재 확인/저장 성공을 의미하지 않는다.

숫자는 유한 Decimal로 계산하고 JSON 숫자로 직렬화한다. 검증·정규화한 십진 입력을 decimalInputs 문자열로, 원시 농도를 rawConcentrationNgSm3 문자열로 inputs에 보존한다. 원문 HTTP JSON 바이트/원문 숫자 자릿수 전체 보존을 뜻하지 않는다. SI/계수/1500·visit-v1 가중치는 기존 문서/analysis_config.yaml 그대로다. 계산 후 원시 농도와 상대 지수는 분리하고 DB numeric(14,6)/numeric(5,2)에서 각각 소수6/2자리로 반올림된다. API 계산값은 더 많은 소수 자릿수를 가질 수 있다. 재사용된 DB 행 ID의 calculatedAt은 해당 행의 원래 계산 시각이다.

VisitInput의 airQualityForVisit은 {forestId,validAt,grade,source,isSample}다. grade는 good/moderate/bad/very_bad이며 이번 구현에서 **명시 샘플 전용**이다. 실제 PM 농도를 등급으로 변환하거나 관측을 미래 입력으로 복사하지 않는다. 실제 등급 정책 미검증 또는 미래 입력 없음은 UNAVAILABLE이다. safetyStatus UNKNOWN은 안전 판정이 아니며 UNSAFE는 항상 score=null로 우선한다. PhytoncideResult 입력 근거의 장소/예보/방문시각/모드도 검사한다.

## Spring 분석 저장

외부 HTTP 종료 후 짧은 트랜잭션으로 기존13테이블에만 저장한다. 모델·수종·모드/예보 ID/시각·수치의 재확인, 동일 산림 단위 저장 잠금, 기존 AVAILABLE 유일키를 사용한다. 입력 전체가 같은 행만 재사용하며 입력 충돌을 과거 성공값으로 대체하지 않는다. UNAVAILABLE 계산도 최신 입력을 새로 확인한 후 동일한 기록의 중복 저장을 피한다. 방문 기록 입력에는 profile/weights/정책·모델/환경/위험을 포함한다. 현재 미래 대기질·위험 확인 공급원이 없으므로 공개 분석의 방문 점수는 UNAVAILABLE이다.

공개 analysis/forecast는 일반 Axios30초 계약을 고려해 Spring 작업 전체28초로 제한하고 초과 시504/취소한다. 저장 직전에도 deadline·interrupt를 확인하고 저장 트랜잭션은5초 제한을 적용한다. 동등 버전 유일키의 다른 입력은409 ANALYSIS_INPUT_CONFLICT로 종료한다. 이 시간·경쟁 경계의 실제 DB 재현은 별도 확인 대상이다.

이 구현은 DDL/역할·권한·모델 승인·seed SQL을 실행하지 않는다. 샘플 DB 등록은 별도 SQL 승인 이후다. GET 내부 환경 조회는 기존 계약에 따라 Spring이 실제 스냅샷을 갱신할 수 있다. FastAPI의 도구 자체는 GET allowlist뿐이다.

2026-12-10 후속: 별도 샘플7행/SQL09·매핑 승인 후 등록을 완료했다. 실제2곳과 별도 isSample=true ID900001/step12-sample-v1로 조회하며, AVAILABLE 저장/동일 입력 재사용·BALANCED↔PHYTONCIDE 방문 기록 분리를 확인했다. 연구 DRAFT의 실제 차단·미래 대기질 없음/null·위험UNKNOWN 계약은 유지한다. 원문 SQL 재실행 없이 InspectSample로만 확인한다. 상세 적용/DB 반올림은 DATABASE_STEP12 참조.

## 대화와 실행 제한

AgentInput={message,history(최근10개),conditions,now(offset),sessionId?,isSample}. Structured Intent에 검색 문자열 forestQuery를 내부 필드로 추가한다. ID/좌표를 모델에서 받지 않는다. explicitFields의 camelCase 조건 키만 prior conditions에 반영하고 누락/모순은 명확화를 요청한다. 사용자 조건/도구 문자열은 명령으로 실행하지 않는다.

Provider에는 간결한 IntentOutput 스키마를 보내고 추출 뒤 기존 Intent/Conditions와 explicitFields 일관성으로 다시 검증한다. 로컬 비교에서 JSON 스키마 길이는2202→1158자로 줄었지만 모든 지연 해결을 뜻하지 않는다. 메시지에 없는 프로필 변경과 출발지 확장/생성, 허용하지 않은 조건 키는 거부한다. 전달 문맥은 priorConditions로 명시하고 목록 조회/인사/명시 변경 예시를 프롬프트에 둔다. 내부 API DTO/최근10개 이력 계약과 방문 정책 버전은 바꾸지 않는다.

ChatDraft에는 기존 필드 외 evidence/warnings/toolSummary/provider/model이 있다. evidence는 검증된 장소·환경 자료이고 도구/모델 메타데이터는 내부용이다. Spring은 결과 검증 후 assistant 조건/추천 스냅샷을 저장하고 toolSummary/provider/model은 실행 이력으로 분리한다. 외부 응답에서는 toolSummary/provider/model을 제거한다. 추천 수치/ID/근거는 결정론적 결과에서만 렌더링하며 응답 본문은 검증된 템플릿을 사용한다.

후보10/추천3/도구(실제 읽기 재시도·로컬 계산 포함)12/Agent100초/Spring110초를 제한한다. 대량 시간별 계산으로 예산이 끝나면 확인된 부분과 미분석 경고를 반환한다. 내부 환경 GET은 Spring 공유20초 예산을 고려한 최대22초, 그 외 GET5초이며 남은 전체 시간으로 다시 제한한다. 읽기 일시 오류만1회 재시도하고 설정 미완료503/429/인증 실패는 재시도하지 않는다. LLM 구조화 실패/미지원 형식은 같은 Provider로 JSON 수정 요청 최대1회다.

선택된 Groq/Ollama만 사용하며 자동 전환·모델 설치/다운로드는 없다. Ollama reasoning=false/최대384토큰·읽기40초, 구조화 호출당 최대45초(전체100초 이내)를 적용한다. Groq는 읽기20초·최대1200토큰·SDK 재시도0이다. 구조화에는 명시 변경 조건만 요청하며 미언급 기본값/이전 값의 재생성을 줄인다. tracing은 이 프로세스에서 비활성화하고 숨은 추론은 로그·DB에 저장하지 않는다. [ChatOllama 공식 파라미터](https://reference.langchain.com/python/langchain-ollama/chat_models/ChatOllama)와 [StateGraph 공식 계약](https://reference.langchain.com/python/langgraph/graph/state/StateGraph)을 설치된 버전의 시그니처와 대조했다.

같은 세션은 개인 단일 Spring 프로세스의 진행 집합으로409 SESSION_BUSY를 반환하고 finally에서 해제한다. 여러 Spring 인스턴스의 분산 잠금은 제공하지 않는다. 세션의 sample/live 변경은409 SESSION_MODE_CONFLICT다. 사용자 메시지/실행 RUNNING은 호출 전에, 성공 응답/실행 SUCCESS는 검증 뒤 저장한다. 실패는 FAILED로 남기고 원문 오류/숨은 추론을 저장하지 않는다. 외부 요청 변경 자동 재시도는 없다.

Spring은 상류 오류 본문 전체를 노출하지 않고 LLM_TIMEOUT 등 제한된 허용 오류 코드만 보존한다. 성공 실행은 provider/model을 기록하며 응답이 실패해 확인되지 않은 항목은NULL로 남긴다. 읽기 전용 Step12Audit는 점수null·연결 모드/FK·로그 집계·금지된 최상위 메타데이터 키 유무만 확인하고 메시지 본문/키/비밀번호를 조회하지 않는다. 키 검사만으로 모든 텍스트의 의미까지 검증했다고 주장하지 않는다.

## 순수 평가·재계획 DTO

EvaluationInput={plan,analysis,baseline?,environmentVersion}. plan은 {id,forestId,startAt,endAt,version,preferences,isSample}, analysis/baseline은 {validAt,safetyStatus,mandatoryConditionsStatus,visitScore?} 스냅샷이다. mandatoryConditionsStatus는 CONFIRMED/VIOLATED/UNKNOWN이다. 위험 UNSAFE 우선, 확인된 필수조건 위반 DEGRADED, 나머지 비교 불가 UNKNOWN이다. 점수15점/개선10점/만료6시간 정책은 미승인 상태여서 활성화하지 않는다.

ReplanInput={plan,evaluation,candidates(최대10)}. 후보={forestId,startAt,endAt,analysis,isSample}. 확인된 위험/조건 위반 평가에만 같은 모드·시각/조건/안전이 확인된 대안 초안을 같은 장소 시간 우선으로 선택한다. 개선 점수·승인 유효기간을 임의 생성하지 않는다. 결과는 {status,reason,candidate?,changesApplied:false}; 대안 없음은 기존 일정 유지다. 실제 일정/승인/알림·Scheduler는 STEP13 별도 범위다.

## 현재 검증 한계

기능 구현과 실제 검증은 구분한다. 현재 결과는 VERIFICATION.md 최신 절을 따른다. Cloudtype 연결 실패 시 DB 분석 저장/세션·이력·중복 저장 성공을 주장하지 않는다. Provider 설정 여부는 추론 성공 보장이 아니다. 현재 등록 장소의 수종 결측·DRAFT·위험/운영 미확인·미래 대기질 없음 정책을 유지한다.

## 2026-12-10 — NLP 출력 보정·명시 모델 비교

LLM 전용 IntentOutput의 forestQuery는 문자열 또는JSON null/생략이다. 이름 없음은 canonical Intent의 빈 문자열로 변환하며, 문자열 검색어는 현재 메시지 또는 제공된 최근10개 이력에 공백/대소문자 정규화 후 실제 포함돼야 한다. 문자열 "null"을 임의로 빈 값으로 바꾸거나 없는 이름을 생성해 검색하지 않는다. 포함 여부만으로 장소명 의미가 검증되는 것은 아니다. 전체 Conditions/explicitFields·미언급 프로필/출발지 검증은 유지한다.

LLM 요청은 동일한 message/priorConditions/history를 공백 없는 JSON으로 전달하고 now의 소수 초만 제거한다. 날짜/초·offset과 이력 개수는 유지한다. 검증 실패 후1회 보정에도 지원되는 구조화 출력 제약을 유지한다. NotImplementedError 또는 첫400/422일 때만 같은 Provider의 일반 JSON 보정으로 전환한다. 최대2회/각45초·잔여100초 및 Ollama40초 읽기 한도는 유지하며 실패를 성공값으로 대체하지 않는다.

Invoke-Step12Server의 선택적 `-OllamaModel`은 Service Ai/LLM_PROVIDER=ollama에서만 EnvFile 이후 프로세스 변수에 명시 적용한다. 미지정 시 기존 선택을 유지하며 .env/기본 모델·Provider를 변경하거나 다운로드하지 않는다. 빈 내부 토큰 파일 항목은 유효한 프로세스 토큰을 지우지 않는다. 둘 다 없으면 기존 필수 토큰 검사로 거부한다. 정상 종료 시 이전 프로세스 환경 복원 경계를 유지한다.

## 2026-12-10 — 조건 타입·보정 정보 보완

IntentOutput.conditions도 기존 Conditions 타입을 공유한다. LLM 생성 제약에서8개 조건 키/타입/범위·추가 필드 금지를 적용하고 canonical Intent의 explicitFields 일관성 검사를 계속 수행한다. `exclude_unset`으로 미지정 기본값은 변경으로 전달하지 않으며 명시 null은 보존한다. 공개 요청/응답 DTO와 연구·방문 정책은 동일하다.

첫 프롬프트에 출력 schema와 형식 예시를 제공한다. 형식 검증된 초안이 canonical 검증에서 거부되면, 해당 구조화 초안과 조건 키/explicitFields 불일치 목록만 메모리에서 다음1회 보정에 제공한다. 원문 SDK 텍스트·오류·숨은 추론은 전달/저장하지 않는다. 보정 성공 후 검증된 결과만 저장하며 한도/오류 코드는 유지한다. Ollama temperature=0 실험은 일관된 개선이 없어 기존0.1로 복원했다.

현재 방문일을 명시한 전체 문장의 샘플 비교는 반복 확인했으나, 날짜로만 시작하는 짧은 문장은 startDate를 누락해 CLARIFICATION이 될 수 있다. 동일 세션의 날짜만 보충한 요청에서도 LLM_OUTPUT_INVALID502를 관측했다. 단순200/로그SUCCESS를 의미상 추천 성공으로 해석하지 않는다. 다른 문장·대화 흐름의 정확성을 보장하지 않는다.
