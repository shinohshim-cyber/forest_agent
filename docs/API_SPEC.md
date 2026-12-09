# Forest Agent — API 명세 v1.2
2026-12-08 | STEP 07 | 설계 계약, 미구현
기준: forest_agent_design_v1_1의 PRD, ARCHITECTURE, DATABASE, PHYTONCIDE_MODEL 및 SQL. 사용자 승인: 임시 정규화 기준 1500, 데이터 분포 검토 후 재설정, 선호도별 가중치. ML/RAG 제외.

## 1. 공통 계약
React Axios → Spring MVC :8080 → FastAPI :8000. FastAPI는 DB 직접 접근 금지. JSON camelCase, bigint ID/version은 십진 문자열, 시각 ISO 8601 offset 필수, KST 표시. 성공은 DTO 직접 반환, 목록은 {items,page,size,total}; page 0부터, size 기본 20 최대 100. 오류 {code,message,requestId,details}; X-Request-Id UUID 서버 생성/전파. 내부 X-Internal-Token 환경변수, 외부 비공개. 개인 시연 전용, 공개 전 사용자 인증/인가 필요. 400 형식 오류(Spring), 422 내부 DTO 검증, 404 없음, 409 버전 충돌/만료, 429 제한, 502 상류 오류, 503 일시 불가, 504 시간 초과. 정상적인 자료 부족은 HTTP 200 status=UNAVAILABLE, score=null, reason 명시. UNSAFE는 추천 제외 및 score=null. 실제/샘플 분리, 모든 환경 DTO에 isSample, 출처와 시각 포함. 최신 결과가 UNAVAILABLE이면 과거 AVAILABLE로 조용히 대체 금지.

## 2. Frontend REST API
| Method | Path (/api 기준) | 입력 → 결과 |
|---|---|---|
| GET | /forests | q, page,size,isSample=false → ForestPage |
| GET | /forests/{id} | isSample → ForestDetail |
| GET | /forests/{id}/weather | from,to,isSample → Weather[] |
| GET | /forests/{id}/air-quality | isSample → AirObservation |
| GET | /forests/{id}/forecast | from,to,profile,isSample → AnalysisSlot[] |
| GET | /forests/{id}/analysis | validAt,profile,isSample → AnalysisSlot |
| POST | /ai/chat | ChatRequest → ChatResponse |
| POST | /ai/recommend | ChatRequest → ChatResponse (추천 의도 고정, 같은 서비스) |
| GET | /ai/sessions | page,size → SessionPage |
| GET | /ai/sessions/{id}/messages | page,size → MessagePage |
| GET | /plans | status,page,size → PlanPage |
| GET | /plans/{id} | → Plan |
| POST | /plans | CreatePlan → Plan, 201 |
| PUT | /plans/{id} | expectedVersion, forestId,startAt,endAt,preferences → Plan |
| DELETE | /plans/{id} | If-Match: quoted version → 204, 논리 취소 |
| GET | /plans/{id}/recommendations | → Proposal[] |
| POST | /plans/{id}/approve | proposalId,expectedVersion → Plan |
| POST | /plans/{id}/reject | proposalId,expectedVersion → Proposal |
| GET | /notifications | unreadOnly,page,size → NotificationPage |
| PATCH | /notifications/{id}/read | → Notification (멱등) |
| GET | /map/search | query → 장소 후보, Kakao Local 권한 조건부 |
| GET | /map/route | originLat,originLon,forestId → Route, Mobility 권한 조건부 |
조회 기간 from 포함/to 제외, 최대 72시간(초기 제한), 실제 예보 범위만 반환. GET 분석은 서버 캐시 갱신 가능하나 일정 변경 금지. 관심 장소는 선택 기능으로 제외.

