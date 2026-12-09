# STEP 11 공급원과 수원·안산 초기 후보

2026-12-09 KST | 초기 지역은 사용자 지정 수원·안산 | 좌표/수종/운영 승인 및 DB 등록 전

## 초기 후보

아래는 조사 후보이며 현재 운영·안전·수종이 확인된 추천 목록이 아니다. 실제 산림욕장과 일반 산림·공원을 구분한다. 좌표를 추정하거나 지도 첫 검색 결과를 자동 채택하지 않았다. 5곳을 실제 산림욕장으로 확정했다는 의미가 아니다.

|지역|후보|공공 근거/분류|등록 전 남은 확인|
|---|---|---|---|
|수원|광교산 산림욕장|[수원시 관광 안내](https://www.suwon.go.kr/sw-www/sw-visitsuwon/sw-visitsuwon-01/sw-visitsuwon-01-07/sw-visitsuwon-01-07-01/sw-visitsuwon-01-07-01-02.jsp), 공식 목록/메뉴 명칭 확인. 상세 페이지 직접 열람 실패|분석할 정확한 지점·경계/좌표·운영·수종|
|수원|칠보산|[수원시 산림 안내](https://www.suwon.go.kr/sw-www/sw-visitsuwon/sw-visitsuwon-01/sw-visitsuwon-01-07/sw-visitsuwon-01-07-02/sw-visitsuwon-01-07-02-02.jsp). 호매실동·당수동·오목천동 일원, 산림 후보|공식 산림욕장과 구분, 화성 경계/입구·분석 지점 선택 필요|
|안산|대부도 산림욕장|[안산시 관광 안내](https://www.ansan.go.kr/tourinfo/common/cntnts/selectContents.do?cntnts_id=t0002088), 대부북동 산191-1 일원|정확한 분석 지점/좌표·현재 운영 상태·수종|
|안산|노적봉공원|[안산시 관광 안내](https://www.ansan.go.kr/tourinfo/common/cntnts/selectContents.do?cntnts_id=C0001990), 성포동 산39-1 일원. 도시자연공원으로 분류|산림욕장으로 오표기하지 않음. MVP 대상 포함 여부와 분석 지점 승인|
|안산|수암봉|[안산시 수암봉 야간산행 메뉴](https://www.ansan.go.kr/tourinfo/common/cntnts/selectContents.do?cntnts_id=t0002087), 공식 메뉴 링크 확인. 상세 열람 실패|관광 산행지 후보로 보류. 공식 운영·지점·안전 확인|

[수암 산림욕장 조성계획 고시](https://www.gg.go.kr/bbs/boardView.do?bIdx=187221406&bcIdx=602&bsIdx=469&menuId=1547&page=1)는 조성기간을 2025-08-07~2027-08-06으로 명시한다. 이 고시는 현재 개장·운영 확인 자료가 아니므로 수암봉 후보와 같은 운영 중 시설로 합치거나 별도 운영 산림욕장으로 등록하지 않는다.

모든 후보의 실시간 운영/위험 상태와 수종 면적 비율은 미확인이다. 공급원이 없으면 UNKNOWN, 실제 연구 계산은 DRAFT 정책으로 UNAVAILABLE을 유지한다. 공식 소개문과 고시를 실시간 안전 확인으로 사용하지 않는다. 본문/이미지를 복제하지 않고 필요한 사실과 출처만 정리했으며 각 공급원 이용 조건은 데이터 확보 시 재확인한다.

## 공급원 구현 및 실제 확인

|공급원|준비한 내용|이번 실제 결과|
|---|---|---|
|[기상청 단기예보](https://www.data.go.kr/data/15084084/openapi.do)|고정 getVilageFcst, 페이지·발표/격자 일치 확인, TMP/REH/WSD/PCP/POP 변환|로컬 설정 파일 KMA 키가 비어 있어 실제 호출·응답 스키마 검증 미수행|
|[기상청 안내](https://data.kma.go.kr/community/nuriLovePopup.do)|KST 일8회 발표(02/05/08/11/14/17/20/23), 연장구간 정성 값에 주의|제공 지연 분/최대 신선도·쿼터는 설정 및 실계정 확인 전 활성화하지 않음|
|[에어코리아](https://www.data.go.kr/data/15073861/openapi.do)|측정소별 실시간 관측, 관측시각·점검 flag·결측 처리|로컬 설정 파일 AIRKOREA 키가 비어 있어 실제 호출 미수행. 산림별 관측소 미확정|
|[Kakao Local](https://developers.kakao.com/docs/ko/local/dev-guide)|서버 REST 키 인증, 첫15개 후보 및 전체 개수, 좌표 x/y 구분|실제 HTTP200. 대부도 산림욕장 질의는 빈 결과, 수원 칠보산 질의는 items15/total19/hasMore=true|

Kakao 결과에는 수원 외 경계 지역이나 학교·상점 등 동명 시설도 포함됐다. 자동 첫 후보 선택이나 DB 저장은 하지 않았다. 실제 좌표 문자열을 유한 WGS84 값으로 파싱하는 경로까지 통과했지만, 분석용 산림 좌표 확정과는 다르다. 공개 장소 검색만 했으며 개인 출발지를 저장하지 않았다.

forest_sources.yml은 아직 빈 매핑이다. 실제 forestId별 nx/ny/stationName/speciesVersion/mappingVersion/sourceUrl은 공식 격자표·관측소 근거와 장소 선택이 끝난 뒤 등록한다. 좌표 격자 변환식을 임의로 만들지 않았다. WEATHER_PUBLICATION_DELAY_MINUTES/WEATHER_MAX_AGE_MINUTES/AIR_MAX_AGE_MINUTES는 미설정 시 UNAVAILABLE이며 임의 기본 신선도 기준으로 추천하지 않는다. Mobility·임상도·과거 관측·미래 대기질·위험 경보 연동은 이번에 수행하지 않았다.
