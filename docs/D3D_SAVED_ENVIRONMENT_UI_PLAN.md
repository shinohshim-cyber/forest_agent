# D3-D — 저장 환경 자료 조회 API·상세 화면 연결 계획

후속 상태: 사용자 승인으로 이 계획의 구현·수동 확인을 완료했다. 최신 상태는 [결과](D3D_SAVED_ENVIRONMENT_RESULT.md)·[계약](API_SPEC_SAVED_ENVIRONMENT.md)을 따른다. 아래 PLAN_ONLY/미실행 문구는 계획 작성 시점의 기록이다.

2026-12-15 KST | **PLAN_ONLY / 새 수집·분석/DB 쓰기 없음 / 자동 모니터링 비활성**

사용자의 다음 작업 요청을 [D3-C 수집 완료](D3C_COLLECTION_RESULT.md) 후속인 저장 자료 읽기/화면 계획으로 적용했다. main `8485b8b`의 규칙·최신 설계/정책·Repository/Controller·Frontend 상세/시연 경계를 대조했다. 이번은 문서만 작성했으며 DB/외부 API·빌드/서버/화면·구현은 실행하지 않았다. 기존 사용자 .gitignore/Wrapper 변경·backend/bin을 보존한다.

## 목표와 표시 위치

**숲 찾기 → 자료 살펴보기 → 숲 상세**에 독립된 “저장된 환경 자료” 패널을 추가하는 안이다. 현재3곳의 저장 기상/참고 대기 데이터를 조회하고 출처·발표/대상/관측/수집 시각·경과 시간·결측을 표시한다. 새로운 수집·계산/분석 저장·FastAPI/LLM 없이 동작한다. 목록 지도/카드와 비교 화면의 수치 확대는 첫 구현 범위에서 제외한다.

D3-C의 마지막 확인은 칠보ID3 기상66/대기1이다. 이는 현재 시각의 재조회 결과가 아니다. 실제 구현/수동 확인 때 읽은 행과 시각을 새로 기록한다. 오래된 기존1/2 자료나 없는 시간대는 미확인/이력으로 표시하고 새 값으로 채우지 않는다.

현재 상세는 raw 상세 후 forecast를 자동 요청하고 환경 표도 AnalysisSlot이 있어야 표시된다. 실제 모드에서는 이 자동 forecast 호출을 **새 저장 조회로 전환**하고 기존 계산 카드와 분리해야 한다. 새 패널의 값으로 AnalysisSlot·피톤치드/종합 점수·안전 판정을 만들지 않는다. 샘플의 기존 상세/차트 흐름은 유지하며 읽기 시연의 샘플 분석 차단을 해제하지 않는다.

## 새 API 계약 제안

`GET /api/forests/{id}/saved-environment?from=<offset 시각>&to=<offset 시각>&isSample=false`

기존 /weather·/air-quality·/forecast·/analysis 계약/수집 의미는 바꾸지 않는다. 새 경로는 Repository 조회만 사용하고 수집/계산 Service·Client·Store를 의존하지 않는다. Spring MVC의 얇은 Controller→읽기 Service→Repository, `@Transactional(readOnly=true, isolation=REPEATABLE_READ)` 안에서 DTO를 만든다. DB/외부 REST는 계속 Spring 전담이다.

|응답 영역|필드/의미 제안|
|---|---|
|공통|forestId/isSample/readAt, readMode=STORED_ONLY, referencePolicyVersion=saved-env-view-v1, latestProviderConfirmed=false|
|weather|status=STORED 또는 MISSING, reason, latestStoredIssuedAt/expectedIssuedAt, availableFrom/availableTo, freshness, slots=기존 WeatherDto 배열|
|air|status=STORED 또는 MISSING, reason, freshness, observation=기존 AirObservationDto 또는null|
|출처/경과|각 자료의 source/기존 시각, sourceUrl, issueAgeMinutes 또는 observationAgeMinutes, 현재 연결 격자/참고 관측소|

ID는 십진 문자열·시각은offset 포함 ISO8601·수치 결측은null을 유지한다. id/모드·from/to를 기존 검사로 확인하고 구간은최대72시간이다. 잘못된 입력은400, 미존재/교차 모드404, DB 오류는오류 계약을 따른다. 저장 데이터 없음은200의 MISSING/명시 사유로 반환한다. 기존 점수의 AVAILABLE/UNAVAILABLE 의미와 섞지 않는다. 실제 사유/enum은 승인 후 API addendum에 고정한다.

### 저장 행 선택·자료 부재

