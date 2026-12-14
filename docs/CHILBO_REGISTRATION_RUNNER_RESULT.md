# SQL10 전용 실행기 구현·DB 없는 확인 결과

후속 상태(2026-12-14): 사용자 승인으로 [DB 읽기 사전 점검](CHILBO_REGISTRATION_PREFLIGHT.md)을 수행해 INSPECTED/실제2·샘플1·칠보 후보0을 확인했다. 아래 DB 읽기 미실행 표현은 실행기 구현 당시 이력이다. 실제 등록·환경 수집·자동 활성화는 계속 미실행이다.

2026-12-14 KST | **IMPLEMENTED_DB_FREE_VERIFIED / 실제 DB 실행 미승인·미실행**

사용자의 후속 진행 지시를 직전에 제시한 [실행기 계획](CHILBO_REGISTRATION_RUNNER_PLAN.md)의 소스 구현·빌드·DB 없는 확인 승인으로 적용했다. 실제 DB 연결/등록·환경 수집 금지와 자동 모니터링 비활성은 유지했다. 기준 커밋은 `8d9e9739566f0be26db15f46b2fd1fe5663c083e`이다.

## 구현

- [Java 유지보수 CLI](../backend/src/main/java/com/forestagent/utils/ChilboRegistration.java): 기본 preview는 SQL10/manifest의 고정 SHA256만 확인하며 DB 환경변수·JDBC를 사용하지 않는다. SpringApplication·서버·Scheduler를 시작하지 않는다.
- [PowerShell 실행기](../scripts/Invoke-ChilboRegistration.ps1): PowerShell 7 이상 필요. 기본 Preview는 EnvFile/SslMode 입력을 파일 읽기 전에 거부한다. 자식 환경은 OS 허용목록으로 새로 구성하고 DB·공급원·LLM·모니터링 변수와 JVM 주입 옵션을 전달하지 않는다.
- 추후 명시 실행할 Inspect/ApplyApprovedSql10 코드는 준비했다. 이 분기에서만 DB 허용목록과 선택한 EnvFile을 리터럴로 읽고 자식 환경에 전달한다. 부모 환경은 수정하지 않으며 비밀값·원문 예외·stderr는 출력하지 않는다.
- 실제 모드의 코드에는 지정 host/port/DB·명시 SSL 검증, forests 열/기본값·RLS/트리거/규칙/필요 권한 확인과 관련 행 한정 읽기를 넣었다. 전체 DB 감사는 수행하지 않는다. 예상 실제2/샘플1·보존ID1/2/900001에서 다르면 중단한다.
- 등록 분기는 JDBC가 트랜잭션을 소유한다. 해시 고정 SQL의 외곽 BEGIN/COMMIT만 제거하고 DO 블록은 분할하지 않는다. 잠금 후 기존 행 전체 비교·SQL10·커밋 전 검증·새 연결 사후 확인을 수행하도록 작성했다. ID를 강제하거나 시퀀스를 복구하지 않는다.
- 커밋 이전 오류는 rollback 결과를 구분한다. 커밋 응답 불명확은 COMMIT_OUTCOME_UNKNOWN, 커밋 후 재조회 실패는 COMMITTED_VERIFICATION_FAILED로 구분하고 자동 재시도하지 않는다. 실행기 제한시간은 120초이며 등록 자식 결과를 잃으면 UNKNOWN_INSPECT_BEFORE_RETRY로 보고한다.

SQL10 SHA256은 `fadc7c893ff7f470d3865262431c305962ca49dd0838cdf05bde6c8e4862cb02`로 고정했다. 원본 SQL10/manifest·SQL08/기존 실행기·환경/계정/연구/모니터링 설정은 변경하지 않았다. 읽기/등록 코드가 있다는 사실은 실행 승인을 뜻하지 않는다.

## 실제 수동 확인

[정제 실행 결과](chilbo_runner_verification.json)에 명령별 종료 코드와 CLI 보고를 보관했다. 자동 테스트·스타일 검사·새 의존성은 추가하지 않았다.

