# D3-C — 칠보산 수동 환경 수집·저장·중복 확인 결과

2026-12-15 KST | **COLLECTED_DUPLICATES_VERIFIED / 자동 모니터링 비활성**

사용자가 [구체 실행 계획/승인 카드](D3C_MANUAL_COLLECTION_PLAN.md) 다음 작업을 요청해 칠보산 ID3 전용 실행기 구현·DB 없는 확인·최초/조건부 중복 수집·스냅샷 INSERT 확인을 승인한 것으로 적용했다. 시작 main은 `18db469`다. 기존 사용자 .gitignore/Wrapper 변경·backend/bin과 기존 서버 프로세스를 보존하고 커밋에서 제외한다.

## 구현·실행 범위

- [Java 수동 진입점](../backend/src/main/java/com/forestagent/utils/ManualEnvironmentCollection.java): ID3/실제 모드·대표점·59,120/호매실·매핑/정책·전용 DB를 고정 검증하고 기존 WeatherService/AirQualityService/EnvironmentStore를 재사용한다. WebApplicationType.NONE/db·validate·SQL 초기화never·자동 설정false로 실행한다. 계산/AI/다른 장소/일정은 호출하지 않는다.
- [PowerShell 실행기](../scripts/Invoke-ManualEnvironmentCollection.ps1): 기본 미실행, DB 없는 Validate, 명시 Collect, DB 읽기 전용 Inspect를 구분한다. .env의 허용 DB/KMA/Air 키만 해당 모드의 자식에게 전달하고 부모/영구 환경은 바꾸지 않는다. 기존 개발 SSL disable을 명시했다. 모니터링/R2 예산을 호출하지 않으며 수동 공급원 호출 상한은 고정한 기존 Client 소스에서 도출한다.
- 계획의 Client/Service/매핑 소스 해시와 JAR 리소스를 확인한 뒤에만 실행한다. 초기/중복 Service 호출은 공급원마다 최대2회·코드상 물리 HTTP 최대44회·자식180초 상한이다. 실제 물리 HTTP 횟수는 계측하지 않았고 모니터링 HTTP0과 구분한다.
- 기존 서버/JAR를 덮어쓰지 않도록 `.runtime/d3c-package/forest-agent-0.1.0.jar`를 고정 캐시 Gradle8.14.3 offline bootJar(-x test)로 빌드했다. 새 의존성/자동 테스트/스타일 검사는 없다. 초기 임시 init 파일 준비 누락으로 한 차례 실패한 뒤 파일을 준비해 빌드에 성공했다.

## 실제 수집과 별도 읽기 확인

|항목|실제 결과|
|---|---|
|대상|실제ID3·칠보산·격자59,120·호매실·public-env-20261215-chilbo-v1|
|선택 구간|2026-12-15 14:00~17:00 KST, 응답 기상2슬롯. 저장은 받은 전체 예보66행|
|기상|KMA_VILAGE_FCST·14:00 KST 발표, 저장 fetched_at14:25:06.587479 KST|
|대기|AIRKOREA_STATION·호매실·14:00 KST 관측, 저장 fetched_at14:25:06.993755 KST. PM10/PM2.5 값 제공 확인|
|ID3 사전/최초 저장|기상0/대기0 → 기상66/대기1|
|같은 조건 재조회|기상·대기 Service 최초/중복 각각1회씩, 총각2회. 66/1행과 선택한 값/ID 지문 유지|
|독립 읽기|다른 Spring context의 Inspect에서도66/1·동일 지문·DB 관측소 호매실. 신규 행0·기상/대기 Service 호출0|
|자동 상태|수집/별도 읽기 각각 시작/종료 enabled/executionAllowed/timerRegistered=false·trial DISABLED·cycle/HTTP/예약행0|
|정리|두 context 닫힘·두 자식 프로세스 종료 확인, 부모 환경/보호파일 불변|

[정제 결과](d3c_collection_verification.json)에 수집 전/후/중복/독립 읽기 지문과 실제 저장 행의 출처/시각을 기록했다. 모니터링 카운터0은 자동 실행 범위의 사실이며 실제 수동 공급원 요청0을 의미하지 않는다. 사전 ID3 스냅샷은0행이었고 전체 DB/다른 장소의 불변 감사를 수행하지 않았다. 대상 고정 코드로 다른 장소를 수집하지 않았다.

