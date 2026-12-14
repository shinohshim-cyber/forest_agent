# 준비 C — 제한 읽기 진단 결과·등록 검토안

2026-12-14 KST. 시작 main `124d831f8eef4eef842bdc1c84090691bd384302`.

사용자의 후속 진행 지시를 [C-읽기 승인 카드](STEP13_C3_PREPARATION_C_REVIEW.md)의 제한 DB 사전 확인·필요한 좁은 진단 준비 승인으로 적용했다. **실제 일정 생성/취소와 자동 모니터링은 실행하지 않았다.**

## 실제 확인 결과

최종 DB 확인 시각은 **2026-12-14 09:54:22 KST**다. [정제 증거](step13_c3_preparation_c_read_verification.json)에 최초 실패·인코딩 보완 전 결과와 최종 결과를 구분했다.

|확인|최종 실제 결과|의미/한계|
|---|---|---|
|지정 DB|forest_agent, readOnly=on, REPEATABLE_READ, sslMode=disable|기존 개발 예외를 자식 프로세스에만 명시. 다른 DB/계정·SSL 전환 없음|
|연결 정리|rollbackCompleted=true·connectionClosed=true|최종 읽기 세션 정상 종료|
|필요 스키마|4개 테이블의 진단/등록에 필요한 열 존재|전체 JPA validate/스키마 감사는 아님|
|권한|forests/phytoncide_models/visit_plans/plan_recommendations SELECT, visit_plans INSERT/UPDATE, identity sequence 존재·USAGE 또는 UPDATE 모두true|권한 메타데이터 조회일 뿐 INSERT/UPDATE/nextval 실행 성공 검증 아님|
|장소|ID1·광교산 산림욕장·is_sample=false|방문 추천·안전/운영 확인이 아님|
|승인 매핑|기존 파일의 격자61/121·신풍동·public-env-20261209-v1 일치|수종/산림 내부 대표성·공급원 응답/예보 가용성은 미확인|
|등록 모델|research-2021-v1 / DRAFT|연구 운영 승인이 아니며 실제 계산 UNAVAILABLE 유지|
|기존 시험|표식 일치 행0·활성0·참조 중복0·제안 연결0|정책/목적/trialReference 범위만 조회. 전체 감사/기존 샘플 DTO 검증 아님|
|장소 활성 기간|후보 ID1의 SCHEDULED 행0|확인 시각 이후 다른 쓰기는 반영하지 못함. 신규 카드 기간/참조는 저장 직전 재검증 필요|
|환경/파일|각 실제 시도 전후 보호3파일/.env·부모 Process의 DB/FOREST/내부 토큰 관련 환경 불변 확인|값/비밀번호·토큰/환경파일 해시는 증거에 저장하지 않음|

진단 준비 상태는 `READ_CHECKS_PASSED_WRITE_CARD_PENDING`이다. 현재 읽기 조건은 통과했지만 실제 등록·잠금/롤백/중복 재사용·취소, JPA validate, 실제 API 화면 통합은 미확인이다. 다른 프로세스를 포함한 DB 전체의 전후 무변경을 확인했다는 뜻도 아니다.

## 추가한 진단기와 수동 확인

`utils/ObservationTrialPreflight.java`, `scripts/Invoke-ObservationTrialPreflight.ps1`을 추가했다. 기존 일반 생성/저장/관측 서비스·등록 CLI·연구/매핑/SQL/Frontend는 변경하지 않았다. 새 의존성·자동 테스트·스타일 검사·CI/CD는 없다.

기본은 환경파일/DB 없는 NOT_EXECUTED다. 아래 명시 실행만 지정 DB의 제한 SELECT를 수행한다. 이 명령은 이번 승인 범위에서 이미 실행했으며 반복 실행을 요구하는 절차가 아니다.

```powershell
./scripts/Invoke-ObservationTrialPreflight.ps1
./scripts/Invoke-ObservationTrialPreflight.ps1 -Inspect -EnvFile .env -SslMode disable
```

