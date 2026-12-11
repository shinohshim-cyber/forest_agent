# C3 R0 준비 확인 결과 — DB 읽기·공급원 쿼터

확인일: 2026-12-11 KST. 시작 커밋: `3402110f86db68cecceaae2bd81d10d36d17e9b8`.

사용자는 R0 DB 읽기 진단·쿼터/저장량 확인·실제 일정 저장 정책 검토를 승인한 뒤, **“저장량 산정과정책 검토는 하지 않아도됩니다.”**로 범위를 줄였다. 최종 범위는 DB 읽기 진단과 공급원 쿼터 확인이다. 저장량 산정·정책 검토는 중단했고 정책을 변경하지 않았다. 자동 모니터링은 비활성 상태다.

## DB 읽기 진단

|시각(KST)|수행|실제 결과|
|---|---|---|
|16:05:02.817|기존 Step12Audit, 샌드박스 실행|STOPPED/READ_INSPECTION_FAILED·SQLState08001·mutationsAttempted=false|
|16:05:15.891|승인된 네트워크 접근으로 기존 감사 재실행|INSPECTED_READ_ONLY·대상 forest_agent·read_only=on|
|16:05:28.798|기존 MonitoringPreflight 1회, limit20|INSPECTED_READ_ONLY·readOnly=on/REPEATABLE_READ·PREPARED_ONLY|

명시한 .env의 DB 허용 변수만 기존 실행기로 주입하고 승인된 개발 SSL disable 예외를 사용했다. 접속 대상은 svc.sel3.cloudtype.app:31579/forest_agent다. 신규 계정/비밀번호·.env·SSL 기본값을 바꾸지 않았다.

진단의 전체 일정11건은 모두 샘플 제외이고 실제 적격0·반환0·hasMore=false/nextCursor=null이다. monitoringEnabled/automaticExecutionAllowed/mutationsAttempted/externalCallsAttempted는 모두 false다. sourceReadiness는 NOT_CHECKED이며 공급원 키/응답의 현재 정상 여부를 확인한 진단이 아니다.

성공한 감사에서 샘플 일정11건은 모두 CANCELLED이고 visitScoreId/lastEvaluatedAt는 null이다. 평가 요약 이상0, 일정 참조/샘플 기준점·평가시각/지원하지 않는 선호/활성 중복/비활성 일정의 PENDING 검사 각각0, 금지 메타데이터/RUNNING 로그0을 확인했다. 내용 원문/비밀값은 기록하지 않는다.

추가 저장량 SELECT 진단은 실행 요청이 거절되어 **실행되지 않았다**. 임시 Java 파일 컴파일만 했으며 제품 소스/의존성은 바꾸지 않았다. 이후 사용자가 저장량 산정·정책 검토를 제외했다. 마무리 읽기 감사도 실행 요청이 거절되어 **실행되지 않았다**. 두 요청은 재시도하거나 다른 경로로 우회하지 않았다. 따라서 이번 전후 DB 불변은 미확인이며 성공을 주장하지 않는다. 실제 실행한 도구는 SELECT 후 rollback하는 읽기 전용 경로이고 앱 서버/타이머를 만들지 않았다.

## 공급원 쿼터 확인

|대상|이번 확인 근거|계정별 쿼터 결과|
|---|---|---|
|[기상청 단기예보 15084084](https://www.data.go.kr/data/15084084/openapi.do)|공식 공개 페이지의 단기예보 기능·pageNo/numOfRows/totalCount와 서비스 주소 확인|일일 승인 한도·오늘 사용량·잔여량·이용 종료일 미확인|
|[에어코리아 대기오염정보 15073861](https://www.data.go.kr/data/15073861/openapi.do)|공식 공개 페이지의 측정소별 실시간 측정정보와 ArpltnInforInqireSvc 확인|일일 승인 한도·오늘 사용량·잔여량·이용 종료일 미확인|

공식 공개 페이지와 해당 페이지의 recommendDataYn=Y 응답을 열람했다. 이번 도구가 반환한 공개 명세에는 계정별 한도/당일 사용량/종료일 수치가 없었다. 공개 검색에서도 해당 두 서비스의 현재 계정별 수치를 검증할 근거를 확보하지 못했다. 다른 서비스의 일반적인 10,000건 수치를 이 계정에 적용하지 않는다. 로그인한 활용신청 상세는 열람하지 않았고 키를 사용한 쿼터 조회/공급원 실호출도 하지 않았다.

사용자는 호출량이 많지 않을 것이라고 답했다. 이는 정량적인 남은 쿼터나 이용 기간의 확인이 아니므로 **쿼터 충분/실행 가능으로 판정하지 않는다**. 별도 포털 수치가 확보되면 승인 한도에서 같은 키의 다른 앱/수동 사용량과 시험 예정량을 함께 반영해야 한다. 이번 문서에서 한도나 주기 값을 확정하지 않는다.

## 현재 상태와 후속 경계

- DB 연결·읽기 전용 대상 진단은 확인됐다. 실제 적격 대상은 현재0이며 실제 관측 성공 검증은 없다.
- 공급원 계정별 쿼터 확인은 미완료다. 저장량 산정·실제 일정 저장 정책 검토는 사용자 요청으로 이번 범위에서 제외했다. 이를 충족/승인으로 간주하지 않는다.
- PlanMonitoringConfig의 활성/제안생성 true·주기 지정 거부와 MonitoringExecutionGate의 항상 거부 코드를 유지했다. 자동cycle/관측 INSERT·실제 일정 생성·LLM·외부 공급원 API 호출은0이다.
- R1 소스 구현·R2 활성화/실제 시험·R3 지속 운영은 승인되지 않았다. [기존 릴리스 검토안](STEP13_C3_ACTIVATION_REVIEW.md)의 실행 전 요구사항은 해제하지 않는다. 다음 단계는 자동 진행하지 않는다.

정제된 실행 증거는 [R0 확인 JSON](step13_c3_r0_verification.json)에 기록한다. 문서 diff/공백·비밀값/LF·보호 지문을 확인하고 승인 문서만 로컬 커밋·비밀값 제외 소스 ZIP/manifest로 보관한다. 기존 거절에 따라 GitHub push/Google Drive 업로드는 재시도하지 않는다.
