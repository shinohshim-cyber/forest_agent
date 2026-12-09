# Forest Agent — STEP 06-2 계산 엔진 상세 설계

2026-12-08 | 설계안 v1 | 운영 검증 전

## 1. 범위와 근거
2021년 이석종 외, https://doi.org/10.5668/JEHS.2021.47.6.548, 식 (5), (6), Table 2 및 연구 방법. 춘천 수리봉 잣나무림, 밤나무·참나무림의 2017.4~2019.3 자료 기반. 원문 텍스트 재확인; 표 이미지 조회 실패. 다른 지역 및 시간별 예보 적용은 실험적 외삽이다. ML/RAG 제외. Spring만 DB 접근, FastAPI 순수 계산, LLM 수치 생성 금지.

## 2. 계산식
MCC=(31.669*T+11.027+0.2*21.935*H)*SIc
MCD=(9.587*T+19.804+0.2*6.867*H)*SId
T: °C, H: 0~100 백분율, 결과 ng/Sm³ (0°C, 1 atm). 방출량이나 건강효과가 아니다. 논문 방법의 -4°C 이하 불검출 가정은 모델상 0으로 처리하되 실제 농도 0을 뜻하지 않는다. 그 외 음수 결과는 계산 불가. 풍속/강수는 식에 추가하지 않는다.

## 3. 계절지수
논문은 동일 월 SI 평균을 사용한다고 명시한다. Table 2의 반올림된 두 연도 값으로 재구성한 월별 평균(원자료 정밀도와 다를 수 있음). 미래 적용은 검증 필요.

| 월 | 침엽수 | 활엽수 |
|---|---:|---:|
|1|0.4575|0.6885|
|2|0.6325|0.9995|
|3|0.2815|0.4930|
|4|0.5040|0.9385|
|5|1.0135|0.9165|
|6|1.0150|0.8540|
|7|0.9745|0.7520|
|8|0.8200|0.7980|
|9|0.8350|0.7875|
|10|1.1475|0.8560|
|11|0.7255|0.6805|
|12|1.0110|0.8925|

valid_at을 Asia/Seoul로 변환해 월 선택. 계수와 SI는 버전 고정.

## 4. 수종 및 입력 검증
유효한 예보 ID, 발표/대상 시각, 수종 데이터 버전, 기온·습도 유한값 및 습도 범위, 수종 면적 비율 0~1, 출처 및 최신성 검증. 원문 학습 기온 범위 확정 전 운영 적용 범위 승인 보류. 순수 침엽/활엽 유형은 해당 식 사용. 두 유형 면적이 전체를 설명하는 경우에만 실험적 가중합 C=rc*MCC+rd*MCD (합 1, 허용 오차 1e-6). 혼효림/미분류 면적이 남으면 UNAVAILABLE; 임의 재정규화 금지. 수종 비율은 면적이지 개체 수가 아니다.

## 5. 상대 지수
프로젝트 제안: score=100*min(max(C,0)/1500,1). 1500 ng/Sm³는 임시 고정 참조값(논문 Table 2 월평균 최대 약 1259보다 큰 표시용 기준), 안전/건강 기준 아님. 후보별 min-max 금지. 모델 버전에 참조값 포함. 원시 농도 보존, 포화 표시. 승인 및 검증 전 experimental=true. 실제 농도/점수 없으면 null, UNAVAILABLE.

## 6. 방문 적합도
별도 서비스 정책 제안: P=상대 지수, R=100-강수확률, A=100(좋음)/75(보통)/25(나쁨)/0(매우나쁨), PM10/PM2.5 중 나쁜 등급 사용. V=0.5*P+0.3*R+0.2*A. 가중치는 연구 계수가 아닌 MVP 정책. 대기질 관측은 미래 예보가 아님을 표시; 미래 대기질 자료 없으면 최종 점수 null, 참고 관측만 표시. 운영 중단/공식 위험 경보 등 확인된 위험은 UNSAFE, 추천 제외. 위험 정보 미확인 시 안전 보장 금지. 사용자 강수 회피/이동 시간 등 필수 조건 별도 필터. 기준/등급 매핑 및 신선도는 API 상세 설계에서 확정. 점수는 건강효과가 아님.

## 7. 구조 및 계약
engines/base.py: PhytoncideEngine Protocol.calculate(input)->result; engines/factory.py: 등록 버전 선택; engines/phytoncide/research_engine.py, coefficients.py, normalization.py, validator.py; engines/visit_score.py. services/analysis_service.py 조정, controllers/analysis_controller.py 내부 API. ML 구현은 추가하지 않는다.
POST /internal/analysis/phytoncide: forestId, weatherId, validAt, temperatureC, humidityPct, speciesRatios, speciesVersion, modelVersion, isSample. 결과 status, concentrationNgSm3, score, modelVersion, seasonalIndices, experimental, reason, warnings, inputs, sourceUrl. Spring에서 저장. 내부 인증, DTO 검증, 시간대 포함 ISO8601. 오류 입력 422, 자료 부족은 UNAVAILABLE, 서버 오류는 별도. POST /internal/analysis/visit-score는 검증된 분석/예보/대기질/운영 상태를 받는다.

## 8. DB 연계
기존 phytoncide_indices.inputs JSONB에 원시 농도, SI, 면적 비율, 정규화 기준, 출처, 경고 저장 가능. score/status/model_version 기존 컬럼 활용. STEP 06-3에서 concentration_ng_sm3 및 model registry FK 추가 여부 확정. weather_forecasts ID와 수종 버전, 모델 버전 일치 시만 재사용. 새 예보/수종/모델 변경 시 재계산, 과거 결과 보존. sample/live 혼합 금지. Spring Scheduler는 예정 일정 재평가 후 변경 제안, 사용자 승인 전 기존 일정 유지.

## 9. 수동 검증 기준
7월 T=25,H=65: MCC=1060.16537150, MCD=262.26000000 (반올림 전 값은 구현 시 재계산 확인); 가중합 70:30, 1500 기준 점수 확인. -4°C 이하 모델상 0, 습도 101 거부, 누락 SI/수종/예보 UNAVAILABLE, 음수 결과 거부, 월 경계 KST 확인, 동일 입력 재현성 확인. 자동 테스트 및 스타일 검사 제외. 실제 관측 자료 단위/시공간 일치 후 MAE/MAPE 검증(0 관측 제외 MAPE 정책 명시). 운영 성능 미검증.

## 10. 미결 사항
원문 이미지 대조 실패, 원천 측정 자료 미확보, 타 지역 및 시간별 적용 검증 미완료, 학습 입력 범위 미확정, 정규화와 방문 적합도 정책 사용자 승인 필요. 실제 코드/DB/GitHub 변경 없음. 다음 STEP 06-3에서 기존 설계와 SQL 정합성 반영.
