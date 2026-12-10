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

## 2026-12-09 최신 — 키 입력 후 실제 공급원 확인

위 키 미설정 기록은 이전 상태다. 사용자 입력 후 명시 EnvFile 주입으로 기상청·에어코리아 키가 준비됐고 두 기존 Spring Client의 실제 응답 파싱에 성공했다. 도구는 bootstrap/WebApplicationType.NONE이며 DB에 접근하지 않는다.

- 기상청: 공식 문서 예제 격자55,127/2026-12-09 11:00 KST 발표로69개 유효시각을 파싱했다. TMP/REH/WSD/POP 각69개, 숫자 강수량52개이며 나머지 강수는 null로 보존했다. 미래 전체가 동일한 시간 간격이라는 의미가 아니다.
- 에어코리아: 공식 문서 예제 종로구에서 결과코드00/23개 응답의2026-12-08 24:00 표기를 확인했다. 일반 엄격 시각 파서의 오류를 수정해 다음 날00:00 KST로 처리했다. 수정 후 최신2026-12-09 15:00 KST 관측을 파싱했다. PM10은 있고 PM2.5는 null이다. 결측0/좋음으로 바꾸지 않았다.
- 이 예제 격자·측정소는 수원·안산 산림과 연결하지 않는다. 운영 신선도·쿼터/실제 관측소 대표성은 별도 확인 사항이다. 기상·대기질 스냅샷 INSERT는 수행하지 않았다.

## 초기5곳 범위 확정 및 좌표 상태