실행기는 새 자식 환경을 OS 필수 키와 명시 DB 허용 키로만 구성한다. 내부 토큰·공공 API 키·쓰기 승인 표식·관측 주기/실행 설정을 상속하지 않고 read 표식과 monitor/proposals/demo=false만 설정한다. Java는 고정 DB/자격정보/SSL·쓰기 표식 부재/비활성과 승인 매핑을 확인한 뒤 연결한다. 원문 예외/자식 stderr는 출력하지 않는다.

연결 timeout5초·응답10초·각 쿼리5초, wrapper 자식 대기60초다. 세션마다 단일 연결·읽기 전용 REPEATABLE_READ에서 필요한 열/권한·후보/모델·시험 행(50+초과 감지1)/제안 연결·후보 활성 기간(50+1)만 SELECT한다. 정상/쿼리 실패 경로는 finally rollback·연결 종료를 사용한다. 보고서의 정리 false는 정리를 확인하지 못했다는 뜻이며 성공을 추정하지 않는다.

|수동 확인|실제 수행 결과|
|---|---|
|구문/빌드|PowerShell Parser 오류0·Java bootJar -x test --offline 성공. Frontend/Python은 변경 없어 빌드하지 않음|
|DB 없는 경계6경우|Java 기본/잘못된 옵션/읽기 표식 없는 inspect, wrapper 기본/EnvFile 없는 inspect/존재하지 않는 EnvFile 모두 예상 무실행/거부·DB 시도false|
|순수 확인|실제 매핑 파일 대조 성공·한글 JSON의 ASCII 전송/Unicode 복원 확인. DB/서버 없음|
|최초 연결|09:52:05~07 KST 샌드박스에서 CONNECTING/PSQLException/08001로 중단. 원문 예외 없이 실패 보존|
|첫 읽기|승인된 샌드박스 밖 실행 09:52:51~54 KST 성공·rollback/close·환경 불변. 장소명 전달 인코딩 오류 발견. 손상된 문자열을 DB 이름으로 기록하지 않음|
|보완 후 최종 읽기|ASCII JSON escape·wrapper UTF-8 디코딩 후 09:54:22~25 KST 재확인. 광교산 산림욕장 정상 복원·상기 결과·rollback/close·환경 불변|

실제 성공 읽기는 순차2세션이며 동시에 여러 연결을 만들지 않았다. 첫 권한 경계 연결 실패도 별도 보존했다. 재확인은 출력 보완을 검증하기 위한 같은 범위의 SELECT이며 DML/전체 감사·Spring/FastAPI 서버·공급원/LLM·토큰·타이머는 없다. 행 초과·손상/권한 거부·timeout/강제종료 분기는 실제 DB에서 유발하지 않았다.

## 다음 등록 승인 검토안

[검토 데이터](step13_c3_preparation_c_registration_proposal.json)는 `PROPOSED_NOT_APPROVED`인 설명용 객체다. **등록 CLI에 직접 넣는 입력 파일이 아니며**, 동의도 false이고 실행용 카드 해시는 없다. 아래 장소/시간/참조를 사용자 선택으로 확정하거나 등록하지 않았다.

