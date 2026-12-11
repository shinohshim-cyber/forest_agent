# STEP13-C1 — 수동 평가·거절·읽음 수동 확인

2026-12-11 KST. 승인 범위는 [작업안](STEP13_C_PLAN.md)의C1과 [API 계약](API_SPEC_STEP13.md)의monitor-observe-v1이다. C2/C3·새 제안/알림·일정 승인 변경·자동 Scheduler·임계값/주기/만료 활성화·합성 위험/점수/seed는 제외한다.

## 실행

기존 README/13-B 실행 환경과같은Java21·Node·Python 가상환경/고정 의존성, 내부 토큰·DB 계정·명시 SSL disable 개발 예외를 사용한다. `.env`는 기존 실행기에 명시 지정하고 루트 파일 전체를 Frontend에 복사하지 않는다. DB/JPA validate 확인 후 Ai8000/Spring8080/Vite5173을 실행한다. 평가에는 LLM이 필요하지 않으며 Provider/기본 모델을 바꾸지 않는다. 새SQL/DDL/계정·권한·연구/방문/저장 정책은 변경하지 않는다.

1. backend `./gradlew.bat bootJar -x test`, frontend `npm run build`, ai-server에서 `.venv/Scripts/python.exe -c "from app.schemas.plan_schema import EvaluationInput; from app.services.plan_service import EVALUATE"`로 빌드/import를 확인한다. 자동 테스트/스타일 검사/CI/CD는 실행하지 않는다.
2. 읽기 감사로 기존 일정/제안/알림·원천 개수를 확인한다. 현재 데이터로 적법한 제안/알림 행이 없으면 거절/읽음의 긍정 경로를 확인하려고 임의행을 만들지 않는다.
3. 필요 시 승인 범위의 가상 샘플을 API/화면으로 명시 생성한다. 현재 고정자료는 forest900001·2027-07-10 10~13시KST다. 저장된 ASSISTANT 추천 참조를 사용하거나13-B 직접 추가의 검증을 따른다.

## 정상 수동 평가

- 현재 버전에서 GET /api/plans/{id}/evaluation?isSample=true의NOT_EVALUATED를 확인한다. 수동 평가 요청은isSample=true/expectedVersion문자열/acknowledgeSampleEvaluation=true만 포함한다.
- POST evaluate가200 UNKNOWN/TIME_OR_CONDITIONS_UNCONFIRMED·requiresReplan=false를 반환하는지 확인한다. SUCCESS 실행 로그와 안전 확인은 다르다. 일정 버전/기간/선호/visitScoreId/lastEvaluatedAt은 유지하고 샘플 기준점/평가열은null이어야 한다.
- 동일 요청을 명시적으로 다시 실행하면 같은 근거/버전/정책의logId/environmentVersion/evaluatedAt을 재사용하고reused=true인지 대조한다. 조회 시각만 달라져 새 제안/알림이 생기면 안 된다.
- PC1440/모바일375에서 가상 수동 평가 동의 전 버튼 비활성·로딩·UNKNOWN/기존일정 유지·평가 시각과 모니터링 시각 구분·기존 결과 재사용 안내·가로 넘침/버튼 접근을 확인한다. 가짜 진행 단계/안전 색상을 만들지 않는다.
- 검증 일정은 명시 취소하고CANCELLED/버전 증가·기준점null을 확인한다. 요약GET은새버전NOT_EVALUATED여야 하며 취소 전 로그를 최신으로 보여주지 않는다. 원래 로그는 보존한다.

## 방어·상태 전이

- 동의false409, 낡은 버전409, 다른모드404, 점수/안전/환경 지문 주입400을 확인한다. 취소/완료/지난 일정은평가·제안결정409다. 중복 제출은클라이언트에서 차단하고 타임아웃/화면 이탈 시 자동 재전송 없이 요약을 다시 조회한다.
- Python DTO 입력을 수동 대조한다. 대상시각 불일치·잘못된기간/모드타입·점수의모드/프로필·참조 불일치는 계산 전에 거부돼야 한다. 기존 점수 임계값은 비활성이다.
- 거절은 실제PENDING·미만료·활성/미래 일정·같은모드/소속/basePlanVersion만 허용한다. 일정은 바꾸지 않고 제안만REJECTED다. 행이 없으면404 PROPOSAL_NOT_FOUND, 비활성409 PLAN_NOT_ACTIVE 등을 확인한다. 실제 적법행이 없으면 정상전이/만료/동시 결정의 긍정 확인은 미확인이다.
- 알림읽음은존재/모드 확인 후 최초 readAt만 저장하며 반복시 같은시각200이다. 없는 행404/잘못된ID400을 확인한다. 현재0건이면 빈 목록과미구현 생성/승인 안내만 확인하고 정상 읽음 멱등 검증은 미확인으로 남긴다.
- bootstrap의평가POST/GET·거절POST·읽음PATCH는503 DATABASE_NOT_CONFIGURED여야 한다. bootstrap에서 `--forest.monitor.enabled=true` 또는 주기 지정 시 기동이 거부되는지 확인한다. 운영 활성화가 아니라 차단 검증이다.

## 종료

현재 소스의 `Invoke-DbPreflight.ps1 -EnvFile .env -Jdbc -SslMode disable -InspectStep12`는 일정·연구/방문 외에EVALUATE 요약의허용키/정책·모드/참조·UNKNOWN/재계획false·LLM provider/model 미저장을 읽기 감사한다. 원천/채팅·제안/알림 보존, 샘플 일정/평가 로그 증가량과 취소 상태를 확인한다. 오류 때문에 기록하지 못한 로그를 성공으로 주장하지 않는다.

직접 실행한 검증 프로세스만 종료하고 실제 시스템에서5173/8080/8000 해제를 확인한다. 보호 .editorconfig/사용자 .gitignore/analysis_config.yaml/.env를 유지한다. PROGRESS/VERIFICATION·정제 관측 기록·승인 파일만 커밋/비밀값 제외 소스 백업을 남긴다. 새 합성제안/SQL과C2/C3는 별도 승인이다. 실제 이번 수행 결과/미수행은VERIFICATION의최신절을 따른다.
