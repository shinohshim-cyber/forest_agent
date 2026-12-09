# 5일 개발 계획 (1인)
|일차|단계|작업|완료 조건|
|---|---|---|---|
|1|01~09|기획/설계/Harness|문서, 미결 사항, 작업 지침 확인|
|2|10~11|프로젝트 초기화, Spring MVC, DB, 외부 API|3개 서비스 기본 실행, 신규 DB 승인/연결, 조회 API 수동 확인|
|3|12|FastAPI, 연구 엔진, LangGraph|샘플 계산 재현, DRAFT 차단, 자연어/도구/오류 수동 확인|
|4|13|React, Axios, Kakao 지도, 일정/알림|화면 및 Spring 연동, 승인/거절 시연|
|5|14~15|통합 확인, 수정, 문서/발표/백업|수동 확인 기록, 커밋 및 Drive 백업, 미결 명시|
각 단계 시작 전 승인. 외부 권한/연구 검증 지연 시 실제 기능을 허위로 완료 처리하지 않고 샘플 시연으로 분리. 자동 테스트/스타일 검사 제외.

## STEP 10 승인용 상세 계획

2026-12-09: [STEP10_PLAN.md](STEP10_PLAN.md)에 초기화 범위, 충돌/미확정 사항, 환경, 변경 예정 파일 및 수동 확인 기준을 작성했다. 현재 구현 승인 대기이며 소스 초기화와 DB 작업은 시작하지 않았다.

2026-12-09 후속: 사용자 승인 후 STEP 10 초기화와 세 서비스 수동 확인을 수행했다. DB 없는 bootstrap 프로필, 개발용 health 계약, 최초 Harness/구현 분리 커밋을 적용했다. 실제 결과는 VERIFICATION.md, 저장/백업 최종 상태는 PROGRESS.md 참조. STEP 11 DB·외부 API 작업은 별도 승인 대기다.

## STEP 11 승인용 상세 계획

2026-12-09: [STEP11_PLAN.md](STEP11_PLAN.md)에 DB 사전 점검 → 구체 SQL 별도 승인 → JPA/산림·환경 조회 → 외부 Client → 수동 확인 순서를 작성했다. 세션 모드/위험 점수/결측 응답/소스 매핑 보완은 권고안이며 아직 확정·적용하지 않았다. 이번에는 문서만 작성했고 STEP 11 소스 구현·DB 접속·SQL 실행은 승인 대기다.

2026-12-09 후속: 사용자 진행 승인 후 11-A 사전 점검 도구/SQL과 11-C 코드 준비를 수행했다. JAR 빌드·bootstrap/API/기존 화면 및 Kakao Local 실제 호출 일부를 확인했다. Cloudtype SSL 연결은 TLS_NOT_SUPPORTED/08004로 실패해 이름 중복·권한·DDL/JPA 검증은 대기다. 11-B 변경 SQL은 미실행/별도 승인 전이며 STEP 11 전체 완료가 아니다. 상세: DATABASE_STEP11/API_SPEC_STEP11/DATA_SOURCES_STEP11 및 VERIFICATION 참조.

2026-12-09 최신: 사용자가 DBeaver로 forest_agent 생성 및 개발용 명시 disable 예외를 승인했다. 연결 확인 후 구체 SQL4개도 별도 승인받아14:27 KST 적용을 완료했다. 테이블13·인덱스·제약·DRAFT 모델을 확인했으며 앱 최소권한 역할/GRANT/JPA validate/API는 아직 대기다. STEP 11 전체 완료 및 STEP 12 자동 진행은 아니다.
