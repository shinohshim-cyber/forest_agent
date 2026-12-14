# SQL10 전용 DB 읽기 사전 점검 결과

후속 승인·실행(2026-12-14): [칠보산 등록 결과](CHILBO_REGISTRATION_RESULT.md)에서 SQL10 신규1행·ID3·기존행 보존·새 연결/목록/raw 상세/지도3마커 확인을 완료했다. 아래 등록 미승인/미실행은 읽기 점검 당시 이력이다. 동일 SQL 재실행은 하지 않는다.

2026-12-14 15:29:15 KST | **READ_ONLY_PREFLIGHT_PASSED / 등록 미승인·미실행**

직전 [실행기 구현 결과](CHILBO_REGISTRATION_RUNNER_RESULT.md)에서 제시한 DB 읽기 사전 점검에 대한 사용자의 후속 진행 지시를 해당 범위 승인으로 적용했다. 기준 main은 `251e75eb9c00a2afb86132f13dccc6b249dbdc90`이며 시작 시 사용자 `.gitignore` 변경만 있었다. 지정 origin을 로컬 대조했다.

## 실제 실행·결과

기존 [전용 실행기](../scripts/Invoke-ChilboRegistration.ps1)의 Inspect만 호출했다. 기존 `.env`를 명시 선택해 DB 허용목록만 자식 환경으로 전달하고, 승인된 개인 시연용 `DB_SSL_MODE=disable` 예외를 지정했다. 비밀값/원문 예외는 출력·보관하지 않았다. 부모 환경과 `.env`는 변경하지 않았다.

```powershell
pwsh -NoProfile -File scripts/Invoke-ChilboRegistration.ps1 -Mode Inspect -EnvFile .env -SslMode disable
```

[정제 결과](chilbo_preflight_verification.json)에 두 실행의 실제 보고를 기록했다. 최초 샌드박스 실행은 15:29:02 KST에 SQLState08001/종료1로 실패했다. 원문 오류를 출력하지 않았으므로 정확한 원인은 확정하지 않는다. 네트워크 제한 밖 재실행은 15:29:15 KST에 종료0/INSPECTED로 성공했다.

|확인|실제 결과·해석|
|---|---|
|대상/세션|고정 svc.sel3.cloudtype.app:31579/forest_agent 접속 성공, UTF8·Asia/Seoul 검증 통과|
|SSL|ssl=false. 기존 지정 DB의 개발용 비암호화 예외 사용, 자동 TLS 전환 없음|
|forests 구조/읽기 권한|ordinary persistent table·RLS 없음·사용자 트리거/재작성 규칙 없음·SELECT 권한, 10개 열 타입/NOT NULL·ID BY DEFAULT identity·created_at now() 검사 통과|
|기존 장소|실제2·샘플1. ID1 광교산 산림욕장/ID2 노적봉공원의 이름·좌표·실제 구분과 샘플ID900001의 존재를 검사하는 baseline 조건 통과|
|칠보 후보|이름에 칠보 포함 또는 동일 출처 URL 또는 동일 좌표37.260598/126.932081인 실제 후보0|
|기존 행 지문|관련3행 정제 JSON의 비교용 SHA256 `af18e5e6f9465ad65cc02990a3099f676a5c2203301091054761b31e170ebdd8`. 현재 읽기 기준이며 과거와 불변을 증명하는 값은 아님|
|종료|readOnlyRolledBack=true. mutation/commit/app/monitoring 시작 false, 부모 환경 수정 false|

`readyForInsert=true`는 실행기에 정의된 실제2/샘플1·기존 행·중복 조건을 읽기 시점에 충족했다는 뜻이다. Inspect는 INSERT 권한 값을 조회하지만 승인 조건으로 요구하거나 출력하지 않고, identity 시퀀스 USAGE는 조회하지 않는다. 따라서 **INSERT/시퀀스 권한·SQL10 DB 문법·실제 등록/커밋·새 연결 사후 검증은 미확인**이다. 등록 모드의 쓰기 전 권한 검사를 생략하거나 이 값을 등록 승인으로 사용하지 않는다.

이번 읽기는 forests 구조/관련 행으로 한정했다. 일정ID12·스냅샷·전체 DB·모니터링 상태 API는 조회하지 않았다. SQL10 INSERT/DDL/GRANT·시퀀스 변경·환경 수집·서버/LLM·지도 재확인을 하지 않았다. 자동 모니터링은 비활성 설정을 유지했고 새 타이머를 시작하지 않았다. 기존 소스/SQL/manifest/계정/환경/연구 설정은 보존했다. 빌드·자동 테스트·스타일 검사는 새로 실행하지 않았다.

## 다음 작업의 구체 승인 범위

다음 후보는 **SQL10 칠보산 실제1행 등록과 등록 사후 확인**이다. AGENTS의 “사용자 승인된 단계만 수행”, “다음 단계는 별도 승인”에 따라 이번 읽기 승인에 포함하지 않는다.

|항목|승인할 구체 범위|
|---|---|
|고정 SQL|[SQL10](../database/place_registration/10_insert_chilbo_representative_point.sql), SHA256 `fadc7c893ff7f470d3865262431c305962ca49dd0838cdf05bde6c8e4862cb02`. 원본 변경 없음|
|새 행|칠보산, 위도37.260598/경도126.932081, 실제 모드. 주소·운영·원본 갱신NULL, 공식 배포지도 source_url. ID/created_at은 DB 기본값|
|실행 전|기존 `.env` 계정·명시 SSL 예외, 고정 DB/스키마·INSERT/시퀀스 권한 및 잠금 후 기존2/샘플1·후보0 재검사. 예상 밖이면 중단하고 SQL/권한을 임의 변경하지 않음|
|변경/검증|신규1행 INSERT만, 기존 ID1/2/900001 전체 행 보존 비교, 커밋 전 검증과 새 연결 재조회. 실패/커밋 결과 불명확은 상태를 구분하고 자동 재시도하지 않음|
|목록/지도|필요한 Spring/Frontend만 명시 비활성 환경으로 기동해 목록·raw 상세 GET과 지도 실제3마커 확인. 환경을 수집하는 상세 화면/forecast·AI·일정 기능은 호출하지 않음|
|종료/기록|이번에 시작한 프로세스만 종료, PROGRESS/VERIFICATION 갱신·승인 파일만 커밋·비밀값 제외 로컬 소스 백업|

이 승인안에도 환경 수집/환경 매핑·계정/키/연구 정책 변경·일정/제안/알림 쓰기·자동 모니터링 활성화는 포함하지 않는다. 아직 실제 등록·기동·지도 확인을 수행하지 않았다.

## GitHub 확인

지정 origin을 로컬에서 확인했다. 결과 문서만 로컬 커밋하며 기존 사용자 `.gitignore`는 제외한다. 기존 원격 전송 거절에 따라 fetch/push는 하지 않았다. 원격 동기화 상태는 새로 확인하지 않았다.

## Google Drive 백업

커밋 ID를 포함한 비밀값 제외 소스 ZIP/manifest를 로컬 `backups`에 보관한다. 기존 업로드 거절을 유지하며 원격 백업 성공을 주장하지 않는다. 수동 업로드 목적지는 [지정 Drive 폴더](https://drive.google.com/drive/folders/1nqOwBMQnK2nAjqvzuVJpAsEZ_VRK-D0Z)다. 이 백업은 DB 덤프가 아니다.
