# C3-A 비활성 준비·읽기 진단 수동 절차

현재 승인 범위는 C3-A뿐이다. 타이머/자동 평가·외부 수집·DB 쓰기는 연결하지 않는다. 실제 실행 결과는 VERIFICATION/step13_c3a_verification.json을 따른다.

## 실행

프로젝트 루트 PowerShell에서 기존 Java21/빌드 JAR를 사용한다. Spring 서버·FastAPI·외부 API 키/내부 토큰은 진단에 필요 없다. .env는 자동으로 읽지 않는다.

```powershell
./scripts/Invoke-MonitoringPreflight.ps1 -EnvFile .env -SslMode disable
```

disable은 사용자가 승인한 지정 forest_agent 개발 예외만 사용한다. 계정/비밀번호·.env/OS 영구 환경은 바꾸지 않는다. 실행기는 DB 변수만 임시 주입하고 원래 없던 변수는 종료 시 제거한다. 결과는 .runtime/monitoring-preflight.json에 저장하며 비밀값/선호 원문은 출력하지 않는다.

기본 Limit20, 허용1~100은 읽기 진단 상한이며 자동 실행 배치 승인이 아니다. 추가 페이지가 실제 존재하면 반환된 nextCursor의 startAt/id를 `-AfterStartAt 'offset 포함 시각' -AfterId '양수ID문자열'`로 함께 지정한다. 각 실행은 새 DB 스냅샷/선정시각이므로 서로 다른 실행 간 고정 스냅샷이나 영구 공정성을 보장하지 않는다. DB 없는 잘못된 입력 검증은 Java CLI 단계에서 수행할 수 있으며 자동 테스트 프레임워크는 추가하지 않는다.

## 결과 해석

- 최상위 INSPECTED_READ_ONLY/readOnly=on/REPEATABLE_READ와 result.PREPARED_ONLY·monitoringEnabled=false/automaticExecutionAllowed=false를 확인한다. sourceReadiness=NOT_CHECKED이며 공급원/쿼터·안전 확인 성공이 아니다.
- 대상 조건은 실제 forest.is_sample=false AND SCHEDULED AND start_at>DB 선정시각이다. startAt/id 오름차순 keyset과 limit+1건 조회로 hasMore를 판단한다. 대상 ID/버전/기간만 반환하고 외부 호출·쓰기·잠금 실행을 하지 않는다.
- counts는 total/eligible와 서로 겹치지 않는 제외 분류 sample, inactive_actual, not_future_actual이다. 샘플은 상태와 무관하게 sample로 먼저 분류하므로 다른 제외 수에 중복 합산하지 않는다. eligibleCount는 cursor 뒤 건수가 아닌 스냅샷 전체 적격 수다.
- 실제 대상이0이면빈목록/hasMore=false/nextCursor=null을 그대로 기록한다. 기존 샘플/취소 일정으로 실제 양성 대상을 만들지 않는다. STOPPED면stage/errorClass/가능한sqlState만 정제 출력하며 원문 예외·접속값을 공개하지 않는다.

## 수동 확인·종료

JAR 빌드·bootstrap/db 기동과 기존 설정 차단을 확인한다. enabled/proposals-enabled=true 또는 interval-ms 지정은 기동 실패여야 하며 타이머를 등록하지 않는다. 기동 확인은 /api/health만 호출하고 /health/ai·환경/평가 쓰기 API는 호출하지 않는다.

진단 전후 기존 Invoke-DbPreflight -InspectStep12 읽기 감사를 대조해 일정/제안/알림·로그·원천/분석/채팅 불변을 확인한다. 검증 서버만 종료하고 포트를 해제한다. 대상 양성 조회/추가 페이지·실제 경합·자동 실행/평가/소스 수집은 직접 수행하지 않았으면 미확인이다. C3-B 실행 주기/쿼터·DB 쓰기·기간/종료 조건은 별도 승인 전이다.

## C3-B 비활성 코드 확인 절차