## 보고서 인코딩 수정

첫 수집 보고서에서 Windows 표준 출력 인코딩으로 관측소명이 깨졌다. 실행 중 Java의 실제 대상 검증·같은 행/ID 확인은 통과했으므로 수집을 반복하지 않았다. 보고서만 ASCII JSON escape로 출력하도록 Java/PowerShell을 수정·재빌드했다. 행 지문 계산용 직렬화는 유지했다.

수정 후 공급원 키/신선도를 전달하지 않는 Inspect만 실행해 DB의 호매실·관측/수집 시각과 수집 직후 지문 일치를 확인했다. 정제 문서의 관측소명은 이 DB 읽기 결과이며 깨진 원문을 정상 원문으로 가장하지 않는다. 원래 보고서는 .runtime에 보존하고 공개 산출물에는 오류 사실과 확인한 결과를 구분한다.

## 수동 확인/한계

기본 미리보기 NOT_EXECUTED·환경파일을 넣은 미리보기 INPUT_REJECTED·환경파일 없는 Collect 거부/자식 미기동·Java의 다른 대상 인자 ARGUMENT_REJECTED/DB 미접속·Validate의 실제 JAR main 미실행 결과와 종료를 확인했다. PowerShell 구문 오류0·최종 오프라인 빌드 성공이다. 실제 API 오류를 만들거나 추가 공급원 요청으로 재시험하지 않았다.

이번 결과는 **칠보산 환경 스냅샷 수집·저장·중복 방지**까지다. 현재 읽기 시연에 이 저장 자료를 보여주는 API/화면은 추가하지 않았다. 실제 연구 DRAFT/수종 결측·미래 대기질 없는 종합null·안전UNKNOWN·일정ID12/제안/알림 제한은 유지한다. FastAPI/LLM·분석/대화 로그 저장·DDL/계정/기존 SSL 정책 변경·자동 모니터링 활성화는 하지 않았다. 자료요청·Drive 업로드 보류와 사용자 작업도 유지한다.

## 실행 안내와 다음 범위

아래는 재사용 방법이다. **Collect는 외부 요청과 INSERT를 수행하므로 완료한 이번 실행을 자동 재수집할 지시로 사용하지 않는다.**

```powershell
# 기본 미실행 / DB 없는 JAR 확인
pwsh -NoProfile -File scripts/Invoke-ManualEnvironmentCollection.ps1
pwsh -NoProfile -File scripts/Invoke-ManualEnvironmentCollection.ps1 -Mode Validate -JarFile .runtime/d3c-package/forest-agent-0.1.0.jar
# 별도 승인된 수집 또는 읽기 확인에 사용할 형식
pwsh -NoProfile -File scripts/Invoke-ManualEnvironmentCollection.ps1 -Mode Collect -EnvFile .env -SslMode disable -JarFile .runtime/d3c-package/forest-agent-0.1.0.jar
pwsh -NoProfile -File scripts/Invoke-ManualEnvironmentCollection.ps1 -Mode Inspect -EnvFile .env -SslMode disable -JarFile .runtime/d3c-package/forest-agent-0.1.0.jar
```

정상 프로젝트 빌드에도 새 Java 진입점이 포함된다. 기본 JAR가 아직 이전 빌드라면 COLLECTION_JAR_BUILD_REQUIRED로 차단하므로 이번에는 위 별도 수집용 산출물을 명시했다. 기존 웹 시연 JAR는 변경/종료하지 않았다. 소스 백업에 빌드 JAR·.env는 포함하지 않는다.

다음은 **저장된 환경 자료를 새 수집/분석 쓰기 없이 읽어 화면에 표시하는 범위의 계획**이다. 출처/관측·수집 시각/오래됨·결측과 참고 관측 한계를 분리하고 연구/안전 제한을 유지해야 한다. 이번에 UI 연결을 자동 진행하지 않는다.

승인된 소스/문서만 검토·커밋·기존 GitHub main 일반 push/원격 일치를 확인한다. 비밀값 제외 로컬 소스 ZIP/manifest에 커밋 ID를 기록하며 Drive 업로드 보류를 유지한다.