- 먼저 장소/모드를 확인한다. 실제 모드는 source와 현재 매핑의 격자/관측소가 맞는 저장 행만 조회한다. 과거 다른 연결의 자료를 현재 연결 근거로 조용히 사용하지 않는다. 실제/샘플 필터를 모든 조회에 적용한다.
- 기상은 해당 장소/모드/출처/격자의 **전체 저장 자료 중 가장 최근 발표**를 정한 뒤 그 발표의 from 이상/to 미만 행을 반환한다. 구간에 행이 없어도 더 오래된 발표로 자동 대체하지 않는다. 최신 저장 발표의 가용 시작/끝 시각을 별도로 안내한다. availableFrom/availableTo는 각각 최소/최대 저장 validAt(슬롯 시각)이며 요청 to의 배타 끝 경계와 구분한다. 조회는정렬·상한100행으로 제한하고 초과 시 제한 사유를 표시한다.
- 대기는 현재 연결 관측소/source의 최신 저장 관측1개를 반환한다. 선택한 방문일의 미래 대기질로 사용하지 않는다. 값이 모두null이어도 저장 시각/출처와 값 결측을 분리한다.
- 샘플 요청도 mode를 엄격히 확인하는 저장 전용 읽기로 처리할 수 있다. 샘플 시각은 현재 실제 자료의 신선도와 비교하지 않고 SAMPLE_NOT_CURRENT로 구분한다. 첫 화면 연결은 실제 모드만이며 샘플 분석을 새로 실행하지 않는다.
- raw_data·인증 URI/키·비밀값은 반환하지 않는다. 현재 매핑 버전을 과거 스냅샷에 저장돼 있던 버전으로 가장하지 않는다. sourceUrl은 기존 고정 공식 출처만 사용한다.

## 읽기 표시용 시각 기준 제안

기존 참고 정책의 **발표 지연10분·기상 발표 나이240분·대기 관측 나이120분**을 읽기 표시 기준으로 재사용하는 `saved-env-view-v1`을 제안한다. 이는 수집용 환경변수 설정/정책을 변경하는 것이 아니라 새 읽기 DTO의 표기 기준이다. 승인 후 별도 불변 설정으로 두고 버전을 응답에 포함하며 원래 연구/종합 정책과 연결하지 않는다.

|freshness/표시|조건과 해석|
|---|---|
|WITHIN_REFERENCE_AGE|기존240/120분 참고 나이 이내. “참고 기간 이내·현재 제공 여부 미확인”으로 표시하고 최신/안전 배지로 쓰지 않음|
|STALE|기상 issuedAt 나이240분 초과 또는 대기 observedAt 나이120분 초과. “오래된 저장 자료”와 경과 시간 표시|
|UNKNOWN|기준/시각을 확인할 수 없음. 유효/안전으로 해석하지 않음|
|INVALID_TIME|발표/관측/수집 시각이 조회 기준보다 미래 등 불일치. 시각 오류 안내, 현재 참고값으로 사용하지 않음|
|SAMPLE_NOT_CURRENT|샘플 자료. 현재 실제 자료의 신선도/안전 기준에 사용하지 않음|

기상은 로컬 달력 계산의 expectedIssuedAt(기존 ForecastTime.latestIssue/readAt·10분)도 제공할 수 있다. 최신 저장 발표가 예상 발표보다 이전이면 더 최근 발표가 저장돼 있지 않음을 알린다. 이를 공급원의 현재 실제 발표/가용성 확인으로 주장하지 않는다. stale/결측 행을 과거 정상값으로 숨겨 대체하지 않는다. 최근 수집했더라도 관측 자체가 오래되면 오래된 자료다.

## 화면 동작과 기본 시각 문제

기존 공통 Axios→API 모듈→Controller hook→View/컴포넌트를 유지한다. 실제 상세 진입/날짜·시각 변경/“저장 자료 다시 읽기”는 새 GET만 호출한다. 주기 자동조회·수집 버튼·스냅샷 갱신·분석/일정 저장 동작은 추가하지 않는다. useResource의 key/취소/이전 응답 차단과 mode/id/구간 검증을 유지한다.

기본 선택10시가 저장된 최신 발표의 예보 구간 밖이면 기상 배열이 비어 있을 수 있다. D3-C에서 확인한 저장 기상 시작은12/15 15시였다. 날짜/시각을 몰래 바꾸거나 다른 발표를 보여주지 않고 **“선택 시간대 저장 예보 없음”·저장 범위 안내·“저장 예보 시작 시각 보기” 버튼**을 제공하는 안이다. 사용자가 누를 때만 AppContext의 조회 날짜/시각을 가용 시작으로 바꾼다. 이는 일정 생성/변경이 아니다.

