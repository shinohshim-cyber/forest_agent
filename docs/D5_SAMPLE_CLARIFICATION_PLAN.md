# D5-A — 샘플 AI 명확화 안내·조건 처리 수동 확인 계획

후속 상태: 사용자 승인으로 [D5-A 구현·수동 확인](D5_SAMPLE_CLARIFICATION_RESULT.md)을 완료했다. 아래 PLAN_ONLY/구현 승인 요청은 계획 작성 시점 이력이며 실제 추론/DB 쓰기 D5-B는 여전히 별도 승인 전이다.

2026-12-15 KST · PLAN_ONLY · 코드/DB/LLM 실행 없음

main `4a0a863`의 규칙·현재 상태와 [원래3곳 계획](THREE_FOREST_DEVELOPMENT_PLAN.md)의 미완료 AI 항목을 대조했다. 원래 계획의 “D4 샘플 AI 안정성”은 후속 종료 보완 D4와 이름이 겹치므로 이 후속 범위를 **D5**로 구분한다. [읽기 시연 D4](D4_READONLY_SHUTDOWN_RESULT.md)는 완료됐고 다시 구현하지 않는다.

## 확인한 문제와 목표

`ai-server/app/agents/nodes/chat_nodes.py`의 clarification은 누락 필드 이름을 그대로 answer에 합친다. 따라서 방문일이 없으면 안내에 startDate 등이 노출될 수 있다. Frontend PlannerView는 일부 필드를 한국어로 표시하지만 모르는 키는 원문으로 표시한다. 이는 정적으로 확인한 코드 동작이며 현재 실제 LLM으로 재현한 결과는 아니다.

**D5-A 목표:** 기존 명확화 상태/조건 검증을 유지하면서 사용자가 확인해야 할 조건을 한국어로 설명한다. 예: startDate → “방문일”, departureAreaAndTransportType → “출발지와 교통수단”, 날짜 역전/초과 → “72시간 이내의 올바른 날짜 범위”. 인식하지 못한 필드는 “추가 조건을 확인해주세요”처럼 처리하고 모델이 보낸 임의 키를 안내문에 그대로 합치지 않는다. API의 missingFields 키/상태·수치/추천·조건 병합 규칙은 변경하지 않는다. 날짜를 추측해 채우거나 오류를 성공으로 바꾸지 않는다.

## 정책 충돌·미확정 사항

|항목|처리|
|---|---|
|샘플 후속 대화|usePlannerController는 샘플에서 sessionId를 보내지 않고 매번 새 추천을 요청한다. [확정 시연 정책](STEP12_DEMO_SCOPE_REVIEW.md)의 새 대화/완전한 방문일 입력을 유지한다. UI를 다회 대화로 바꾸지 않는다|
|조건 병합|명시한 키만 덮어쓰기, 미언급 유지, 명시 취소null, false/0과 결측 구분은 기존 스키마 허용 범위에서 수동 확인한다. Intent/Pydantic 계약을 완화하지 않는다|
|모델|실제 추론은 D5-A 제외. 향후 선택은 기존 Ollama gemma4:e2b 명시 정책이며 .env/Provider 자동 전환·다운로드 없음|
|DB 쓰기|Spring AgentService는 LLM 호출 전에 세션/사용자 메시지/실행 로그를 저장할 수 있다. 오류 요청도 읽기 전용이 아니다. D5-A에서 실제 /ai/chat·/recommend를 호출하지 않는다|
|재시도|클라이언트 자동 재전송 금지와 nlp_service의 기존 제한된 구조화 보정은 구분한다. 재시도/시간/Tool 상한을 변경하지 않는다|
|품질 범위|직접 만든 구조화 입력/응답의 확인은 실제 모델의 한국어 이해 정확도·콜드스타트 성공 증거가 아니다|

## 구현 승인 요청 범위

1. clarification의 누락 조건 안내를 결정론적 한국어 문구로 정리한다. 이미 검증된 Conditions/Intent·missingFields와 CLARIFICATION 라우팅은 유지한다. 중복 안내는 읽기 쉽게 정리하되 기계용 필드 목록은 보존한다.
2. PlannerView의 누락 조건 표시를 같은 의미로 보완하고 알 수 없는 키는 일반 안내로 표시한다. 실제/샘플 모드·요청 전송/세션·추천/일정 버튼 정책은 그대로 유지한다.
3. DB·실제 LLM·Spring REST 없는 일회성 수동 실행으로 조건 병합/검증·명확화 분기를 확인한다. 확정 결함이 추가로 발견돼 API/검증 정책 변경이 필요하면 그 변경은 별도 검토한다. 이번 범위를 일반 자연어 파서 재작성으로 확대하지 않는다.
4. 기존 Frontend build, Python 구문/import와 임시 로컬 응답 경계에서 안내 UI를 확인한다. 응답은 명시된 수동 fixture이며 실제 추천/관측으로 주장하지 않는다. 네트워크 공급원·DB·모델로 전달하지 않고 검증용 서버/탭은 정리한다.

