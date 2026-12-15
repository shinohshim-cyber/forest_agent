# D3-B — 칠보산 환경 매핑 설정 반영

## 2026-12-15 후속 — 기본 JAR 재빌드 성공

사용자가 기본 JAR 재빌드를 명시 요청해 고정 Gradle8.14.3 캐시로 offline bootJar(-x test)를 실행했고25초 BUILD SUCCESSFUL로 완료했다. backend/build/libs/forest-agent-0.1.0.jar의 매핑이 소스와 바이트 일치하고 Spring Binder에서4개/기존 항목 보존을 확인했다. [정제 결과](d3b_rebuild_verification.json)를 따른다. 아래 기본 JAR 미교체/재빌드 필요 문구는 이전 작업 당시 이력이며 이번에 해소됐다. 사용자 프로세스 종료·서버 기동/DB/API·수집/저장은 하지 않았다.

2026-12-15 KST | **소스·검증용 JAR 바인딩 확인 완료 / 기존 실행 JAR 미교체 / 실제 수집 없음**

사용자가 D3-B 설정만 반영·DB 없는 확인을 승인했다. 시작 main은 `f34e08f`다. 기존 사용자 .gitignore·Gradle Wrapper 변경과 backend/bin을 보존하고 커밋에서 제외한다. 작업 중 추가된 일반 “다음 작업” 지시는 진행 중인 D3-B 마무리로 적용했으며 실제 수집/저장 권한으로 확장하지 않았다.

## 반영한 설정

|항목|ID3 설정|
|---|---|
|기상 격자|nx59 / ny120|
|참고 대기 관측소|호매실|
|매핑 버전|public-env-20261215-chilbo-v1|
|출처|https://www.data.go.kr/data/15084084/openapi.do|
|수종 버전|YAML null 유지, 실제 수종 자료 추가 없음|

[D3 근거/대표성 한계](D3_ENVIRONMENT_MAPPING_REVIEW.md)를 따른다. 기존 ID1/2/900001 값은 그대로다. 이 변경은 산림 내부 대표성·현재 관측소 가용성·연구 운영/안전을 승인하지 않는다.

새 JAR에서는 ID3도 매핑 검사를 통과하므로 수집을 막은 읽기 시연의 기대 사유가 WEATHER_MAPPING_MISSING에서 **FRESHNESS_POLICY_NOT_CONFIGURED**로 바뀐다. scripts/run_readonly_demo.py의 기대 사유를 함께 수정했다. 또한 소스와 JAR의 forest_sources.yml이 다르면 DB/서버 기동 전에 JAR_RESOURCES_OUTDATED로 중단하도록 보완했다. 공급원 키/신선도 전달·쓰기 차단·자동 비활성은 그대로다.

## DB 없는 수동 확인

- 임시 Java main에서 실제 Spring YamlPropertySourceLoader/Binder와 제품 ForestSources record를 사용했다. ApplicationContext·Web 서버·JPA/DB·외부 HTTP를 시작하지 않았다. 변경 전/후 로딩으로 총4개 매핑과 ID1/2/900001 record 동등·ID3 모든 필드를 확인했다.
- YAML의 null String은 해당 Binder 경로에서 빈 문자열로 읽혔다. 기존 ID1/2의 speciesVersion과 동일한 부재 표현이다. 초기 수동 확인의 Java null 단정은 불일치였고 실제 바인딩 값을 확인해 null/blank 부재로 판정했다. YAML/제품 변환 로직이나 연구 수종 값은 바꾸지 않았다.
- 기존 캐시의 고정 Gradle8.14.3을 직접 사용해 offline bootJar(-x test)를 수행했다. 사용자 Wrapper는 사용/수정하지 않았으며 새 의존성을 다운로드하지 않았다. 기본 JAR 덮어쓰기는 파일 잠금으로 실패했다. 별도 출력 경로의 초기 init 상대 경로도 해석 실패해 절대 경로로 수정한 후 빌드 성공했다.
- `.runtime/d3b-package/forest-agent-0.1.0.jar`의 BOOT-INF/classes/forest_sources.yml을 추출해 소스와 바이트 일치·동일 Spring Binder 로딩을 확인했다. 검증용 JAR를 실행하지 않았다. 기존 backend/build/libs JAR는 오래된 매핑이며 교체/실행/중지하지 않았다.
- 읽기 실행기 Python 구문·기본 미리보기 NOT_STARTED를 확인했다. 실제 시작 옵션·DB/브라우저/API는 실행하지 않았다. 임시 Java/Gradle 보조 파일은 .runtime에만 보관한다. 자동 테스트/스타일 검사/CI는 추가하지 않았다.

[정제 확인](d3b_mapping_verification.json)에 결과/해시/실패·한계를 기록했다. .env/.editorconfig/사용자 .gitignore/Wrapper·연구 설정은 불변이다. 작업 중 backend/bin/main/forest_sources.yml에도 같은 설정 복사본이 반영됐으나 직접 수정/스테이징하지 않았다. 사용자 프로세스를 종료하거나 해당 폴더를 정리하지 않았다.

## 실행 서버 반영은 아직 안 함

이미 실행 중인 서버는 재시작 전 설정을 그대로 사용한다. 이번 단계는 DB/서비스 기동을 제외했으므로 그 서버를 멈추거나 새 설정으로 기동하지 않았다. 기본 JAR는 파일 잠금 때문에 갱신되지 않았으며, 새 소스에 기존 JAR를 섞으면 읽기 실행기가 안전하게 중단한다.

운영자가 **자신이 실행한 콘솔에서 Enter로 종료한 후** 정상 출력 경로로 다시 빌드해야 현재 소스가 적용된다. 이 PC의 기존 고정 캐시를 쓰는 빌드 예시는 다음과 같다. 잠금 해제 후 수행할 안내이며 이번에 아래 기본 경로 빌드 성공/서버 재기동을 주장하지 않는다.

```powershell
Set-Location D:\Projects\forest_agent
& '.\.runtime\gradle\wrapper\dists\gradle-8.14.3-bin\cv11ve7ro1n3o1j4so8xd9n66\gradle-8.14.3\bin\gradle.bat' -p backend -g D:/Projects/forest_agent/.runtime/gradle --offline --no-daemon bootJar -x test
```

개인 로컬 Wrapper 변경은 기존 작업이라 자동 복구/업그레이드하지 않았다. 서버를 재기동하더라도 수집 키/신선도를 넣지 않는 읽기 시연에서는 실제 기상·대기/피톤치드 값이 생기는 것이 아니라 신선도 정책 미설정 안내가 나온다.

## 다음 범위

다음은 D3-C **수동 환경 수집 실행 계획·승인 사항 정리**다. 대상 ID3, 공급원 조회/페이지·재시도와 스냅샷 저장 영향, 시작/종료·중복 방지 확인을 먼저 구체화한 뒤 실제 조회/INSERT를 별도 승인한다. 이번 작업을 실제 수집/저장 승인으로 사용하지 않는다. DRAFT 실제 UNAVAILABLE·미래 대기질 없는 종합null·안전UNKNOWN·일정ID12/연구/계정·자동 모니터링 비활성과 자료요청/Drive 업로드 보류는 유지한다.

승인된 설정/실행기·문서만 커밋·기존 GitHub main 일반 push/원격 대조·비밀값 제외 로컬 소스 ZIP/manifest로 보관한다. 검증용 JAR는 로컬 빌드 산출물이며 소스 백업이나 Drive에 포함하지 않는다.