기상 표는 기온°C·습도%·풍속m/s·강수량mm·강수확률%와 각 시각/출처를 표시한다. null은미확인, 강수량/풍속의 정성·미제공을0으로 바꾸지 않는다. 참고 대기는 PM10/PM2.5 µg/m³·관측소·관측/수집 시각과 “선택한 미래 방문 시점의 대기질 아님”을 함께 표시한다. DB에 원래 플래그 사유가 없으면 상세 원인을 만들어 설명하지 않는다.

## 변경 예정 파일

|영역|파일과 변경|
|---|---|
|Backend 신규|dto/SavedEnvironmentDto.java, service/SavedEnvironmentService.java, config/SavedEnvironmentReferencePolicy.java — 기존 DB 읽기/버전 있는 표기 기준·DTO|
|Backend 기존|controller/ForestController.java, repository/WeatherForecastRepository.java, repository/AirQualityRepository.java — 새 GET 연결·최신 발표/관측/범위의 제한 조회|
|Frontend 신규|src/api/environmentApi.ts, src/components/SavedEnvironmentPanel.tsx — 공통 Axios/응답 검증·실제 저장 자료 패널|
|Frontend 기존|src/models/domain.ts, src/controllers/useForestDetailController.ts, src/views/ForestDetailView.tsx, 필요 시 src/utils/format.ts — 실제 상세 조회 전환/경과·사유/가용 시각 표시|
|읽기 경계|frontend/vite.readonly.config.ts — 새 GET만 허용. 기존 쓰기/수집 차단 유지|
|문서|API_SPEC_SAVED_ENVIRONMENT.md 신규 addendum·결과/PROGRESS/VERIFICATION·실행 안내, 필요 시 API_SPEC.md에 승인된 확장 링크|

기존 run_readonly_demo.py의 공급원 키/신선도 제외·기동/종료/자동 비활성 전제는 유지한다. 시작 때의 기존 실제 분석3건은 조기 UNAVAILABLE을 확인하는 읽기 전제 검사이고 UI의 새 저장 조회와 구분한다. API 본문은 새 저장 전용 응답으로 반환하며 기존 AnalysisSlot을 위조하지 않는다. 신규 의존성·DDL/마이그레이션·계정/SSL·.env/연구식/가중치·매핑 변경은 없다.

## 구현 승인 후 수동 확인

1. 고정 Gradle8.14.3 캐시의 offline bootJar(-x test)와 기존 Frontend build. 사용자 Wrapper/bin·기존 프로세스를 보존한다. 산출물 잠금/포트 점유는 강제 해제하지 않고 별도 산출물/제한 세션으로 확인한다.
2. 기존 .env DB 계정·승인된 개발 SSL 예외로 읽기 확인만 수행한다. 공급원 키/수집 신선도는 주입하지 않고 자동 모니터링은false다. 실제3곳 저장 자료의 새 GET·잘못된 입력/교차모드·저장 구간 밖/자료 없음 응답을 확인한다.
3. ID3의 선택 컬럼/ID 지문을 전후 읽기 비교해 새 행/변경 없음 확인. 다른 테이블 전체 불변 감사로 확대하지 않는다. 새 Service가 수집/계산/Store를 의존하지 않는 정적 경계도 대조한다.
4. 실제 상세에서 새 GET만 나가는지, 환경값/출처/KST 시각·오래됨/결측·가용 시각 이동 버튼·재읽기·좁은 폭을 확인한다. 예외/늦은 응답·모드 변경 사례는 임시 응답 경계로 확인할 수 있고 주입 사실을 기록한다. DB에 가짜/오래된 행을 쓰지 않는다.
5. 샘플 모드/기존 지도/비교 경계와 연구/종합 미산출·안전 미확인을 유지한다. 시작/종료 비활성·소유 프로세스 정리를 확인하고 실행한 실제 결과만 남긴다. 자동 테스트/스타일 검사는 추가하지 않는다.

## 다음 승인 카드

**제안:** 위 저장 전용 GET/표기 기준(saved-env-view-v1)·실제 상세 패널/가용 시간 이동·GET 경계를 구현하고, 오프라인 빌드·기존3곳 DB SELECT/API·수동 화면 확인과 ID3 전후 지문/종료를 수행한다. API 계약은 원본v1.2를 보존한 확장으로 기록한다. 실제 환경 수집/스냅샷 INSERT·분석/LLM/일정 쓰기·목록/비교 수치 확대·자동 활성화는 제외한다.

이번은 **계획만 완료**했고 이 카드의 구현/새 API/서버/DB 확인은 아직 실행하지 않았다. DRAFT 실제 연구 UNAVAILABLE·미래 대기질 없는 종합null·안전UNKNOWN·자료요청/Drive 보류는 유지한다. 문서만 GitHub 일반 push/원격 대조와 비밀값 제외 로컬 소스 ZIP/manifest로 보관한다.
