# E3 노적봉공원 실제 조회·저장 결과

2026-12-16 KST · [승인 카드](PERSONAL_DEMO_SELECTED_LIVE_PLAN.md) 범위 완료 · [정제 기록](personal_demo_selected_live_verification.json)

## 결과

E2 장소 선택 화면에서 노적봉공원을 골라 **실제 Groq 조회1회**를 전송했다. SEARCH_FOREST/ANSWERED·실제ID2 노적봉공원 근거1건을 확인했고 추천은0건이었다. 대화67·사용자 메시지130/답변131을 Spring API로 다시 읽고, 별도 readOnly/REPEATABLE_READ SQL에서 SUCCESS/groq/qwen/qwen3.8-27b·isSample=false·사용자1/답변1/실행로그1을 확인했다. 이는 로컬 주입 결과가 아니다.

|항목|실제 확인|
|---|---|
|기동|기존 정식 실행기를1회 실행. 시작10:24:49.719141 KST, FastAPI18083/Spring18081/Vite5173|
|사전 대상|지정DB의 실제3곳·ID2/노적봉공원/isSample=false 읽기 확인 후 전송|
|내부 인증|Spring/FastAPI 각각 토큰 누락401·오류401·공통토큰의 없는 경로404, 총6건|
|입력|실제 모드·노적봉공원 선택·정확한 준비 문장을 버튼으로1회 전송. 워밍업/추가 요청 없음|
|요청ID|ef337ca9-d721-421a-9983-e3ef28ca9947|
|응답/이력|대화67·메시지130/131, SEARCH_FOREST/ANSWERED·실제ID2 근거·운영/안전 미확인·추천0|
|독립 저장|요청ID 한정 SQL READ_VERIFIED, SUCCESS·groq/qwen/qwen3.8-27b·실제모드·사용자1/답변1/실행로그1. 읽기 트랜잭션 종료|
|전송 제한|화면의 장소 선택/전송 disabled 확인. 두 번째 실제 전송은 시도하지 않음|
|모니터링|시작/종료 enabled/executionAllowed/timerRegistered=false·trial DISABLED, cycle/HTTP/행예약0|
|정리|입력 EOF로 VERIFIED/exit0. 소유3트리·Job핸들/포트 모두 해제·로그 읽기 스레드 종료·브라우저1탭 닫음|
|보호|.env/.editorconfig/사용자 .gitignore/Wrapper·analysis_config/개인·읽기 실행기/기존12/16 관측claim8파일 해시 불변. 부모 환경 불변·키/내부토큰 로그검출false. 새 개인 시연chat.claim 보존|

## 유지 범위와 한계

제품 소스/프롬프트·Provider 기본값·환경/계정·연구 모델/가중치·DB 스키마/일정 정책을 변경하지 않았다. 기존 .env를 명시 로딩하고 개발 SSLdisable 예외·JPAvalidate/sql-init never를 유지했다. Groq 설정은 FastAPI에만, DB는 Spring에만 전달했다. 공급원 자격정보는 미전달이며 이번 SEARCH_FOREST는 등록 목록 읽기 근거로 종료했다. 공급원 HTTP 총횟수를 별도 계측한 결과는 아니다.

새 수집/계산·일정 생성/취소·모니터링 활성화/관측·추가 AI/샘플을 요청하지 않았다. 전체 테이블/기존ID12 행의 전후 지문 감사는 이번 실행하지 않았다. 이번 독립 SQL은 새 요청의 대화/로그에 한정되며 전체 DB 불변을 증명하는 검사는 아니다. 실제 논리 채팅1회와 Groq/내부 도구 물리 횟수 계측을 구분한다. 계정 쿼터/과금 사용량·일반 자연어/후속 대화·광교산 문장 실제 해석·지도/공급원 가용성·상시 운영은 미확인이다.

연구DRAFT/실제UNAVAILABLE·미래 대기질 없는 종합null·안전UNKNOWN은 유지한다. 장소 조회 성공은 실제 방문 추천/안전·연구 운영 승인이나 전체3곳의 모든 AI 동작 검증을 뜻하지 않는다. 빌드/의존성/자동테스트/스타일 검사/CI/CD는 이번 실행하지 않았다.

## 저장·인계

실행/독립 SQL 도구와 원시 보고서는 .runtime에만 두고 커밋/백업에서 제외한다. 비밀값 없이 필요한 증거만 정제 기록에 옮겼다. 이번 산출물은 문서뿐이며 PROGRESS/VERIFICATION·실행/시연·현재 상태에 확인 범위를 반영한다. GitHub main 일반 push/원격 대조·비밀값 제외 로컬 소스 ZIP/manifest에 커밋ID를 남기고 Drive 업로드/기관 자료요청은 보류한다. 검증 서버는 종료했으므로 URL만으로 접속할 수 없다. 새 추론/관측을 자동 진행하지 않는다.
