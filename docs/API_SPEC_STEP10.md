# STEP 10 개발용 상태 조회 보완

2026-12-09 | 사용자 승인된 초기화 계약 | 원본 API_SPEC v1.2 보존

|호출|응답/책임|
|---|---|
|GET Spring /api/health|200 {status:"UP",databaseStatus:"NOT_CONNECTED" 또는 "NOT_CHECKED"}. bootstrap은 NOT_CONNECTED. 실제 DB 준비 상태 검사가 아님|
|GET Spring /api/health/ai|Controller → Service → RestClient → FastAPI /health. 성공 200 {status:"UP",providerConfigured:boolean}|
|GET FastAPI /health|기존 v1.2 계약. 선택한 Provider의 필수 설정 존재 여부만 확인. 추론/DB/외부 API 호출 없음|

Spring은 UUID X-Request-Id를 생성해 응답 헤더와 FastAPI 요청에 전달한다. FastAPI는 유효 UUID를 유지하고 없거나 잘못된 UUID는 새로 생성한다. 상류 연결/응답 오류는 502 {code:"AI_SERVER_UNAVAILABLE",message,requestId,details:null}. 연결·읽기 제한은 각각 5초이며 health는 재시도하지 않는다.

양쪽 /internal 및 /internal/**는 X-Internal-Token을 상수 시간 비교한다. 누락/오류는 401 {code:"UNAUTHORIZED",message,requestId,details:null}. 토큰은 환경변수로 주입하고 없거나 빈 값이면 기동 실패. 내부 비즈니스 endpoint는 아직 없어 정상 토큰으로 없는 경로를 요청하면 404이다. 프론트에 토큰을 전달하지 않는다.

React / → useHealth → healthApi → 공통 apiClient → /api 프록시 → Spring. 두 조회의 성공/실패를 독립 표시하며 취소·교체된 요청의 늦은 결과는 무시한다. Axios timeout=30초. Agent용 120초와 기능별 API는 해당 단계에서 구현한다.

Spring은 bootstrap 또는 db 프로필 중 정확히 하나를 요구한다. bootstrap만 DataSource/JPA 자동 구성을 제외한다. db는 JPA validate 및 명시적 PostgreSQL 환경변수 사용, SQL 자동 실행 없음. STEP 10에서 DB에 접속하지 않았다. 이 상태 조회는 로컬 개발용이며 사용자 인증을 대체하지 않는다.
