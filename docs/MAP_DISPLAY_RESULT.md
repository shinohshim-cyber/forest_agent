# 카카오맵 표시 진단·복구 보완 — 2026-12-14

현재 상태는 **외부 도메인 설정 차단, 정상 지도 표시 미완료**다. 키 전달은 유지되지만 카카오 SDK가 요청을 거부한다. 자동 모니터링은 비활성이다.

## 확인한 원인

기존 루트 `.env`의 공개 JavaScript 키를 메모리에서만 읽어 카카오 공식 SDK에 요청했다. Referer/Origin을 각각 `http://127.0.0.1:5173`, `http://localhost:5173`으로 지정한 두 요청 모두 HTTP 401, AccessDeniedError, `domain mismatched`였다. 키·원문 응답·키가 포함된 URL은 출력하거나 저장하지 않았다. 이 결과는 도메인 거부를 입증하며, 등록 이후 타일·마커 성공까지 보장하지 않는다.

[공식 지도 가이드](https://apis.map.kakao.com/web/guide/)는 사용 중인 JavaScript 키의 **JavaScript SDK 도메인** 등록을 요구한다. 일반 제품 링크의 웹 주소나 다른 키의 도메인 설정과 구분해야 한다.

## 필요한 외부 설정

1. 카카오디벨로퍼스에서 현재 `.env`에 넣은 JavaScript 키가 속한 앱을 연다. 키 값을 채팅에 전달하지 않는다.
2. 앱 → 앱 설정 → 앱 → 플랫폼 키 → 해당 JavaScript 키의 **JavaScript SDK 도메인**에 `http://127.0.0.1:5173`을 등록한다. `localhost`로도 접속할 경우 `http://localhost:5173`을 추가한다.
3. 저장 후 해당 주소의 숲 찾기 화면에서 **지도 다시 시도**를 누른다. 여전히 실패하면 새로고침 후 확인한다.
4. 실제 지도 타일, 실제 장소 2곳의 마커, 마커/목록 선택, 크기 변경 후 표시를 재확인한다. 실제 장소 상세/분석 호출은 이번 확인 범위에 포함하지 않는다.

콘솔 설정을 직접 변경하지 않았고 키 교체·`.env` 수정·허용 도메인 우회도 하지 않았다. 이 설정과 정상 지도 재확인은 미결이다.

## 소스 수정

- `frontend/src/services/kakaoMapLoader.ts`: 실패 시 연결/허용 주소 확인 안내, 완료 여부 보호, 늦은 콜백 무시, 이벤트 정리와 동기 SDK 오류 처리. 실패한 Promise는 재시도할 수 있도록 해제한다.
- `frontend/src/components/KakaoMap.tsx`: 실패 상태의 **지도 다시 시도** 버튼과 상태 안내 역할을 추가했다. 재시도는 사용자 클릭으로만 발생한다.
- 의존성·키 전달 설정·지도 공급원·DB/연구/자동 모니터링 정책은 변경하지 않았다.

## 실제 수동 확인

|항목|결과|
|---|---|
|TypeScript/Vite 빌드|`npm --prefix frontend run build` 성공|
|공식 SDK 도메인 진단|두 개발 주소 모두 401/domain mismatched|
|실제 목록|읽기 전용 경계를 통해 GET /forests 200, 광교산/노적봉 2곳 표시|
|실패·재시도|브라우저에서 새 안내와 버튼 표시, 클릭 후 동일 실패 안내/재시도 버튼 복귀|
|목록 선택|노적봉 지도 선택 상태 변경 확인. 실제 지도 이동 성공을 뜻하지 않음|
|샘플 분리|샘플 1곳 및 가상 위치 지도 표시 차단 안내, 실제 모드 복귀 확인|
|자동 실행|상태 API enabled/executionAllowed/timerRegistered=false, trial DISABLED·cycle/HTTP 시도0|
|내부 인증|토큰 없음/오류401, 공통 토큰으로 존재하지 않는 내부 경로404|
|종료|소유 Spring/Vite 종료·18081/5173 포트 해제, 부모 환경/보호파일 불변|
|정상 지도·마커/이동/리사이즈|미확인: 외부 도메인 설정 필요|

첫 sandbox 기동은 BeanCreationException으로 종료했고 소유 프로세스/포트 정리 후 승인된 네트워크 실행에서 정상 기동했다. 외부 SDK 진단도 sandbox 네트워크 오류 이후 승인된 실행에서 위 응답을 확인했다. 실패를 정상 표시 성공으로 취급하지 않는다. FastAPI/LLM은 실행하지 않았다. 브라우저 경계에서 전달된 요청은 장소 목록 GET 3건뿐이다. 실제 기상/대기 수집·일정/제안/알림 쓰기·ID12 변경·전체 DB 감사는 하지 않았다.

## GitHub 확인

origin은 `https://github.com/shinohshim-cyber/forest_agent.git`으로 확인했다. 기존 전송 거절을 유지하여 push/원격 최신 상태 조회는 하지 않는다. 로컬 커밋 ID는 백업 manifest에 기록한다.

## Google Drive 백업

비밀값 제외 소스 ZIP과 manifest를 로컬 `backups`에 생성한다. 기존 업로드 거절을 유지하므로 Drive에 업로드하거나 원격 백업 완료로 표시하지 않는다. 수동 보관 대상은 [기존 백업 폴더](https://drive.google.com/drive/folders/1nqOwBMQnK2nAjqvzuVJpAsEZ_VRK-D0Z)다.
