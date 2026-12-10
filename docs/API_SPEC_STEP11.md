# STEP 11 조회 API 보완

2026-12-09 | 구현 준비 및 일부 수동 확인 | 원본 API v1.2 보존

## 구현한 경로

|경로|정상 결과/조건|
|---|---|
|GET /api/forests|{items,page,size,total}, q 기본 빈 값, page=0, size=20/최대100, isSample=false|
|GET /api/forests/{id}|ForestDetail, 문자열 bigint ID. 다른 모드의 산림은 404|
|GET /api/forests/{id}/weather|Weather[] 또는 Unavailable. offset 포함 from/to 필수, from 포함/to 제외, 최대72시간|
|GET /api/forests/{id}/air-quality|AirObservation 또는 Unavailable. 미래 예보가 아닌 관측|
|GET /internal/forests|동일 Service, isSample 필수, size 기본10/최대10|
|GET /internal/forests/{id}|동일 상세, isSample 필수|
|GET /internal/weather|forestId/from/to/isSample 필수|
|GET /internal/air-quality|forestId/isSample 필수|
|GET /api/map/search|query 필수, 공백만/100자 초과 거부. Kakao Local 첫15개 후보 반환|

DB 경로는 db 프로필에만 활성화한다. bootstrap에서는 위 8개 DB 경로에 503 DATABASE_NOT_CONFIGURED를 반환한다. 내부 토큰 검증은 그보다 먼저 수행한다. 이 결과는 실제 조회 성공이 아니다.

id는 양의 십진 Long 범위 문자열, 시각은 Instant의 ISO8601 offset(Z 포함), 실제/샘플 모드는 boolean이다. q/query는 앞뒤 공백 제거 후 최대100자다. Entity는 응답에 직접 노출하지 않는다. 수종 버전은 검증된 매핑에서 지정하며 문자열 최댓값으로 추정하지 않는다. 부분 수종 자료의 없는 분류는 null, 전체 면적 합이 1(허용오차1e-6)일 때만 부재 분류 0을 표현하며 재정규화하지 않는다.

## 결측 union 계약

정상 목록/관측 DTO는 원본을 유지한다. 해당 산림이 있지만 자료·매핑·신선도 정책 등이 부족한 경우 HTTP 200에서 아래 객체로 구분한다.

```json
{"status":"UNAVAILABLE","reason":"WEATHER_MAPPING_MISSING","isSample":false}
```

호출자는 배열/관측 객체를 가정하기 전에 status를 분기해야 한다. 주요 사유는 WEATHER_MAPPING_MISSING, AIR_STATION_MAPPING_MISSING, FRESHNESS_POLICY_NOT_CONFIGURED, WEATHER_NOT_PROVIDED, FORECAST_RANGE_UNAVAILABLE, AIR_OBSERVATION_STALE, AIR_VALUES_MISSING_OR_FLAGGED, WEATHER_REVISION_CONFLICT, AIR_REVISION_CONFLICT, SAMPLE_WEATHER_MISSING, SAMPLE_AIR_MISSING 등이다.

실제 환경 요청은 On-Demand로 공급원을 다시 확인하고 짧은 별도 트랜잭션에서 스냅샷을 INSERT한다. 동일 유일키는 DO NOTHING으로 보존한다. 최신 응답과 기존 동일 키 수치가 충돌하면 과거 성공값을 반환하지 않고 REVISION_CONFLICT로 종료한다. 현재 데이터는 관측/예보이지 계산 성공 결과가 아니다.

## MapSearch

{items,total,hasMore,source,fetchedAt}. 항목은 {placeId,name,address,latitude,longitude,sourceUrl}. query에 매칭된 공개 장소 후보일 뿐 산림 확정 결과가 아니다. 전체 total과 첫15개 items를 구분한다. 첫 결과 선택/원하는 행 자동 저장/출발지 저장은 하지 않는다. 추가 페이지 API는 이번 범위에서 제공하지 않는다.

## 공통 오류

{code,message,requestId,details:null} 및 X-Request-Id. 잘못된 입력 400, 내부 인증 누락/오류 401, 대상 없음 404, 지원하지 않는 method 405, 공급원 제한 429, 상류 인증/응답/연결 실패 502, 키 또는 DB 미설정 503, 시간 초과 504이다. DB 접근 실패는 DATABASE_UNAVAILABLE(503)로 정제한다. SQL/인증 요청 URI/키/상류 예외 원문은 반환하지 않는다.

외부 Client는 고정된 공식 URL과 GET만 사용한다. 연결·읽기는 각 최대5초이며 모든 페이지·재시도는 공유20초 예산 내에서 대기한다. 시간이 끝나면 작업 취소를 요청하며 지연 응답은 저장에 사용하지 않는다. 일시적인 연결·5xx 읽기 실패만 최대1회 재시도한다. 키/권한 오류, 429, 잘못된 응답, 쓰기는 자동 재시도하지 않는다.

## 실제 확인 범위

bootstrap health 200, DB 경로 503, 인증 누락401/정상 토큰 통과 후503, 지도 query 누락·공백400, 키 누락503, POST 산림405를 확인했다. 실제 Kakao Local 조회는 200의 빈 결과 및 15개 후보/total19 결과를 확인했다. DB/JPA validate·저장·페이지 조회, 기상·대기질 실제 응답, 외부 timeout/429 경로는 미확인이다. /analysis·/forecast·/map/route·/internal/travel-time 및 일정/Agent 기능은 구현하지 않았다.

2026-12-09 최신: 위 미확인은 초기 기록이다. 사용자 승인 SQL08로 광교산 산림욕장 ID1·노적봉공원 ID2를 등록한 후 db 프로필/JPA validate·실제 목록/상세200, 샘플 빈 목록/샘플 모드 실제ID404, 내부 인증401/정상 토큰200을 확인했다. 기상은 WEATHER_MAPPING_MISSING, 대기질은 AIR_STATION_MAPPING_MISSING의200 UNAVAILABLE을 공개·내부 경로에서 확인했다. 수종/운영/원본 갱신시각은null이다. 환경 실제 응답의 별도 Client 점검과 산림별 저장은 구분하며, 환경 저장/timeout·429/화면은 미확인이다. API 계약 변경은 없다.

후속 승인 후 public-env-20261209-v1 매핑/10·240·120분 정책으로 두 장소의 실제 기상·대기질 API200 및 기상132행·대기2행 저장/재조회 중복 방지를 확인했다. ID1 기상61,121·신풍동, ID2 기상58,121·부곡동1 연결이며 인증된 내부 조회도 같은 ID를 반환했다. 환경 값은 도시 관측의 참고 자료로 산림 내부 대표성/안전 보장이 아니며, 정성8시각 풍속·강수량null과 실제ID의 샘플 요청404를 유지했다. 미설정/나이 상한 초과·정정 충돌 등 기존 UNAVAILABLE 계약은 유지하고 실제 재현 범위는 VERIFICATION 최신 절을 따른다. 화면/계산/추천·미래 대기질은 확인하지 않았다.