|항목|승인 요청에 사용할 제안|
|---|---|
|장소/기간|광교산 산림욕장 ID1, **2026-12-16 10:00~11:00 KST**|
|참조|ae865ddd-a5f3-4f48-a843-03ecdc9c9836. 이 검토안에서 고정하고 재시도마다 바꾸지 않음|
|정책/조건|plan-observation-trial-v1 / OBSERVATION_TRIAL·실제 모드·BALANCED·KST 시작일 유도·나머지 nullable 조건6개null·세션/점수/최근평가null·UNKNOWN|
|등록 유효기한|2026-12-15 18:00 KST까지. 미래 시각/현재 근거·릴리스와 일치할 때만. 지나면 날짜를 자동 이동하지 않음|
|수량/부작용|등록 CLI1회·신규 visit_plans 최대1행. 정확히 같은 참조/산림/기간/조건의 활성 행만 재사용. 환경/분석·평가로그/제안/알림 생성0|
|실행 파일|최종 읽기 때 빌드한 JAR SHA256 및 기존 등록기/Store/Policy/설정/매핑/wrapper 소스 해시를 검토 데이터에 기록. 변경되면 무단 진행하지 않음|
|환경|기존 .env DB 값/계정 그대로·지정 DB·개발 예외 disable 명시. 비웹 등록 컨텍스트만, monitor/proposals/demo=false·interval 없음|
|등록 후 확인|해당 참조/반환 ID·최신버전·정확한 기간/목적12키·실제 모드·null 참조·상태를 제한 SELECT로 확인. 전체 감사/웹 서버·토큰/API 통합 확인 없음|
|유지/취소|등록 후 R2 준비 대상으로 **유지**하는 안. 이번 취소 승인 없음. R2 지연·기간 경과에도 자동 수정/취소/재등록하지 않으며 정리는 별도 승인|
|자동 실행|미승인/비활성 유지. 계정 쿼터·정확한 R2 시간/상한·새 내부 세션은 별도 준비|

기간은 현재 날짜에서 제안한 미래1시간이며 실제 예보 존재/공급원 호출 가능성을 확인한 시간이 아니다. 현재 시험/활성 기간이 없다는 결과도 등록 시점까지 보장되지 않는다. 참조는 읽기 뒤 발급했으므로 별도의 정확한 참조 조회 성공이라고 기록하지 않는다. 저장 트랜잭션의 참조·활성/중복·모델/매핑/미래 검증을 통과해야 한다.

명시 등록 승인 뒤에만 위 검토 데이터의 정확한 5개 입력을 UTF-8 LF JSON으로 만들고 acknowledgeUnconfirmed를 true로 바꾸며, 그 바이트의 SHA256을 기록한 다음 1회 실행하는 범위를 제안한다. 이는 미확정 값을 임의 보충하는 승인이 아니다. 유효기한/JAR 지문은 이번 문서의 실행 조건이며 기존 CLI가 이 설명용 객체의 모든 필드를 자동 검증하는 것은 아니다. 실행 전에 별도로 대조해야 한다.

결과가 불명확하면 동일 참조를 제한 읽기로 확인하기 전 재호출하지 않는다. 등록 실패를 해결하려고 기존 행 삭제/취소·권한/모델/정책 변경·다른 산림/날짜/참조로 대체하지 않는다. 실제 트랜잭션 성공을 이번 읽기 결과로 선인정하지 않는다.

다음 승인 문구: **“위 광교산 ID1·2026-12-16 10~11시 KST·고정 참조 검토안대로 관측 시험 일정 최대1건 등록과 해당 ID 읽기 확인을 진행해주세요. 등록 후 유지하고 취소·자동 모니터링은 실행하지 마세요.”**

[AGENTS.md](../AGENTS.md)의 “사용자 승인된 단계만 수행한다. 다음 단계는 별도 승인” 규칙과 이번 C-읽기 승인 범위에 따라 실제 쓰기는 보류한다. 현재 실행용 카드/쓰기 표식·승인 해시를 생성/주입하지 않았다. 저장량 산정·전면 정책 검토 제외와 기존 감사/원격 전송 거절을 유지하며, 승인 파일만 로컬 커밋·비밀값 제외 소스 ZIP/manifest로 보관한다.

## 2026-12-14 후속 — 실제 등록 승인·수행

직전 구체 등록 질문 뒤 사용자의 후속 진행 지시로 위 정확한 검토안을 승인된 실행 카드로 확정했다. [실제 결과](STEP13_C3_PREPARATION_C_REGISTRATION.md)에 등록CLI1회·신규ID12/version0·독립읽기 동일참조1행/조건일치/제안0/rollback/close를 기록했다. 기존 제안 객체는 당시 미승인 기록으로 보존하고 실행 카드/결과를 별도로 둔다. 일정은 유지하며 취소/자동활성화는 실행하지 않았다. 다음은 ID12 기반 R2 조건/승인 카드 정리다.
