# 준비 B — 관측 시험 전용 정책·기본 비활성 구현

2026-12-14 KST. 시작 main HEAD `ca2a15e532ad0e3a46f6341ae6c7e24ad79dc29c`.

사용자의 후속 “다음 작업을 진행해주세요”를 직전 [준비 B 검토안](STEP13_C3_PREPARATION_B_SCOPE.md)의 정책 계약·비활성 코드·DB 없는 수동 확인 진행 승인으로 적용했다. 실제 일정 생성/취소·DB 연결·감사 실행·자동 활성화는 포함하지 않았다. 준비 C와 최종 R2는 여전히 별도 승인이다.

## 적용한 계약

`plan-observation-trial-v1` / `OBSERVATION_TRIAL`은 실제 산림 관측 시험 목적이다. 방문 추천·예약·안전/운영 승인으로 해석하지 않는다. 기존 `plan-storage-v1` 실제 생성/수정 차단, 샘플 근거 검증, 연구 DRAFT/실제 UNAVAILABLE·방문 종합 점수 null·UNKNOWN을 유지한다. 공용 skip 옵션·새 HTTP 쓰기 API·DDL·의존성은 추가하지 않았다.

등록 입력은 forestId(양의 ID 문자열), offset 있는 startAt/endAt, trialReference(UUID), acknowledgeUnconfirmed(boolean true) 5키만 허용한다. 중복 JSON 키와 뒤에 붙은 JSON도 거부한다. 미래 KST 정시 1시간만 허용하며 서버가 아래 12키를 구성한다.

```text
departureArea, startDate, endDate, transportType,
maxTravelMinutes, preferredTime, avoidRain, profile,
policyVersion, purpose, trialReference, acknowledgedUnconfirmed
```

startDate는 KST 시작일, profile은 BALANCED, 참조는 소문자 정규 UUID, 동의는 true다. 나머지 nullable 조건 6개는 null이다. 실제 산림·SCHEDULED/CANCELLED만 지원하며 sessionId/visitScoreId/lastEvaluatedAt은 null, safetyStatus는 UNKNOWN이다. 신규 등록은 SCHEDULED/version0이고 DB가 ID를 발급한다. 코드 작성만으로 실제 행이나 정책 데이터는 적용되지 않는다.

## 구현 경계

|영역|구현 내용|
|---|---|
|전용 정책|ObservationTrialCommand/ObservationTrialPolicy: 입력·기간·12키·목적/상태·null 참조 검증, 일반 동작 차단|
|로컬 등록|ObservationTrialPlanRegistration → 전용 비웹 ObservationTrialRegistrationConfig → ObservationTrialPlanStore. 일반 서버에서는 등록 Store를 컴포넌트로 탐색하지 않음|
|쓰기 진입|기본 무실행. 명시 등록/취소·카드 SHA256 승인값·전용 자식 환경 쓰기 표식·고정 DB 대상 확인 후에만 DB 컨텍스트 구성. 공개 등록 endpoint 없음|
|등록 트랜잭션|전역 advisory transaction lock → 실제 산림 잠금 → 모델 DRAFT/승인 매핑·미래 기간·중복/참조 검사 → visit_plans 1행. 외부 HTTP·분석·평가로그·제안/알림 생성 없음|
|중복/취소|활성 시험 전역 1건. 동일 참조·산림·시간·조건의 활성 행만 재사용; 충돌/취소 참조 재사용 거부. 취소는 참조/현재버전·산림/일정 잠금·제안 없음 검사 후 논리 취소. 불확실한 결과는 재시도 전 확인|
|일반 경로|일반 수정·수동 evaluate/replan·제안 승인/거절·가상 시연 거부. 기존 버전 검사/명시 취소와 읽기는 허용. 자동 경로는 기존 R1 Gate/대상 whitelist/예산을 유지하며 활성화하지 않음|
|읽기/감사|PlanDto에 purpose/trialReference 추가. PlanReadMapper 및 Step12Audit에서 정책별 엄격 검증·활성 초과/참조 중복/제안 연결 집계 코드 추가. 감사 실행은 하지 않음|
|Frontend|응답 정책별 타입/검증, 관측 시험 배지/안내, 일반 폼 진입 및 쓰기 요청 사전 차단. 상세의 수동평가·재계획/제안 패널 제외; 자동 평가 읽기와 명시 취소는 유지|

실제 트랜잭션·SQL의 성공/경합/롤백·멱등성은 이번에 검증하지 않았다. 최대 1건 제한은 전용 등록 경로의 잠금·검사 코드이며 수동 SQL이나 다른 프로세스의 임의 쓰기를 통제하는 DB 제약으로 주장하지 않는다. 단일 개인 시연 범위를 유지한다.

## 실행기 사용 구분

기본 실행은 환경파일도 읽지 않고 NOT_EXECUTED를 반환한다.

```powershell
./scripts/Invoke-ObservationTrialPlan.ps1
```

`-Operation Validate -CardFile <검토할 JSON>`은 입력 형식만 확인한다. DB·환경파일을 읽지 않고 DB 컨텍스트/서버/토큰을 만들지 않는다. 이 결과는 장소 존재·관측 근거·중복·실제 등록 가능 확인이 아니다. Validate에 EnvFile을 전달해도 읽지 않는다.

