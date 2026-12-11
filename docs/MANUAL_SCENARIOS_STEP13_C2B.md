# C2-B 가상 운영 시나리오 수동 시연

승인 범위·가상 입력은 STEP13_C2B_REVIEW를 따른다. 실제 결과는 VERIFICATION/step13_c2b_verification.json에 기록한다. 아래 절차는 자동 테스트가 아니며 실행 결과 자체가 아니다.

## 실행 경계

- Java21/기존Gradle·Node24·Python3.12/기존venv, 지정 forest_agent·기존 .env 계정·개발용 명시 SSL disable 예외를 사용한다. Spring/FastAPI의 동일 내부 토큰은 환경변수로만 주입한다. LLM/공공 API·새 SQL/seed는 필요하지 않다.
- 일반 실행은 시연 기본false다. 승인된 개인 시연을 실행할 Spring 터미널에서만 `$env:FOREST_REPLAN_DEMO_ENABLED = 'true'`를 명시한다. .env에 추가하지 않는다. loopback/db·지정 대상이 아니면 활성 기동을 거부한다. 실행 후 해당 임시 환경을 복원한다.
- 기존 샘플 분석과 같은 입력 설정으로 재현한다. 실제 참고 환경용 신선도 설정을 다르게 주입해 ANALYSIS_INPUT_CONFLICT가 발생하면 캐시/모델/원천을 변경해 우회하지 않는다. Spring/Python의 .env 자동 로딩은 없다. 기존 Invoke-Step12Server.ps1의 명시 주입 절차를 따른다.
- sample-closure-20270710-v1/replan-sample-demo-v1은 가정된 운영 상태다. forest900001/12~13 가상중단→11~12 가상가능만 지원하며 실제 AnalysisSlot UNKNOWN·미래 종합null·DRAFT·SI/1500/가중치는 유지한다.

## 요청과 상태 전이

1. 먼저 기본false에서 GET /api/plans/{id}/demo-scenario?isSample=true의 enabled=false, POST /demo-replan의409 DEMO_NOT_ENABLED를 확인한다. 승인한 검증 일정 생성 상한은3건이며 기존 취소 이력을 되살리지 않는다.
2. 활성·정확한 샘플 일정에서 GET이 가상ID/출처/정책/대안기간을 제공하는지 확인한다. POST /demo-replan은 scenarioId, expectedVersion, isSample:true, acknowledgeSyntheticScenario:true만 받는다. 클라이언트 후보/안전/점수 주입을 거부한다.
3. 일정A는 기존 추천 출처로12~13 생성→제안/가상알림 생성→재요청 동일제안/만료 유지→읽음2회 같은시각→현재/대안 비교 모달과 별도 동의→POST /approve 성공→11~12/version증가·APPROVED→낡은 승인409→최신버전 취소 순서다. approve는 acknowledgeApproval:true와 acknowledgeSyntheticScenario:true를 모두 요구한다.
4. 일정B는 생성→제안→거절/일정 유지→같은지문 재요청409·재생성없음→취소한다. 일정C는 생성→제안→일정 취소/PENDING EXPIRED→승인409를 확인한다. 기존 제안이 APPROVED/REJECTED/EXPIRED면 같은지문으로 부활시키지 않는다.
5. 기본false/반대모드/낡은버전/없는ID·동의 누락/false/잘못된시나리오·주입/취소후요청을 구분한다. 가상동의 없이 기존approve를 호출하면 C2-A 준비전 차단을 유지한다. 일반replan은 UNKNOWN/UNAVAILABLE이어야 한다.
6. PC/모바일에 가상출처·종합null·별도동의·버전/시간 비교·대기중 중복차단·승인/거절/취소 이력·알림읽음/모드분리를 확인한다. 통신오류는 자동 재전송하지 않고 최신 일정/제안을 조회한다.

## 감사와 정리

최종 지정DB 읽기 감사에서 원천/분석·채팅 불변, 실제일정/실제제안 혼입0, 새일정최대3 모두취소, 제안3건이내 상태/버전·근거로그/알림 1:1·읽음/기준점null을 확인한다. 새 REPLAN 근거는 명시 시나리오/원천ID·지문뿐이며 provider/model null이다. 이력/알림/로그를 지우지 않는다. 검증 서버만 종료하고 프로세스 시연 활성화가 남지 않게 한다. 소스백업은 DB덤프가 아니다.

6시간 자연 만료·방문 시작으로 TTL이 잘리는 경계·실제 경합·원천변경/로그변조·상류실패/timeout·모든오류UI는 실제 재현한 경우에만 확인으로 기록한다. 이를 위해 DB행/시계를 직접 조작하거나 추가 일정/위험을 임의 생성하지 않는다. C3 자동운영·실제 안전/연구 운영 승인은 제외다.