## 3. DTO 필드
- Forest: id,name,address,latitude,longitude,operatingInfo,sourceUrl,sourceUpdatedAt,isSample. ForestDetail 추가 speciesVersion,speciesRatios{conifer,broadleaf,mixed,unknown},analysisRadiusM,speciesSourceUrl.
- Weather: id,forestId,issuedAt,validAt,fetchedAt,temperatureC,humidityPct,windMps,rainMm,rainProbabilityPct,source,locationCode,isSample. 숫자 결측 null.
- AirObservation: id,forestId,stationName,observedAt,fetchedAt,pm10,pm25,source,isSample; 단위 µg/m³. 관측만 제공하며 미래 예보로 사용 금지.
- AnalysisSlot: forestId,validAt,weather,airObservation,phytoncide,visitScore,safetyStatus (SAFE_CONFIRMED/UNSAFE/UNKNOWN; SAFE_CONFIRMED는 확인한 조건에 한함),warnings[]. Phytoncide: id,status,concentrationNgSm3,score,modelVersion,modelStatus,experimental,reason,seasonalIndices,sourceUrl,calculatedAt,isSample. VisitScore: id,status,score,policyVersion,profile,weights,components,reason,calculatedAt,isSample.
- ChatRequest: sessionId nullable,message(1~2000자),isSample=false. ChatResponse: sessionId,messageId,requestId,intent,conditions,answer,status (ANSWERED/CLARIFICATION/NO_MATCH/PARTIAL),missingFields[],recommendations[]. 추천 항목 forestId,startAt,endAt,analysis,travelMinutes nullable,travelStatus,reason,rank. 저장된 assistant 메시지 metadata에 추천 스냅샷 보존.
- Conditions/Preferences: departureArea nullable, startDate/endDate YYYY-MM-DD KST, transportType CAR/PUBLIC_TRANSPORT/WALK nullable,maxTravelMinutes 양수 nullable,preferredTime nullable,avoidRain nullable,profile BALANCED/PHYTONCIDE/WEATHER/AIR_QUALITY. 필수 조건 미확인 시 충족 주장 금지. 자연어 상대 날짜는 서버 KST 기준. 임의 가중치 생성 금지.
- CreatePlan: forestId,startAt,endAt,preferences,sessionId nullable,recommendationMessageId nullable,recommendationRank nullable. 명시적 사용자 저장 요청만 허용. 서버가 추천 스냅샷/장소/시간/최신 위험 및 샘플 일치 검증; 클라이언트 점수 입력 금지. 샘플 일정은 샘플 forest FK로 구분, 실제 모니터링 대상 제외. Plan: id,forestId,sessionId,startAt,endAt,status,version,preferences,visitScoreId,lastEvaluatedAt,createdAt,updatedAt.
- Proposal: id,planId,basePlanVersion,forestId,startAt,endAt,oldScoreId,newScoreId,environmentVersion,reason,status,createdAt,expiresAt,decidedAt. Notification: id,recommendationId,title,message,createdAt,readAt. Route: status,distanceMeters,travelMinutes,source,fetchedAt,reason; 미확인 null.

## 4. 내부 FastAPI
| Method | Path | 입력 → 출력 |
|---|---|---|
| GET | /health | status,providerConfigured (비밀값 없음) |
| POST | /internal/analysis/phytoncide | PhytoncideInput → PhytoncideResult |
| POST | /internal/analysis/visit-score | VisitInput → VisitResult |
| POST | /internal/ai/chat | message,history,conditions,now,sessionId,isSample → ChatResponse 초안 |
| POST | /internal/ai/recommend | 동일 입력 → 추천 초안 |
| POST | /internal/plans/evaluate | plan,analysis,baseline,environmentVersion → Evaluation |
| POST | /internal/plans/replan | plan,evaluation,candidates → 대안 초안 |
Spring이 DB ID 부여, 결과 검증/저장. FastAPI → Spring 인증 읽기 전용 GET /internal/forests, /internal/forests/{id}, /internal/weather?forestId&from&to, /internal/air-quality?forestId, /internal/travel-time?forestId&originLat&originLon&transportType. isSample 필수 전달. 내부 조회에서 Agent 재호출 금지. Tool 호출 횟수 제한(초기 12), 후보 최대 10, 응답 추천 최대 3. 대화 최근 10개 메시지 및 구조화 조건 전달(초기 제한), DB 저장은 Spring. 숨은 추론 저장 금지.

### 계산 요청 예시 (샘플)
```json
{"forestId":"1","weatherId":"100","validAt":"2027-07-10T10:00:00+09:00","temperatureC":25,"humidityPct":65,"speciesRatios":{"conifer":0.7,"broadleaf":0.3,"mixed":0,"unknown":0},"speciesVersion":"sample-v1","modelVersion":"research-2021-v1","isSample":true}
```
응답: status,concentrationNgSm3,score,modelVersion,seasonalIndices,experimental,reason,warnings,inputs,sourceUrl. DRAFT 모델은 샘플만; 운영 범위/원문 표/실측 검증 전 실제 결과 UNAVAILABLE. -4°C 이하 모델상 불검출 가정, 실제 0 아님. 음수/누락/혼효림 미분류는 UNAVAILABLE. 정규화 기준은 버전 고정, 포화 표시.
VisitInput: forestId,validAt,phytoncideResult,weather,airObservation,airQualityForVisit(nullable),safetyStatus,profile,policyVersion,isSample. 미래 대기질 미확보 시 최종 점수 null; 현재 관측 참고만. 현재 DB는 관측 전용이며 미래 예보 공급원 미확인: 미래 대기질 저장 구조 추가 전까지 미래 종합 점수 미제공. 위험 우선 UNSAFE. VisitResult: status,score,profile,weights,components,policyVersion,reason,warnings,inputs. Evaluation: status STABLE/DEGRADED/UNSAFE/UNKNOWN,reason,environmentVersion,requiresReplan; 비교는 동일 정책/선호도, 최신 데이터 기준. 저하 임계값은 STEP08에서 확정. UNKNOWN은 안전 판정 아님.

