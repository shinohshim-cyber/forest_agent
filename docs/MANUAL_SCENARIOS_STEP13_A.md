# STEP13-A — 조회 화면 수동 확인

2026-12-10 KST. 사용자 승인 범위는 기존 API의 Frontend 연결이다. 13-B 일정 저장 및 13-C 모니터링·제안·알림 쓰기는 별도 승인 전이다.

## 실행 환경

기존 Node/React/TypeScript/Vite/Axios/Router/Recharts/Tailwind 의존성을 그대로 사용한다. 새 패키지·자동 테스트·스타일 검사·CI/CD는 추가하지 않았다. Java 소스 변경 없이 기존 JAR를 사용한다.

1. README의 두 서버 실행 안내에 따라 같은 내부 토큰을 환경변수로 주입한다. Spring/Python은 `.env`를 자동으로 읽지 않는다.
2. DB 확인 후 Spring은 `Invoke-Step12Server.ps1 -Service Spring -EnvFile .env -SpringProfile db -SslMode disable`로 실행한다. 실제 환경 참고 조회에는 기존 승인된 `-EnvironmentReferencePolicy`를 명시한다. 이 옵션 없이도 목록/샘플은 조회되며 실제 분석은 `FRESHNESS_POLICY_NOT_CONFIGURED`일 수 있다.
3. 제한 샘플 시연은 Ai 실행에 `-OllamaModel gemma4:e2b`를 명시한다. 기본 모델·Provider·계정·비밀번호·연구 설정은 바꾸지 않는다. 모델 다운로드/자동 전환은 없다.
4. Frontend는 `frontend`에서 `npm run dev`로 실행한다. Vite `/api` proxy는 로컬 Spring8080으로 연결된다. 브라우저에 내부 토큰/DB/REST 비밀키를 넣지 않는다.
5. 지도는 Frontend 환경의 `VITE_KAKAO_MAP_JS_KEY`와 Kakao 플랫폼에 등록된 실행 도메인이 필요하다. REST 키를 JS 키로 대체하지 않는다. Vite는 Frontend 환경 파일을 읽으므로 해당 파일에는 공개용 JS 키와 공개 설정만 둔다. 루트 `.env` 전체를 복사하지 않는다. 키 변경 후 Vite를 다시 실행한다.

## 연결 계약과 화면

|경로|Controller/Hook → API|표현|
|---|---|---|
|/|useResource → forestApi|실제/샘플 장소 수·목록, 실험적 연구/종합 결측 안내|
|/forests|useForestController → forestApi|검색·페이지·비교 선택, 실제 좌표 지도 또는 실패 안내. 샘플은 지도 마커 제외|
|/forests/:id|useForestDetailController → forestApi/analysisApi|상세·수종 면적 비율·3시간 예보/차트/대체 표·출처·시각|
|/compare|useCompareController → forestApi/analysisApi|같은 모드·같은 시각 최대3곳. 현재 실제2/샘플1, null은 산출 불가|
|/planner|usePlannerController → agentApi|샘플 완전한 문장 새 대화·실제 실험적 대화·조건/명확화/오류·기록 읽기|
|/plans, /notifications|기존 API 없음|연결 대기. 가짜0건/일정 저장·승인 버튼 없음|
|/health|기존 useHealth → healthApi|서비스 연결 확인. DB/LLM 실제 호출 성공을 health만으로 확정하지 않음|

모든 REST는 공통 Axios `/api`를 사용한다. View 직접 HTTP·브라우저 FastAPI/내부 API 호출은 없다. Kakao JS SDK 렌더링만 예외다. Agent120초/기타30초, GET 요청 취소·상태 키로 늦은 응답을 차단한다. AI 중복 제출을 막고 자동 재전송하지 않는다. 날짜는 KST ISO8601, bigint는 문자열, 출처는 HTTP(S) 메타데이터만 링크로 사용한다. 모드 전환은 날짜/시각/비교/대화를 초기화한다. 샘플 가상 좌표는 지도에 표시하지 않는다.

## 재현 순서

1. `npm run build`로 타입/배포 번들을 확인한다. PC1440px, 모바일375px에서 목록·플래너·표·메뉴·키보드 포커스를 확인한다.
2. 실제 목록2곳과 샘플1곳을 각각 확인한다. 반대 모드 상세404가 자동으로 반대 모드 재조회되지 않는지 확인한다. 검색 무결과를 확인한다.
3. 실제 지도 로딩/실패 시 목록이 남는지 확인한다. 정상 SDK 연결이 가능한 환경에서는2마커와 목록 선택/마커 선택 동기화도 별도 확인한다.
4. 샘플 날짜2027-07-10/10시에서 상세의10·11·12시 표와 차트를 대조한다. 농도820.79/844.56/868.33 ng/Sm³, 상대지수54.72/56.30/57.89, 종합 산출 불가·안전 미확인이다. 실측/건강 기준이 아니다.
5. 비교 선택 후 시각을 바꿨다가10시로 돌아와 최신 결과만 남는지 확인한다. 모드 전환 시 선택이 비워지는지 확인한다.
6. 샘플 플래너에서 `방문일은 2027-07-10입니다. 피톤치드 우선으로 산림을 추천해주세요.`를 명시 제출한다. 대기 중 제출 차단, PARTIAL·12→11→10시 순서/분석5→4→3을 확인한다. 모델이 잘못 해석하면 성공으로 덮지 않는다. 날짜 변경은 문장/응답을 초기화한다.
7. 이전 기록은 현재 모드에 해당하는 세션을 페이지 내 필터링하며 열람만 한다. 기록 선택을 새 요청의 sessionId로 자동 채택하지 않는다. 전체 모드 페이지이므로 현재 모드 기록이 없는 페이지도 가능하다.
8. 일정/알림 연결 대기·health를 확인하고 검증용 서버만 종료한다. DB 감사에서 일정/제안/알림 불변과 연구/샘플 경계·금지 메타데이터를 확인한다.

실제 수행 결과와 미수행 항목은 [VERIFICATION](VERIFICATION.md)의 STEP13-A 기록을 따른다. 위 절차 전체가 실행됐다는 뜻은 아니다. 짧은 날짜/후속502와409/429/시간초과 등은 이번 화면에서 모두 재현한 것으로 주장하지 않는다.
