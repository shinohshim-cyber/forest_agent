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
