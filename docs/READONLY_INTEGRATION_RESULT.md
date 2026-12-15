# Spring·DB 기동 복구와 현재3곳 읽기 통합 마감

2026-12-15 KST | **READONLY_INTEGRATION_VERIFIED / 자동 모니터링 비활성**

사용자가 중단된 Spring/DB 진단 재시도와 통합 확인을 명시 승인했다. 시작 main은 `2eae012`이고 기존 사용자 .gitignore 변경을 보존했다. 과거 진단 재실행 거절은 이번 명시 승인 범위에서 해소됐으며 실제 환경 수집·새 분석/대화/일정 저장·LLM 추론·자동 활성화는 수행하지 않았다.

## 기동 문제와 조치

현재 .env의 지정 forest_agent DB 계정으로 Spring db 프로필/JPA validate가 정상 기동했다. D1의 BeanCreationException은 이번에 재현되지 않았고 당시 근본 예외가 확보되지 않아 비밀번호·SSL·네트워크·코드 중 무엇이 원인이었는지 확정할 수 없다. 원인을 찾았거나 DB 자체를 수정했다고 주장하지 않는다. 초기 진단의 임시 Vite 설정 파일 누락은 정상 Spring 기동 후 발생한 별도 실행 준비 문제였고 제품 장애가 아니다.

문서 속 조합을 매번 재구성하지 않도록 [공통 읽기 실행기](../scripts/run_readonly_demo.py)를 추가했다. 명시 .env 경로의 DB 항목만 Spring에 전달하고 공급원 키/신선도 정책은 제외한다. FastAPI는 기존 Provider/모델 설정만 사용하며 추론하지 않는다. 임시 공통 내부 토큰은 두 자식의 메모리 환경에서만 공유한다. 고정 loopback 포트18081/18083/5173·60초 준비 상한·내부 인증·실제 분석 UNAVAILABLE 전제·시작/종료 모니터링 비활성 확인·Enter/지정 시간 종료와 소유 프로세스 정리를 한 명령으로 제공한다.

[읽기 Vite 경계](../frontend/vite.readonly.config.ts)는 GET health/AI health·목록/raw 상세·모니터링 상태와 실제ID1~3의 제한된 forecast/analysis만 전달한다. 후자의 실제 응답은 수집 정책 미설정/매핑 미준비로 외부 조회/저장 전에 UNAVAILABLE이어야 실행을 계속한다. 나머지 API·샘플 분석·모든 쓰기는403으로 차단한다. 이 설정은 전용 실행기 진입 표식 없이 기동되지 않는다. Backend 직접 포트는 개인 loopback용이므로 경계를 우회해 요청하지 않는다. 공개 서비스용 인증/인가 장치라는 뜻은 아니다.

기존 일반/오프라인 Vite 설정과 매핑/연구 정책은 유지한다. tsconfig에는 두 시연 설정도 추가해 타입 검사를 수행했다. 새 의존성·자동 테스트·스타일 검사·CI는 없다.

## 실제 확인

주입 응답 없이 실제 Spring·FastAPI·DB와 카카오 SDK로 확인했다. [정제 결과](readonly_integration_verification.json)에 HTTP·최종 세션·미확인을 기록했다.

|항목|실제 결과|
|---|---|
|세 서버 기동/종료|공통 실행기로 Enter 세션·최종1초 지정 시간 세션 모두 VERIFIED. 세 프로세스 종료·세 포트 반환true|
|DB 읽기|실제 목록200/총3·광교산/노적봉/칠보, 샘플200/총1. ID1/2/3 raw 상세200|
|모드 분리|실제900001·샘플3 상세는 각각404|
|분석 한계|실제1/2는 FRESHNESS_POLICY_NOT_CONFIGURED, 실제3은 WEATHER_MAPPING_MISSING으로200 UNAVAILABLE. 실제 점수/안전확인 생성 없음|
|내부 인증|Spring/FastAPI 각각 무토큰401·오토큰401·공유토큰의 미존재 경로404, 총6건 일치|
|상태 연결|Spring health200, Spring→FastAPI health200. 화면의 서비스 서버/분석 서버 모두 연결됨. health만으로 DB를 확정하지 않고 실제 목록/상세 조회로 별도 확인|
|화면|실제3곳 목록·지도 타일/마커3개, 비교3카드의 이름/주소/출처·한국어 결측·안전 미확인, 칠보 상세의 주소/수종 미확인 유지|
|차단 경계|브라우저 주소의 일정/AI POST·샘플 forecast는403 READONLY_DEMO_BLOCKED. Backend 쓰기 호출 아님|
|모니터링|시작/종료 enabled/executionAllowed/timerRegistered=false, trial DISABLED·cycle/HTTP/각 예약행0|
|종료/보존|수동 탭 닫음·부모환경/보호파일 불변·자식 로그 토큰 검출 없음. 기존 Ollama/IDE를 종료하지 않음|
|빌드|새 읽기 설정을 검사 대상에 넣은 뒤 plugins optional 타입 오류를 수정하고 최종 TypeScript/Vite build 통과|

CLI 미리보기는 NOT_STARTED이며 DB/서비스를 시작하지 않는다. 이전 오프라인 실행기와 달리 이 경로는 실제 DB 읽기/지도 표시를 포함한다. 공급원 REST·스냅샷/분석 저장·새 LLM 추론·일정/제안/알림 변경은 제외했다. 전체 DB 불변 감사나 새로운 AI 추천 성공으로 확대하지 않는다.

## 마감 범위

이번 목표인 **현재3곳의 읽기 시연 기동·실제 DB 조회·화면·비활성·종료 확인은 마쳤다.** 전체 PRD·실제 연구 모델 운영·미래 대기질/안전·새 샘플AI 정확성 검증 완료는 아니다. 칠보 환경 매핑 후보는 아직 문서 단계이고 D3-B/실제 수집을 이번 복구에 섞지 않았다. 추가 자료요청/자동 모니터링·R2·ID12 변경은 계속 보류한다. 다음 단계를 자동 실행하지 않는다.

실행 명령/현재 시연 동선은 [실행 안내](DEMO_RUNBOOK.md)·[대본](DEMO_SCRIPT.md)을 따른다. 승인 범위만 커밋·기존 GitHub main 일반 push/원격 일치를 확인하고 사용자 .gitignore는 제외한다. 비밀값 제외 로컬 소스 ZIP/manifest에 커밋 ID를 기록하며 Google Drive 업로드는 기존 보류를 유지한다.