## 5. 분석 정책 및 버전
analysis_config.yaml (동봉): 연구 모델 버전 research-2021-v1, 기준 1500 provisional; 측정자료와 추정 분포 분석 후 새 모델 버전 등록. 후보별 min-max 금지. 가중치 BALANCED 50/30/20, PHYTONCIDE 70/15/15, WEATHER 30/50/20, AIR_QUALITY 30/20/50. policyVersion visit-v1. 대기질 점수 100/75/25/0, PM10/PM2.5 중 나쁜 등급, 공급원 등급의 적용 시간/기준 확인 전 산출 보류. 위험 필터는 선호도와 독립. visit_scores.model_version에 정책 버전, inputs에 profile/weights/원천 모델 버전 및 환경 스냅샷 저장; 기존 13개 테이블 유지. 캐시 키에 정책 버전/profile 포함. 설정 파일과 모델 DB 등록값 일치 검증. 변경 시 새 버전, 기존 결과 불변.

## 6. 외부 연동 (Spring client)
- WeatherClient: 기상청 단기예보 https://www.data.go.kr/data/15084084/openapi.do ; 격자 변환, 발표/대상 시각, TMP/REH/WSD/PCP/POP 매핑 후보. 문자열 강수량/결측/범주 처리 확인 필요. 과거 ASOS https://www.data.go.kr/data/15057210/openapi.do 는 검증용 자료 수집, MVP 실시간 계산 필수 아님.
- AirQualityClient: https://www.data.go.kr/data/15073861/openapi.do ; 측정소 매핑, 관측 시각, PM10/PM2.5 및 등급 확인. 미래 시간별 예보로 간주 금지.
- ForestData: https://www.data.go.kr/data/15093362/fileData.do 임상도 파일 사전 처리, GeoPandas 면적 비율 및 출처/버전 등록. 실시간 API 아님.
- KakaoLocalClient: https://developers.kakao.com/docs/latest/ko/local/common ; REST 키 서버만. Kakao Mobility https://developers.kakaomobility.com/ 별도 권한 확보 시 자동차 경로만; 도보/대중교통 시간 미확인. 지도 JS SDK https://apis.map.kakao.com/web/ 프론트 렌더링 예외.
- 실제 공급원 endpoint/응답 필드/쿼터/키/등급 기준/특보·운영정보 공급원 미검증. 확인 전 데이터 생성 금지. 공식 위험 정보 없으면 UNKNOWN. API 키 로그 금지.

## 7. Axios 및 시간 예산
frontend/src/api/{apiClient,forestApi,weatherApi,airQualityApi,analysisApi,agentApi,planApi,notificationApi,kakaoMapApi}.ts. axios.create baseURL=VITE_API_BASE_URL||'/api', timeout=30000; Agent 120000ms. Vite /api proxy localhost:8080. View 직접 HTTP/fetch 금지. Spring client 일반 외부 호출 초기 5초, Agent FastAPI 전체 100초, Spring 전체 Agent 110초, frontend 120초; 각 호출은 남은 전체 예산 내 제한. 읽기 일시 오류 최대 1회 재시도, 변경 요청 자동 재시도 금지. 응답 interceptor 공통 오류 변환. 실제 환경에서 조정. 내부 토큰 프론트 노출 금지.

## 8. Scheduler 및 동시성
초기 1시간 모니터링, 실제 API 발표/쿼터에 맞춰 조정. 캐시 최신성 확인 후 새 issuedAt만 INSERT, 유일키 forest_id/source/issued_at/valid_at/is_sample. 수집 실패 시 신선도 초과 자료를 최신으로 표시 금지. 분석 AVAILABLE 재사용 키는 기존 SQL 인덱스 기준. 외부 HTTP는 DB 트랜잭션 밖. 일정 버전 및 환경 해시로 중복 제안 방지. 승인 시 PENDING/만료/expectedVersion/최신 위험 재검증 후 단일 트랜잭션 변경, 거절은 기존 일정 유지. 환경 해시에 정책/선호도 포함. 재평가 실패 시 기존 일정 유지 및 로그. 알림 웹 내 표시, SMS/메일 제외.

## 9. 수동 확인 및 미결
Axios→Spring→FastAPI, 내부 인증 실패, 누락/샘플 분리, 동일 계산 재현, 프로필 변경, 미래 대기질 없음, 위험 우선, 일정 저장/재계획/중복/만료/승인/거절, 외부 오류/타임아웃 수동 확인. 자동화 테스트/스타일 검사 제외. 실제 API/DB/LLM/GitHub 미연결. 연구 모델 운영 승인 및 정규화 데이터 분석 미완료. STEP08에서 LangGraph 상태/노드/도구/재계획 임계값 확정.