현재구현은가동허용이아니다. PlanMonitoringConfig는그대로활성/주기설정을거부하고MonitoringExecutionGate는항상MONITORING_EXECUTION_NOT_APPROVED를발생시킨다. Coordinator·자동평가/저장·예산수집/HTTP입구의차단을해제하지않고확인한다. 타이머등록/POST tick·시작버튼·폴링은없다.

1. Java/Frontend 빌드·bootstrap/db기동과기존설정3종거부를확인한다. 상태GET /api/monitoring/status는IMPLEMENTED_DISABLED·enabled/executionAllowed/timerRegisteredfalse·lastCyclenull이어야한다. bootstrap은503이다.
2. 기존 GET /api/plans/{id}/evaluation의source누락/명시manual결과가같은지확인한다. source=automatic은monitor-auto-observe-v1/triggerAUTOMATIC·현재버전이고샘플은NOT_EVALUATED/SAMPLE_EXCLUDED다. 다른source400, 반대모드/없는일정404다. 이조회는평가실행이아니다.
3. 필요시 DB/네트워크없는Java객체로명시예산(운영값아님)의HTTP/예약행/대상/시간·저장여유,cycle중첩·이전lease중복close,동일매핑/발표키재사용·다른발표키/실패미캐시와Gate선행거부를대조한다. 자동테스트프레임워크/실제행/합성위험·점수를만들지않는다.
4. 목록의비활성상태·실행이력없음·샘플제외와상세의수동/자동패널을PC/모바일에서확인한다. 명시새로고침은GET만보내야한다. 실제완료/실패시각이없으면빈상태로표시한다.
5. 기존로컬읽기대상진단1회와전후읽기감사를수행한다. 새원천/분석/EVALUATE/REPLAN·일정/제안/알림행은없어야한다. 검증서버만종료/포트해제를확인한다. 실제양성대상/최신원천·락/HTTP페이지/예산/저장/롤백·자연주기는미확인으로남긴다.

향후실행릴리스는기동차단/Gate/타이머등록을별도커밋으로검토해야한다. 계정별쿼터·HTTP와INSERT각상한·실제저장/대상정책·시작/종료·중지승인없이활성화하지않는다. 현재Limits객체에는운영기본값이없다. HTTP상한과행예약상한은별개이며예약은시도할행수의보수적계수로실제INSERT건수와같다고표시하지않는다.

## R1 기본 비활성 수동 확인 절차

1. 실제활성화승인과분리한다. DB/공급원/LLM·모든FOREST_MONITOR실행설정을제거한확인환경에서INTERNAL_API_TOKEN만임시생성하고bootstrap을사용한다. .env를자동로딩하지않는다.
2. Java bootJar -x test·Frontend npm run build. 자동테스트/스타일검사/CI/CD는실행하지않는다.
3. 별도DB없는수동객체로설정파서/시험예산·시간/중첩/종료를대조한다. 순수객체의예시값/가상Clock은운영값/실제cycle아님을기록한다. db프로필의설정전용컨텍스트(DS없이설정과조건부Scheduler만등록)에서Scheduler Bean0·Gatefalse를확인한다.
4. bootstrap에서불완전enabledtrue/제안true/비활성interval지정을각각거부하는지확인한다. 기본기동health200·상태/자동평가GET503을확인한다. 완전한enabled실행설정은주입하지않는다.
5. 실제비활성Java DTO를순수컴포넌트미리보기로표시해PC/모바일·이력없음/타이머미등록을확인하고실제API와구분한다. bootstrap앱의DB미연결안내도확인한다. 시작버튼/공급원/쓰기요청없음이다.
6. 소유프로세스와포트를확인해정리하고보호파일/비밀값/차단상태를검토한다. 실제타이머/파일락/당일재시작·STOP감지·DB/공급원/저장/경합은실행하지않아미확인으로남긴다.

이번실제관측은STEP13_C3_R1_RELEASE와step13_c3_r1_verification.json을따른다. 저장량산정/실제저장정책검토제외와R2별도승인은유지한다.