|확인|실제 결과|
|---|---|
|오프라인 bootJar -x test|Java21/Spring Boot3.5.16/Gradle8.14.3 컴파일·패키징 성공. 변경 후 최종 빌드 성공|
|Wrapper 기본/명시 Preview, Java 기본|3건 모두 종료0/PREVIEW_VERIFIED. DB 자격정보 읽기·연결·변경·커밋·애플리케이션·모니터링 시작 false|
|Preview에 존재하지 않는 EnvFile / SslMode 지정|2건 모두 종료1/PREVIEW_DB_INPUT_REJECTED, 자식 시작 false. 환경파일 읽기 없음|
|Java 알 수 없는 모드 / 초과 인자|2건 모두 종료1/MODE_REJECTED·ARGUMENTS_REJECTED. DB 연결 미시도|
|SQL 누락 / 임시 SQL 변조 / 임시 manifest 변조|3건 모두 종료1/SQL_FILE_REQUIRED·SQL_HASH_MISMATCH·MANIFEST_MISMATCH. DB 연결 미시도|

오류 재현은 `.runtime/chilbo-runner-check`의 SQL 전용 복사본만 사용했다. 원본 SQL·환경파일은 수정하지 않았다. Wrapper의 첫 실행은 PATH의 Java 검색 결과가 여러 개여서 자식 시작 전에 실패했다. 첫 Application 경로를 선택하도록 수정한 뒤 기본/명시 Preview를 재실행해 통과했다. 직접 Java 명령의 JVM 옵션도 PowerShell에서 따옴표로 전달해 확인했다.

다음 두 명령은 DB 없는 미리보기의 수동 재현 절차다. 첫 명령은 기존 로컬 Gradle 캐시가 필요하다. `.env`를 자동 로딩하지 않는다.

```powershell
$env:GRADLE_USER_HOME = 'D:\Projects\forest_agent\.runtime\gradle'
./backend/gradlew.bat -p backend bootJar -x test --offline
pwsh -NoProfile -File scripts/Invoke-ChilboRegistration.ps1
```

위 결과는 DB 문법·실제 권한/스키마·트랜잭션·등록 성공을 검증하지 않는다. Inspect/ApplyApprovedSql10는 실제/모의 DB 어느 쪽에도 호출하지 않았다. Java와 Wrapper는 분기 검토·컴파일까지 확인했고 live 환경파일 처리·JDBC·커밋 실패/네트워크 단절·timeout 분기는 미실행이다. 실제 DB 현재 행수·일정ID12·자동 상태 API·3번째 지도 마커도 재조회하지 않았다.

## 다음 승인 범위

권고하는 다음 작업은 **SQL10 전용 읽기 사전 점검만**이다. 기존 `.env`의 DB 허용목록·승인된 SSL 예외를 명시 사용해 지정 DB의 연결/권한/forests 스키마와 기존 실제2곳·샘플/칠보 후보만 한정 조회하고 종료한다. INSERT·환경 수집·서버/LLM·자동 활성화는 포함하지 않는다. 실행 결과가 예상과 다르면 원인을 제시하고 등록을 진행하지 않는다.

실제 등록은 이 읽기 결과와 SQL10/해시·새1행·기존행 보존·등록 후 목록/지도 확인 범위를 제시한 후 별도 승인 대상이다. 자동 모니터링은 계속 비활성이다.

## GitHub 확인

로컬 origin은 지정 GitHub 저장소와 일치한다. 승인된 변경만 로컬 커밋하고 사용자 `.gitignore`는 제외한다. 기존 원격 전송 거절을 유지해 fetch/push를 하지 않으며 원격 동기화 성공을 주장하지 않는다.

## Google Drive 백업

커밋 ID가 포함된 비밀값 제외 소스 ZIP/manifest를 로컬 `backups`에 만든다. DB 덤프/환경 복원 증거가 아니다. 기존 업로드 거절을 유지하며 [지정 Drive 폴더](https://drive.google.com/drive/folders/1nqOwBMQnK2nAjqvzuVJpAsEZ_VRK-D0Z)의 원격 백업 완료를 주장하지 않는다.
