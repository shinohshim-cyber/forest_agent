# 저장 환경 조회 API 확장 — saved-env-view-v1

2026-12-15 KST. 사용자 승인된 [D3-D 계획](D3D_SAVED_ENVIRONMENT_UI_PLAN.md)의 구현 계약. 원본 API_SPEC v1.2와 v1.1은 보존한다.

`GET /api/forests/{id}/saved-environment?from=<offset ISO8601>&to=<offset ISO8601>&isSample=false`

장소/모드 검증 후 REPEATABLE_READ 읽기 트랜잭션에서 Repository만 조회한다. 수집·분석·AI·일정 저장 부작용이 없다. 구간은 `[from,to)`, 최대72시간. 잘못된 입력400, 미존재/교차모드404, 자료 부재200이다. ID는 십진 문자열, 시각은 UTC ISO8601(Z), 수치 결측은null이다. raw_data는 노출하지 않는다.

|영역|계약|
|---|---|
|공통|forestId/isSample, from/to(요청 구간), readAt, readMode=STORED_ONLY, referencePolicyVersion=saved-env-view-v1, latestProviderConfirmed=false|
|weather|status=STORED/MISSING, reason, latestStoredIssuedAt, expectedIssuedAt, availableFrom/availableTo(저장 슬롯 최소/최대 시각), freshness, issueAgeMinutes, locationCode, sourceUrl, truncated, slots(기존 WeatherDto)|
|air|status=STORED/MISSING, reason, freshness, observationAgeMinutes, stationName, sourceUrl, observation(기존 AirObservationDto 또는null)|

실제 기상은 현재 근거 있는 격자와 KMA_VILAGE_FCST 출처의 전체 저장 행에서 최신 발표를 먼저 정하고 구간을 조회한다. 이전 발표로 대체하지 않는다. 정렬 validAt/id, 조회101행 중100행만 표시하며 초과 시 truncated=true/SAVED_ROW_LIMIT. 대기는 현재 관측소/AIRKOREA_STATION 중 observedAt/id 내림차순1행이다. 모든 쿼리에 실제/샘플 필터가 적용된다. 샘플은 실제 출처/매핑 필터를 사용하지 않고 SAMPLE_NOT_CURRENT로 표시한다.

사유: WEATHER_MAPPING_MISSING, AIR_STATION_MAPPING_MISSING, SAVED_WEATHER_MISSING, SAVED_AIR_MISSING, SAVED_PERIOD_MISSING, SAVED_ROW_LIMIT. 값이null인 저장 행은 자료 자체 부재와 구분한다.

표시 전용 불변 기준: 기상 발표 나이240분, 대기 관측 나이120분. 초과 STALE, 이내 WITHIN_REFERENCE_AGE(현재 제공 여부 미확인), 시각 부재 UNKNOWN, 발표/관측 또는 수집이 미래면 INVALID_TIME. 경과 분은 readAt 기준이며 음수는 미래 시각 오류다. 기상 최신 발표 전체의 최대 fetchedAt으로 미래 수집 여부도 검사한다. 샘플은 SAMPLE_NOT_CURRENT 우선이다. expectedIssuedAt은 ForecastTime의 발표 지연10분 로컬 계산이며 공급원 확인이 아니다. 수집용 환경변수를 설정하지 않는다.

고정 공식 출처는 기상청 https://www.weather.go.kr/ 및 에어코리아 https://www.airkorea.or.kr/ 이다. 현재 매핑은 과거 행에 저장된 매핑 버전으로 주장하지 않는다. 실제 연구 모델/종합/안전 판정과 독립된 응답이며 AnalysisSlot을 만들지 않는다.

실제 상세 화면은 이 GET만 사용한다. 샘플의 기존 예보·차트 흐름은 보존한다. 저장 시작 시각 이동은 명시 버튼 동작만 허용하며 일정 변경이 아니다. 다시 읽기는 DB 재조회이며 새 공급원 호출이 아니다. 읽기 시연은 새 GET만 추가 허용하며 기존 쓰기/수집/샘플 분석 차단을 유지한다.
