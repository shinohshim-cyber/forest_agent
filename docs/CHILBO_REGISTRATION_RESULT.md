# 칠보산 실제 등록·목록/지도 사후 확인

2026-12-14 KST | **REGISTERED_AND_MAP_VERIFIED / 자동 모니터링 비활성**

직전 [읽기 점검·구체 등록 승인안](CHILBO_REGISTRATION_PREFLIGHT.md)에 대한 사용자의 후속 진행 지시를 SQL10 실제1행 등록과 사후 확인 승인으로 적용했다. 기준 main은 `52a1079a53362e04a27654ef1ee6e4f04fe7701e`이며 기존 사용자 `.gitignore` 변경만 있는 시작 상태였다. SQL·소스·계정/환경·연구 정책은 변경하지 않았다.

## DB 등록

기존 `.env`의 계정과 승인된 개발용 disable 예외로 전용 실행기의 ApplyApprovedSql10를 명시 실행했다. 원문 예외·자격정보는 출력/저장하지 않았다. 고정 대상은 svc.sel3.cloudtype.app:31579/forest_agent다.

[SQL10](../database/place_registration/10_insert_chilbo_representative_point.sql)의 SHA256 `fadc7c893ff7f470d3865262431c305962ca49dd0838cdf05bde6c8e4862cb02`를 검증했다. 15:33:34 KST에 종료0/APPLIED_AND_VERIFIED로 완료했다. DB/SSL·forests 구조·SELECT/INSERT/identity 시퀀스 USAGE 검사, 잠금 후 기존 실제2/샘플1·중복0 및 커밋 전 검증을 통과했다.

|항목|실제 결과|
|---|---|
|등록|칠보산 새1행, DB 할당 ID3. 위도37.260598/경도126.932081, 실제 모드|
|결측/출처|주소·운영·원본 갱신NULL, 공식 배포지도 URL. ID/created_at은 DB 기본값|
|커밋/사후|commitAcknowledged=true·freshConnectionVerified=true, 새 연결에서 실제3/샘플1과 신규 행 검증|
|기존 행|ID1/2/900001 전체 행을 전후 비교해 preservedRowsUnchanged=true. 등록 전 지문은 읽기 점검의 `af18e5e6f9465ad65cc02990a3099f676a5c2203301091054761b31e170ebdd8`와 일치|

SQL10/manifest 원본의 “실행 미승인/미실행” 주석은 검토 초안 작성 당시 이력이다. 이번 승인/실행 사실은 이 결과와 [정제 보고](chilbo_registration_verification.json)로 기록하며 원본/해시는 변경하지 않았다. 동일 SQL을 재실행할 권한이나 필요가 생긴 것은 아니다. 실제3곳 상태에서는 기존2곳 전제조건이 맞지 않으므로 다시 실행하지 않는다.

## API·목록·지도 수동 확인

Spring db 프로필은 validate·SQL 초기화 never·자동 모니터링/제안 false로 기동했다. 새 공통 토큰은 자식 환경에서만 사용하고 공급원 자격정보를 전달하지 않았다. FastAPI/LLM은 기동하지 않았다. Vite의 임시 GET 허용목록은 목록/health/monitoring만 통과시키고 환경·분석/일정 요청을 차단했다. 제품 코드/설정은 수정하지 않았다.

|확인|실제 결과|
|---|---|
|실제 목록 GET|HTTP200, 총3·ID1/2/3·광교산/노적봉/칠보산|
|raw 상세 GET /forests/3|HTTP200, 정상 좌표·주소/운영/갱신NULL·speciesVersion/수종비율/분석반경/출처NULL. 상세 화면·forecast는 호출하지 않음|
|샘플 목록 GET|HTTP200, 총1·ID900001 분리 유지|
|브라우저|127.0.0.1:5173/forests에서 실제3곳 안내·목록·지도 타일/마커3개. 마커의 접근성 이름도 세 장소와 일치|
|칠보산 선택|칠보산 마커 클릭 후 칠보산 카드 지도선택=true·선택 테두리 확인. 주소/운영/갱신/안전은 미확인 표시|
|브라우저 API 경계|GET /forests 1건/200만 전달. 환경/AI·일정·상세 화면 호출 없음|
|자동 상태|시작/종료 enabled/executionAllowed/timerRegistered=false, trial DISABLED·cyclesStarted/httpAttempts/각 예약행0|
|종료|이번 생성 탭 닫음, 소유 Spring15352/Vite4876 종료·18081/5173 포트 해제. 부모 환경/보호파일·모니터링 상태 디렉터리 존재 여부 보존, 자식 로그 토큰 검출 없음|

![실제3곳 지도 타일·마커](chilbo_registration_map.jpg)

[칠보산 선택·목록 전체 화면](chilbo_registration_selected.jpg)도 보관한다. 접근성 마커 링크는 layout 객체가 없어 직접 클릭되지 않았고, 새 스크린샷에서 확인한 마커를 좌표로 클릭해 선택 결과를 검증했다. 이를 제품 오류로 변경하지 않았다.

이번에는 다른 개발 Origin·새 viewport/모바일 크기 변경·접기/샘플 UI를 다시 확인하지 않았다. 과거 지도 재확인 결과와 이번 결과를 구분한다. 연구 모델 DRAFT·실제 계산 UNAVAILABLE, 안전UNKNOWN과 미래 대기질 없는 종합null 정책은 유지하며 실제 계산 성공/안전한 방문을 주장하지 않는다.

SQL10의1행 외 DDL/권한/시퀀스 재설정·스냅샷 수집·일정ID12/제안/알림 쓰기·전체 DB 감사는 수행하지 않았다. 기존2곳/샘플 보존은 forests 행 비교의 결과이며 전체 DB 불변 감사로 확대하지 않는다. 빌드/자동 테스트/스타일 검사는 새로 실행하지 않았다.

## 남은 항목·다음 후보

초기5곳 중 실제3곳 등록을 완료했고 부곡·대부도2곳은 대표점/필지 근거 부족으로 미등록이다. 다음 권고는 이2곳의 공식 대표점·공간자료 추가 검토안이다. 새 장소 INSERT·칠보 환경 매핑/수집·연구 운영·자동 활성화는 별도 승인 범위이며 이번에 시작하지 않는다.

## GitHub 확인

지정 origin을 로컬 대조하고 이번 결과 문서/이미지만 로컬 커밋한다. 사용자 `.gitignore`는 제외한다. 기존 원격 전송 거절에 따라 fetch/push·원격 최신 조회는 하지 않는다.

## Google Drive 백업

커밋 ID와 제외 경로/비밀값 검사를 기록한 소스 ZIP/manifest를 로컬 backups에 보관한다. DB 덤프/실제DB 복원 백업이 아니다. 기존 업로드 거절을 유지하며 수동 업로드 목적지는 [지정 Drive 폴더](https://drive.google.com/drive/folders/1nqOwBMQnK2nAjqvzuVJpAsEZ_VRK-D0Z)다.
