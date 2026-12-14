# 준비 C — 실제 관측 시험 일정 1건 등록 결과

2026-12-14 KST. 시작 main `b4d70dd42efe53f15c22ff2b7b875d78e41a3fe2`.

직전의 구체 등록 질문 뒤 사용자의 “다음 작업 진행해줘”를 [등록 검토안](STEP13_C3_PREPARATION_C_READ.md)의 정확한 장소/기간/참조·최대1건 등록·해당 ID 읽기 확인 승인으로 적용했다. 등록 후 유지하며 **취소·자동 모니터링은 실행하지 않았다.**

## 등록·읽기 확인 결과

|항목|실제 결과|
|---|---|
|일정|신규 **ID12 / version0 / SCHEDULED**, reused=false|
|장소/기간|광교산 산림욕장 ID1·isSample=false, **2026-12-16 10:00~11:00 KST**|
|등록 실행|2026-12-14 10:03:19~27 KST, 전용 등록 CLI 정확히1회, COMPLETED/exit0|
|등록 시각|DB createdAt/updatedAt 2026-12-14 10:03:24 KST, 두 값 일치|
|시험 참조|ae865ddd-a5f3-4f48-a843-03ecdc9c9836|
|정책/목적|plan-observation-trial-v1 / OBSERVATION_TRIAL|
|조건|정확한12키, profile=BALANCED·startDate=2026-12-16·acknowledgedUnconfirmed=true·나머지 nullable 조건6개null|
|참조/안전|sessionId/visitScoreId/lastEvaluatedAt=null, safetyStatus=UNKNOWN|
|독립 읽기|10:04:27~30 KST, forest_agent/readOnly=on/REPEATABLE_READ·동일 참조1행·반환ID12/버전0/기간/목적/조건 일치|
|읽기 정리|rollbackCompleted=true·connectionClosed=true|
|선정 조건|실제/SCHEDULED/DB 확인 시각보다 미래 조건 일치. 제안 연결0|
|환경/파일|등록/읽기 각각 보호3파일/.env·부모 관련 환경 불변. 기존 계정/비밀번호 그대로·개발 SSL disable을 자식에만 명시|

[정제 증거](step13_c3_preparation_c_registration_verification.json)에 승인 근거·카드 해시·실행기 영수증·독립 읽기 결과를 보관했다. 선정 조건 일치는 R2 whitelist 설정이나 타이머 등록/실행을 뜻하지 않는다. 이 일정은 안전/운영 확인·방문 추천·예약이 아닌 실제 관측 시험 목적이다. 연구 DRAFT/실제 계산 UNAVAILABLE·방문 종합null·UNKNOWN을 유지한다.

## 실행 카드와 수행 경계

기존 [제안 객체](step13_c3_preparation_c_registration_proposal.json)는 당시 미승인 기록으로 보존한다. 이번 승인 후 정확한5개 입력에서 acknowledgeUnconfirmed만 true로 바꿔 [실행 카드](step13_c3_preparation_c_registration_card.json)를 만들었다. UTF-8 LF 원본 바이트의 SHA256은 다음과 같다.

```text
36676618f020f19188dd5373f08a96a82d5f643c1dea2021f67c8a0d003a06d4
```

유효기한 2026-12-15 18:00 KST 이전임을 확인했고, 기존 등록 CLI/Store/Policy/설정/매핑/wrapper 소스와 고정 JAR 지문이 검토안과 일치했다. JAR SHA256은 `9d8abf1eb115e88ddb43e415246faa2c238189f698f457c2507186a7b713bc37`다. 제품 소스나 JAR을 변경/재빌드하지 않았다.

실행기는 명시 .env의 허용 DB 키만 자식으로 전달하고, 승인 카드 해시/쓰기 표식·monitor/proposals/demo=false를 해당 자식에만 주입했다. 비웹 전용 Spring 컨텍스트의 JPA validate/sql init never 경로로 등록했으며 웹 서버·FastAPI·내부 토큰은 준비하지 않았다. 알려진 네트워크 제한 때문에 승인받은 샌드박스 밖에서 한 번만 실행했으며 샌드박스에서 쓰기 호출을 먼저 시도하지 않았다.

