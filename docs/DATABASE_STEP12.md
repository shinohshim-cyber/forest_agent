# STEP12 샘플 등록·저장 확인

2026-12-10 KST | SQL09 적용 및 샘플 AVAILABLE 저장·재사용 수동 확인

## 승인과 단일 실행

SAMPLE_DATA_STEP12_REVIEW의7행/샘플 매핑 제시 후 사용자의 진행 지시로 해당 범위를 승인받았다. 지정 svc.sel3.cloudtype.app:31579/forest_agent/public, 기존 .env 계정·비밀번호·명시 SSL disable 개발 예외를 사용했다. 새 DB/스키마/테이블·역할/권한·모델 상태 변경은 없다.

SQL09 SHA256은 `13fa04627ea7179f027cadeabdbecc01190f465af4681751749fee46ff1f2b7e`다. 원문/해시·기존 SQL을 보존했다. SQL의 최초 PROPOSED 주석은 당시 상태이며, 이 문서와 실행 기록의 적용 완료 상태를 따른다. **SQL09/SQL08/스키마 적용 옵션 재실행 금지.**

SampleRegistration은 고정 파일/해시/명시 모드/전용 대상/SSL·13테이블·실제2곳·DRAFT 모델·INSERT 권한·샘플0·예약 ID 미점유를 확인한다. 실행은 승인 파일 전체1회뿐이며 임의 SQL/경로·재시도/UPSERT/시퀀스 수정은 받지 않는다. 파일의 BEGIN/잠금/30초 예산/사후 검사/COMMIT을 유지하고 이후 새 읽기 연결에서7행 값·모드/버전과13테이블 증가량, 실제 원천 개수/모델 구성 지문 유지를 검증한다. 오류 시 원문 대신 정제된 상태/SQLSTATE만 남기고 결과 확인 전 재시도하지 않는다.

10:54:33 KST INSPECTED_EMPTY →10:54:48 APPLIED_AND_VERIFIED였다. 샘플 산림ID900001/수종900301·900302/예보900101~900103/관측900201이 등록됐다. 모두 가상 자료이며 수종의 모드는 연결된 샘플 산림으로 구분한다. actual ID1·2와 그 수종/관측소·격자는 변경하지 않았다.

## 모드와 매핑

활성 forest_sources.yml에는 ID900001의 speciesVersion/mappingVersion=step12-sample-v1과 프로젝트 출처 URL만 추가했다. nx/ny/stationName은NULL, 실제 ID1/2 및 public-env-20261209-v1 연결은 유지한다. 샘플 조회는 기존 DB 분기만 사용하며 공공 API 키 없는 검증에서 정상 조회/분석을 확인했다.

실제 목록2·샘플 목록1, 서로 반대 모드 ID 조회404를 확인했다. 모델은 DRAFT이며 실제2곳의 분석2행은 UNAVAILABLE/농도·점수null로 유지된다. 샘플 추가를 실제 초기5곳 확보로 세지 않는다.

## 개수 변화

|테이블|SQL 직전|7행 등록 후|API/노드 확인 후|
|---|---:|---:|---:|
|forests|2|3 (실제2/샘플1)|3|
|forest_species|0|2 (샘플)|2|
|weather_forecasts|204|207 (샘플3 추가)|207|
|air_quality|3|4 (샘플1 추가)|4|
|phytoncide_models|1 DRAFT|1 DRAFT|1 DRAFT|
|phytoncide_indices|2 실제 UNAVAILABLE|2|5 (샘플 AVAILABLE3)|
|visit_scores|2 실제 UNAVAILABLE|2|8 (샘플 UNAVAILABLE6)|
|chat_sessions|4|4|5|
|chat_messages|11|11|12|
|agent_execution_logs|9|9|10|
|visit_plans/plan_recommendations/notifications|각0|각0|각0|

API 과정의 새 샘플 세션/메시지/실패 로그1행은 실제 LLM 추천 요청에서 생성됐다. 읽기·계산·정렬 노드의 별도 수동 확인은 DB 쓰기를 요청하지 않았다. 위 최종 개수는11:04:19 KST 읽기 결과이며 이후 개수 증가와 구분한다.

## AVAILABLE와 프로필 재사용

첫10시 샘플 분석은 피톤치드ID3/방문ID3이었다. 동일 입력은 같은ID·원래 calculatedAt과 분석/방문 개수3/3을 유지했다.3시각 조회 후 피톤치드 합계5(실제2+샘플3), 방문5(실제2+BALANCED샘플3)가 됐다. PHYTONCIDE 프로필 조회에서는 피톤치드ID3·4·5를 재사용하고 방문 기록만3개 추가해8행이 됐다. 같은 프로필 재조회는5/8행을 유지했다.

|방문시각KST/샘플 예보ID|피톤치드ID|inputs 원시 농도 문자열|DB numeric(14,6)|DB 점수 numeric(5,2)|
|---|---|---|---|---|
|10시/900101|3|820.793760050|820.793760|54.72|
|11시/900102|4|844.559595600|844.559596|56.30|
|12시/900103|5|868.325431150|868.325431|57.89|

API 원시 계산 숫자는 더 많은 소수 자릿수를 가지며 저장 ID의 DB 값과 반올림 경계를 구분한다. 미래 방문시점 대기질 없음·위험UNKNOWN으로 두 샘플 프로필의 방문 점수는 모두null/UNAVAILABLE다. 연구/방문 정책 버전·정규화·가중치는 변경하지 않았다.

## 안전한 후속 확인

`./scripts/Invoke-DbPreflight.ps1 -EnvFile .env -Jdbc -SslMode disable -InspectSample`은 SQL09를 실행하지 않고 현재7행의 정확한 값/모드/버전과 개수를 확인한다. `-InspectStep12`는 새 READ ONLY 트랜잭션에서 실제/샘플 상태 집계·저장 소수값/원시 농도·프로필별 개수·FK·로그를 확인한다. `-InspectPlaces`도 샘플을 실제2곳 검증에 섞지 않고 확인하도록 보완했다. 작업 옵션은 상호배타적이다.

확인 결과 FK/모드 불일치0·금지 최상위 추론 메타데이터 키0·RUNNING0이다. 키 검사로 전체 텍스트 안전성을 증명한 것은 아니다. 실제 전체 추천은LLM_TIMEOUT504이며, LLM 없는 수동 노드 비교3개를 자연어 추천 성공으로 표시하지 않는다. 상세 결과/한계는 VERIFICATION과 step12_sample_verification.json에 있다. 샘플 삭제/재등록·운영 모델 승인·다음 단계는 이번 범위가 아니다.