Register/Cancel은 준비 C에서 정확한 카드·SHA256·지정 DB/SSL·대상·기간·조회/정리 승인 후에만 사용한다. wrapper는 승인 해시와 명시 EnvFile을 요구하며 DB 키만 자식에 전달한다. `.env` 자동 로딩·부모/사용자/시스템 환경 변경은 없다. TLS 기본값 require이며 기존 개발 예외 disable은 해당 실행에서 명시 선택해야 한다. 이번에는 승인 해시나 쓰기 환경을 주입하지 않았다.

보고서의 databaseAccessAttempted/mutationsAttempted는 시도 단계 표시다. STOPPED/timeout은 롤백이나 무변경 증거가 아니므로 실제 쓰기 단계에서 중단되면 준비 C의 읽기 확인 전 재시도하지 않는다. 보고서는 비밀값·원문 예외/자식 로그를 출력하지 않는다.

## 실제 수동 확인

[정제 결과](step13_c3_preparation_b_verification.json). 자동 테스트/스타일 검사/CI/CD는 추가하거나 실행하지 않았다. 임시 수동 확인용 프로그램과 미리보기 파일은 `.runtime` 안에만 두고 커밋/ZIP에서 제외한다.

|확인|실제 결과|한계|
|---|---|---|
|Java|Gradle bootJar -x test --offline 성공|DB 컨텍스트·SQL·JPA validate 실행 아님|
|Frontend|tsc --noEmit 및 Vite 빌드 성공|업무 API 통합 확인 아님|
|정책 객체|54항목 통과: 12키 누락/변조, UUID 정규화, 동의·기간, 실제/샘플·참조/상태, 레거시 정규화·일반 실제 차단/샘플 입력 허용|저장하지 않은 가상 객체. 산림/일정 ID·2099년 기간은 실제 승인 카드가 아님|
|Frontend 객체/API 차단|Java DTO 객체를 사용한 30항목 통과. 정책 표식·12키 검증, 일반 수정/수동 평가/재계획/거절/가상 생성/승인 6경로 모두 Axios adapter 도달 전 거부, HTTP 시도 0|컴포넌트 전체·실제 서버 오류/취소 응답 확인 아님|
|실행기|PowerShell Parser 오류0. Java 기본/검증·동의 오류/중복 JSON/후행 JSON·미승인 등록, wrapper 기본/존재하지 않는 EnvFile로 Validate/승인 해시 없는 등록 등 9경우 예상 일치. 모두 DB/쓰기 이전 종료|실제 등록/취소 옵션의 DB 경로·timeout/강제종료 미확인|
|화면|Vite 단독 안내 컴포넌트 확인. DB 없는 미저장 객체·방문 추천 아님·안전/운영 미확인·일반 동작 차단·별도 자동 승인 문구 표시. 모바일390px에서 scrollWidth390·버튼0 확인, 기본 폭에서도 안내 표시|실제 목록/상세/취소/자동평가 API 화면 통합 미확인|
|정리|미리보기 탭 닫음·viewport 복원·소유 Vite 종료, 15173 리스너 없음 확인|다른 사용자 프로세스 종료 없음|

초기 확인 중 프런트엔드 JSX 닫힘 오류를 수정했다. 임시 Java 확인 프로그램의 람다 변수 컴파일 오류, 임시 격리 PowerShell 실행 환경의 PATHEXT 누락도 보완 후 재확인했다. 루트 npm 명령은 package.json 부재로 실패했고 frontend 위치에서 최종 빌드했다. 이 실패를 제품 DB/API 성공으로 대체하지 않는다.

## 남은 확인과 다음 승인

이번에 DB/감사·Spring/FastAPI·공급원/LLM·내부 토큰·관측 수집·실제 일정 생성/취소·자동 타이머를 실행하지 않았다. SQL/잠금/글로벌 1건·참조 재사용·트랜잭션 롤백, 기존 DB 행과 새 DTO 계약 호환, 실제 취소/최신버전 충돌은 미확인이다.

다음은 **준비 C 실제 시험 일정 승인 카드 작성**이다. 먼저 필요한 읽기 범위와 정확한 산림·미래 정시 1시간·UUID 참조·등록 상한1건·이미 존재할 때의 재사용·DB/SSL·논리 취소 시점/확인 범위를 제시한다. 그 카드의 실행 승인을 받기 전 실제 행을 만들지 않는다. 준비 C도 자동 관측 승인이 아니며 R2의 계정 쿼터/기간·실행 상한/절대시각·내부 인증 미결을 해소하지 않는다. 저장량 산정·전면 정책 검토 제외는 유지한다.

보호 파일·계정/비밀번호·Provider/모델·SQL/.env는 유지한다. 승인 파일만 로컬 main에 커밋하고 비밀값 제외 소스 ZIP/manifest로 보관한다. 기존 GitHub push·Google Drive 업로드 거절을 유지하므로 원격 전송은 하지 않는다. ZIP은 DB 백업이 아니며 manifest에 로컬 커밋 ID와 해시를 기록한다.