등록기는 전용 트랜잭션의 전역 advisory lock→실제 산림/모델·매핑/기간·중복/참조 검사→visit_plans INSERT 경로를 완료했다. 신규 ID를 반환했고 독립 읽기가 이를 확인했다. 등록기를 다시 실행해 멱등성을 시험하거나 다른 참조/시간·계정/권한으로 재시도하지 않았다. 읽기 확인을 위해 임시 Java/JDBC 프로그램을 컴파일했지만 제품 빌드/의존성·자동 테스트를 추가하지 않았다.

고정된 등록기의 장소명 출력은 플랫폼 인코딩 영향을 받을 수 있어 영수증에서 그 이름을 검증 근거로 사용하지 않았다. 독립 읽기는 ASCII JSON 전송 후 한글을 복원해 **광교산 산림욕장**을 확인했다. 기존 등록기 지문을 바꾸거나 인코딩 확인을 위해 쓰기를 반복하지 않았다.

독립 확인은 해당 참조/반환 ID의 한 행과 그 제안 연결 수만 SELECT했다. 전체 감사·기존 샘플/채팅/환경/분석의 전체 원문이나 전후 총량 비교는 수행하지 않았다. 다른 프로세스를 포함한 DB 전체 불변·경합/롤백·취소/재사용 동작·웹 API/화면 통합까지 검증했다고 보고하지 않는다.

등록 코드가 수행한 새 업무 쓰기는 이 전용 목적 일정1행이다. 이번에 환경 수집·분석·EVALUATE/REPLAN·제안/알림 생성·LLM·DDL/권한 변경·계정 생성/교체를 실행하지 않았다. 인가·Provider/모델·연구 공식/SI/가중치·원본 SQL/.editorconfig·사용자 .gitignore는 유지한다.

## 유지 상태와 다음 단계

ID12는 현재 SCHEDULED/version0으로 남겨 두었다. 취소 승인은 없으며 기간 경과·R2 지연을 이유로 자동 수정/취소/재등록하지 않는다. 이 카드의 동의나 파일이 지속적인 재실행 권한을 주는 것은 아니다. 기존 실행기 해시/쓰기 표식만으로 미래의 승인 범위를 확대하지 않는다.

다음 권고 작업은 **ID12/버전0을 반영한 R2 실행 카드의 조건·미결/승인 사항 정리**다. 지금은 자동 활성화 승인이 없고 다음 조건도 남아 있다.

- 현재 ID/버전·참조/상태와 시작 시각을 재확인하고 대상 whitelist를 정확히 고정할 것.
- 실제 예보 가용성·계정별 잔여 쿼터/이용기간·실행 상한/절대시각·중지/정리 범위를 확정할 것. 공개 참고 한도를 실제 잔여량으로 간주하지 않을 것.
- 필요한 새 Spring/FastAPI 세션의 내부 토큰·포트/프로세스·기본 비활성 조건을 별도 범위에서 준비할 것. 준비 A의 종료한 인증 세션을 재사용했다고 가정하지 않을 것.
- R2 시험 종료/중지 후 이 ID의 논리 취소 여부/시점·현재버전 확인을 별도 승인할 것. 지금 취소해 대상으로 사용할 수 없게 만들지 않을 것.

이 문서는 실제 R2 실행 카드가 아니며 자동 관측을 활성화하지 않는다. 저장량 산정·전면 정책 검토 제외와 기존 전체 감사/GitHub push/Drive 업로드 거절을 유지한다. PROGRESS/VERIFICATION·관련 계획을 갱신하고 승인된 카드/결과 문서만 로컬 커밋·비밀값 제외 소스 ZIP/manifest로 보관한다. ZIP은 DB 덤프가 아니다.