## 변경 예정 파일·개발 환경

|파일|제안 변경|
|---|---|
|ai-server/app/agents/nodes/chat_nodes.py|clarification 표시 문구/기존 필드→한국어 매핑. 조건 추출·수집·계산 로직 보존|
|frontend/src/views/PlannerView.tsx|누락 조건 한국어 이름 보완·미지 키 일반 안내|
|docs/D5_SAMPLE_CLARIFICATION_RESULT.md, d5_sample_clarification_verification.json 신규|실제 수동 결과·주입 사실·미확인 범위|
|README.md, PLAN.md, NEXT_WORK_PLAN.md, RELEASE_STATUS.md, PROGRESS.md, VERIFICATION.md|현재 단계·결과/후속 범위 갱신|

기존 Python 가상환경/Pydantic/LangGraph·Node/TypeScript/Vite 의존성만 사용한다. 설치/신규 라이브러리·Java 빌드·.env 로딩·DB 계정/SSL·D4 실행기/해시·연구/가중치·스키마는 변경하지 않는다. .editorconfig와 사용자 .gitignore/Wrapper/bin 변경을 보존한다. 수동 확인용 파일은 .runtime에만 두고 자동 테스트/스타일 검사/CI를 추가하지 않는다.

## 수동 확인 기준

|사례|기대 결과·근거 제한|
|---|---|
|방문일 없음|기존 startDate 누락/CLARIFICATION, answer/UI는 방문일 안내. 예보/계산 도구 실행 없음|
|날짜 역전·72시간 초과·과거|기존 검증 결과를 유지하고 한국어 안내. 임의 날짜 보정 없음|
|이동 제한만 지정|출발지/교통수단 확인 안내, 임의 출발지/시간 생성 없음|
|조건 일부 변경·미언급·명시 취소|입력 fixture와 기존 schema가 허용하는 값에서 정확한 병합/null/false 보존 확인. 실제 모델 추출 성공으로 주장하지 않음|
|중복/미지 누락 키|읽을 수 있는 안내, 임의 키 원문을 answer/UI에 그대로 표시하지 않음. missingFields API 키는 보존|
|명확화 UI|임시 로컬 CLARIFICATION 응답에서 질문·조건 목록, 실제/샘플 구분과 점수 미생성 확인. 실제 AI 전송 없음|
|형식 오류/시간 초과|기존 정제 오류 경계를 수동 fixture로 대조하며 성공으로 바꾸지 않음. 실제 모델 장애/콜드스타트 확인 아님|

단순 Node/함수 입력을 사용하고 실제 /ai API를 연결하지 않는다. 환경변수는 필요한 경우 검증용 비밀이 아닌 임시 내부 토큰만 자식 프로세스에 주입하며 부모 환경/파일은 바꾸지 않는다. 결과는 실제 실행한 사례만 기록한다.

## 별도 승인이 필요한 D5-B

실제 한국어 모델 재현은 D5-A 결과 후 **최대 새 샘플2세션/논리 요청4건**의 별도 카드로 제안할 수 있다. 해당 카드는 명시 모델/입력·현재 기준 시각·실제 대화/로그/분석 저장 영향·실패 시 잔존 행·상한/중단/정리·신규 행 보존 여부를 확정해야 한다. 논리4요청을 물리 모델 호출4회로 계산하지 않는다. 구조화 보정/도구 호출 경로를 별도로 산정한다. 샘플 UI의 다회 대화 정책 변경도 별도 승인 대상이며 자동 포함하지 않는다.

지금은 실제 추론·DB 읽기/쓰기·서버/브라우저·공급원 조회를 실행하지 않았다. 원본 설계/샘플 새 대화·DRAFT 실제UNAVAILABLE/종합null/안전UNKNOWN·자동 모니터링 비활성·자료요청/Drive 보류를 유지한다.

**승인 카드:** 위 D5-A의 명확화 한국어 안내 2파일 보완·DB/실제 LLM 없는 조건 처리 수동 확인·Frontend build/주입 UI 확인을 진행한다. 실제 AI 호출·대화 저장·샘플 다회 대화 전환은 제외한다. [AGENTS.md](../AGENTS.md)의 단계별 승인 규칙에 따라 이 구체 범위 승인 후 구현한다.