사용자는 광교산·부곡·대부도 산림욕장3곳과 칠보산/노적봉공원을 포함하는5곳을 선택했다. [경기도2026.1.1 현황](https://www.gg.go.kr/opendata/openDataContent.do?decodeIdx=5228&gg_content_idx=11297) 첨부 표로 부곡 후보를 추가했으며 기존 수암봉은 이번 초기5곳에 포함하지 않는다. 상세 주소 차이·좌표/격자/관측소/수종 결측은 [등록 전 검토](FOREST_SEED_REVIEW.md)와 검토용 JSON을 따른다.

[Kakao 공식 안내](https://devtalk.kakao.com/t/faq-api/125610)에 따라 Kakao 검색 응답의 좌표·주소를 DB seed/설정 파일에 저장하는 방식은 사용하지 않는다. 실시간 검색 API는 유지한다. 독립 공공 좌표 원본을 확보하기 전 seed SQL이나 forest_sources.yml 매핑을 임의 완성하지 않는다.

## 2026-12-09 최신 — 정성 예보 보완 및 측정소정보 성공

기상청 연장 구간의 풍속/강수 숫자는 물리량이 아닌 정성 코드다. [공식 활용 안내](https://data.kma.go.kr/community/nuriLovePopup.do)에 따라 해당 구간을 구분하도록 보완했다. 수정 후 동일 발표69시각 중 풍속61/숫자 강수44/정성8시각을 확인했다. 위 풍속69/강수52 기록은 수정 전 결과로, 현재 사용 수치가 아니다. 경계 자정과 이후3시간 정성 구간을 실제 응답으로 대조했다. 정성 값을 평균·범위 중간값이나1m/s·0mm로 변환하지 않는다.

- 대기오염정보: 사용자가 제공한 https://apis.data.go.kr/B552584/ArpltnInforInqireSvc 의 getMsrstnAcctoRltmMesureDnsty 사용. 기존 실제 관측 파싱 성공 상태다.
- 측정소정보: https://apis.data.go.kr/B552584/MsrstnInfoInqireSvc 의 getMsrstnList 사용. [별도 서비스 명세](https://www.data.go.kr/data/15073877/openapi.do)를 확인했다. 초기 인증 오류 이후 사용자가 승인 완료를 알려 같은 AIRKOREA_API_KEY로 재조회했고 수원8/안산8후보를 확인했다. 별도 키 환경변수는 추가하지 않았다.
- 검색 결과는 시 이름 토큰을 검증하고 지역 외 항목의 제외 개수를 남긴다. 측정망·항목·주소는 확인했지만 파싱된 위경도는 모두 null이다. 공식 명세의 dmX는 위도/dmY는 경도 예시이며 이름만 보고 축을 바꾸지 않는다. 산림별 가까운 관측소·대표성은 아직 미확인이다.
- 공식 기상청 격자표 관련11행은 grid_evidence_review.json에 행정동 대표점 근거로만 기록했다. 좌표/실제 매핑 상태는 FOREST_SEED_REVIEW.md를 따른다. 실제 데이터 INSERT/신선도 정책 확정·자동 수집은 수행하지 않았다.

## 2026-12-09 후속 — 관측소 좌표 정정

위 '파싱된 위경도 모두 null'은 수정 전 기록이다. 환경 수치 파서의 소수2자리 제한을 좌표에 적용했던 원인을 수정하고15:44:48 KST 재조회에서16곳 모두 소수 정밀도를 유지한 WGS84 위경도를 확인했다. 응답 자체의 결측이 아니다. 현재 근거는 [관측소 검토 자료](station_evidence_review.json)이며 산림 매핑은 미확정이다. 공식 수원 관광 안내서의 칠보산 대표 좌표와 나머지5곳 대조 상태는 [산림 매핑 검토](FOREST_MAPPING_REVIEW.md)에 기록했다.

## 2026-12-09 후속 — 독립 산림/공원 좌표 원본

경기데이터드림의 DmhllfrtMtst 공개 API와 CityPark 실제 Sheet/JSON 내보내기로 광교산 산림욕장·노적봉공원 WGS84 대표점2곳을 확보했다. 자료 페이지의 상업적 이용/콘텐츠 변경 허용을 확인했고 원본/해시는 검토 JSON에 기록했다. 산림욕장 안산 응답은 부곡·대부도 위경도가 실제NULL이다. CityPark 메타 기준일과 노적봉 개별 행 기준일·기존 관광 안내 주소 차이를 구분했다. API 원본 조회는 자료 조사이며 새 런타임 수집 Client/자동 수집을 추가한 것이 아니다.

현재 근거/제한은 [좌표 검토 JSON](coordinate_evidence_review.json)과 [매핑 검토](FOREST_MAPPING_REVIEW.md), 승인할2곳/SQL은 [등록 제안](PLACE_INSERT_REVIEW.md)을 따른다. 대표점 선택·DB 등록·기상 격자/대기 관측소 매핑은 아직 실행하지 않았다. 초기5곳 목표와 연구 DRAFT/운영·안전 UNKNOWN을 유지한다.

## 2026-12-09 최신 — 승인된 환경 연결·실제 저장

이후 두 장소 등록과 구체 환경 매핑/신선도 기준을 사용자 승인받아 적용했다. [공식 변환/거리·측정망 대조 및 실제 결과](ENVIRONMENT_MAPPING_REVIEW.md)에 기상청2610 활용가이드·격자영역 PDF/공식 행정동 표 대조, 같은 시 도시대기 신풍동·부곡동1 후보 한계를 기록했다. 광교산61,121·노적봉58,121과 두 관측소의 실제 조회/저장132·2행 및 재조회 중복 방지를 확인했다. 발표 지연10분·기상240분·관측120분은 승인된 public-env-20261209-v1 기준이며 환경 수치가 산림 내부 실측·미래 대기질로 바뀌는 것은 아니다.

오프라인 수동 도구는 네트워크/DB 없이 계산·근거를 대조하고, 실 API/저장은 Spring만 수행한다. .env·새 계정/권한·임의 수종/연구식·자동 수집을 추가하지 않았다. 나머지3곳 좌표는 여전히 미확보/미확정이며 전체 STEP11 완료로 표시하지 않는다.
