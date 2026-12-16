# Forest Agent — Harness v1.4

## 다른 PC에서 작업 재개

[새 PC 인계 안내](docs/NEXT_PC_HANDOFF.md)의 복구 순서를 따른다. 이번 인계 패키지는 비밀값 없는 소스/문서와 별도 로컬변경 패치·당일claim 복사본이며 .env/설치/빌드/DB 덤프는 포함하지 않는다. 자동 모니터링은 비활성으로 유지하고 기존 실제 조회를 자동 반복하지 않는다.

## E3 실제 확인 완료 — 노적봉공원

[실제 조회·저장 결과](docs/PERSONAL_DEMO_SELECTED_LIVE_RESULT.md): 선택 화면에서 노적봉공원 조회1회가 SEARCH_FOREST/ANSWERED로 응답했고 대화67/메시지130·131·독립 SQL SUCCESS를 확인했다. 모니터링 비활성·EOF 세 서버/포트 정리를 완료했다. 광교산 문장의 실제 모델 확인·일반 추천/상시 운영은 미완료다. 아래 E2의 실제 재실행 없음은 당시 기록이며 이번은 승인된 노적봉공원1회만 추가 확인했다.

## E2 개인 시연 — 실제3곳 중 하나 선택

[E2 화면 결과](docs/PERSONAL_DEMO_PLACE_SELECTION_RESULT.md): 개인 플래너에서 광교산 산림욕장·노적봉공원·칠보산 중 하나를 선택한다. 실행 명령은 [안내](docs/DEMO_RUNBOOK.md) 그대로이며 세 장소 합계1회·실패/취소 후 추가 전송 금지·모니터링 비활성을 유지한다. E2는 빌드/로컬 주입으로 확인했고 실제DB/Groq를 재실행하지 않았다. 아래 칠보산 단일 문장 제한은 이전 버전 이력이다.

## 정식 개인 시연 실행기 완료

[실행 안내](docs/DEMO_RUNBOOK.md)대로 `python scripts/run_personal_demo.py --start --provider groq --env-file .env --ssl-mode disable`을 실행하고 READY 후 http://127.0.0.1:5173/planner 를 연다. [실제 화면/저장 확인](docs/PERSONAL_DEMO_LAUNCHER_RESULT.md)을 완료했다. 지정된 칠보산 조회1회만 허용하며 모니터링은 비활성이다. 검증 서버는 종료했다.

## 2026-12-16 최신 — 실제 추론·저장·제한 관측1회 확인 완료

[실제 관측 결과](docs/LIMITED_MONITORING_EXECUTION_RESULT.md): Groq 실제 조회/대화 저장·SUCCESS 로그 확인에 이어 ID12 한정 자동 관측1회도 성공했다. 기상72/대기1·UNAVAILABLE 분석/방문 각1·자동평가 SUCCESS 로그83을 저장했고 일정은 그대로다. MAX_CYCLES로 타이머를 해제하고 서버를 종료했다. 기본 모니터링은 비활성이며 당일claim·연구/안전 제한을 유지한다. 상시 운영/연구 점수 운영 완료는 아니다.

## 2026-12-16 최신 — Groq 실제 추론·대화 저장 확인

[통합 실제 결과](docs/INTEGRATED_LIVE_EXECUTION_RESULT.md): Groq qwen/qwen3.8-27b로 실제 칠보산 조회가2.28초/200에 성공했고 대화65/답변127·저장 메시지2건을 확인했다. 추가 샘플 검증은 보류했다. 제한 모니터링은 계정 잔여/기간과 현재DB 접속/대상 조건 미충족으로 비활성이다. 전체 통합 관측 완료는 아니며 실행 서버는 종료했다.

## D5-A 완료 — 명확화 한국어 안내

[D5-A 결과](docs/D5_SAMPLE_CLARIFICATION_RESULT.md): 누락 조건을 한국어로 안내하고 중복/미지 키를 정리했다. 기존 조건 처리14사례·Frontend build/임시 응답 화면을 DB/실제 LLM 없이 수동 확인했다. 샘플 새 대화·검증 정책과 자동 모니터링 비활성은 유지하며 실제 모델 안정성/대화 저장 확인은 별도 승인 전이다.

## D4 완료 — 읽기 시연 EOF 종료 보완

[D4 결과](docs/D4_READONLY_SHUTDOWN_RESULT.md): Windows 소유 프로세스 트리 관리와 EOF/종료 실패 처리를 보완했다. 실제3곳 읽기·칠보 저장 화면 확인 후 입력 EOF로 세 서버/포트가 자체 정리돼 VERIFIED를 확인했다. 새 수집/DB 쓰기·LLM·자동 모니터링은 실행하지 않았고 검증 서버는 종료했다.

## 최신 상태 — 2026-12-15

[D3-D 저장 환경 조회·상세 화면 구현](docs/D3D_SAVED_ENVIRONMENT_RESULT.md)을 완료했다. 숲 찾기 → 자료 살펴보기에서 저장 기상·참고 대기/시각·오래됨·결측을 확인하고, “저장 예보 시작 시각 보기”로 구간을 이동할 수 있다. 실제3곳 DB/API·빌드·화면을 수동 확인했으며 검증 서버는 종료했다. 새 수집/DB 쓰기·LLM·자동 모니터링은 실행하지 않았다.

[D3-C 실제 수집 결과](docs/D3C_COLLECTION_RESULT.md): 승인된 칠보ID3의 기상66행·호매실 대기1행을 저장했고 조건부 중복 확인과 별도 읽기 지문 검증을 완료했다. 자동 모니터링은 비활성이다. 후속 D3-D에서 저장 자료 상세 화면 연결을 완료했다.

[D3-B 칠보산 설정 반영](docs/D3B_MAPPING_RESULT.md): 격자59,120·호매실·신규 매핑 버전을 반영했고 후속 승인으로 **기본 JAR 재빌드도 성공**했다. 소스/JAR 매핑 일치와4개 설정 바인딩을 DB 없이 확인했다. 서버 재기동·실제 환경 수집/DB 저장은 하지 않았으며 자동 모니터링은 비활성이다.

**현재3곳(광교산·노적봉·칠보산)의 Spring·DB 재기동과 읽기 통합 확인을 완료했습니다.** [통합 마감 결과](docs/READONLY_INTEGRATION_RESULT.md)에서 실제3곳/샘플1·지도3마커·상세/비교 결측·Spring/FastAPI 연결·시작/종료와 자동 비활성을 확인했습니다. [실행 안내](docs/DEMO_RUNBOOK.md)의 공통 읽기 실행기를 사용합니다. 이전 BeanCreationException은 재현되지 않아 근본 원인은 미확정이며 현재 반복 기동은 성공했습니다. 실제 환경 수집·새 분석/AI/일정 쓰기와 자동 모니터링·자료요청은 계속 보류합니다. 전체 PRD/실제 연구 운영 완료는 아닙니다.

개인 시연 구현과 승인된 통합 확인 범위의 문서 마감을 정리했다. **전체 PRD·실제 운영/공개 배포 완료는 아니다.** 칠보산 등록 후 실제3곳/샘플1곳·지도3마커와 제한 샘플 추천·일정/알림 이력을 확인했으며, 자동 모니터링은 비활성이다. 실제 시험 일정ID12는 마지막 확인에서 SCHEDULED/version0이고 취소하지 않았다.

|먼저 볼 문서|내용|
|---|---|
|[실행 안내](docs/DEMO_RUNBOOK.md)|정식 Groq 개인 시연 실행·종료와 읽기/오프라인 대안|
|[발표·시연 대본](docs/DEMO_SCRIPT.md)|현재3곳·저장 환경·Groq 지정 조회1회·완료한 제한 관측 설명/종료|
|[기능별 검증·미결](docs/RELEASE_STATUS.md)|PRD별 구현/검증/미완료·ID12·후속 범위·백업/복원|
|[STEP14 실제 결과](docs/STEP14_RESULT.md)|샘플AI4요청/2세션·저장/읽기·지도키전달 수정·프로세스 정리|
|[STEP15 마감 기록](docs/STEP15_RESULT.md)|문서 검토/구문·보관 범위와 이번 미실행 항목|

현재3곳의 읽기 시연 통합은 마감했다. 수동 환경 수집·실제 수종/운영/안전·연구 운영·새 샘플AI 안정성 검증은 이번 범위 밖이며 자동 진행하지 않는다. 추가2곳/기관 자료요청·R2 활성화는 보류한다. .env/계정/연구·자동 설정과 원PRD를 보존하고 GitHub는 기존 승인된 main 일반 push, Drive 업로드는 보류·비밀값 제외 로컬 소스 백업으로 보관한다.

### 과거 장소·자료요청 준비 이력 — 현재는 자료요청 보류

아래 장소 등록·자료요청 준비는 당시 결과를 보존한 기록이다. 남아 있는 다음 제출/인증 안내는 현재 작업 지시가 아니며 최신 개발 범위는 위3곳 계획을 따른다.

[카카오맵 재확인 결과](docs/MAP_DISPLAY_RESULT.md): 도메인 등록 후 두 개발 주소의 SDK200, 실제 지도·마커2개·목록/마커 선택 연동과 크기 변경 후 표시를 확인했다. 자동 모니터링은 비활성이다.

칠보산 정상 이정표를 지도 표시용 대표점으로 채택하고 [DB 등록 준비안](docs/CHILBO_REGISTRATION_PREPARATION.md)·제안 SQL10/해시를 작성했다. 실제 DB 등록은 미승인·미실행이며 기존 실제2곳을 유지한다. 용화사 입구/길찾기 목적지와 분리하고 DB 연결·환경 수집 없이 자동 비활성을 유지했다.

[SQL10 전용 실행기](docs/CHILBO_REGISTRATION_RUNNER_RESULT.md)는 구현·오프라인 빌드·DB 없는 수동 CLI10건 확인을 완료했다. `pwsh -NoProfile -File scripts/Invoke-ChilboRegistration.ps1`은 기본 미리보기만 수행한다. 실제 DB 읽기/등록은 실행하지 않았으며 다음 권고는 별도 승인한 읽기 사전 점검이다. 자동 모니터링은 비활성으로 유지한다.

후속 승인으로 [DB 읽기 사전 점검](docs/CHILBO_REGISTRATION_PREFLIGHT.md)을 완료했다. 2026-12-14 15:29 KST 기준 실제2/샘플1·칠보 중복 후보0·forests 구조/SELECT 검사 통과, 읽기 롤백 종료다. 실제 INSERT·시퀀스 권한/등록·지도3마커는 미확인이며 실제 등록/사후 확인은 별도 승인 대상이다. 환경 수집·자동 활성화는 하지 않았다.

최신 후속 결과: [칠보산 등록·지도 확인](docs/CHILBO_REGISTRATION_RESULT.md)을 완료했다. ID3·37.260598/126.932081·기존3행 보존/새 연결 검증, 목록/raw 상세200·실제3마커와 칠보 선택을 확인했다. 환경 수집 없이 자동 비활성·시도0을 확인하고 소유 프로세스를 종료했다. 위 준비/읽기 당시 미등록 표현은 이 결과로 갱신한다.

[부곡·대부도 공간자료 후속 검토](docs/BUGOK_DAEBU_SPATIAL_FOLLOWUP.md)에서 부곡 유아숲체험원의 공식 지도점과 WGS84 입력 근거를 확보했다. 산림욕장 전체/입구 대표점으로는 미채택이며 대부도 대표점/전체 필지도 미확보다. 두 곳 등록 보류·환경 수집 없음·자동 비활성은 유지한다. 다음 후보는 관리기관 확인용 자료요청서 초안 작성이며 실제 발송은 포함하지 않는다.

[관리기관 자료요청서 초안](docs/SPATIAL_DATA_REQUEST_DRAFTS.md)을 작성했다. 부곡·대부도별 복사용 본문과 좌표계/지점 역할·배치도/필지·이용 조건의 회신 확인표를 포함한다. 담당/제출 경로는 미확인이고 개인정보 입력·기관 연락·발송/접수·회신은 없다. 초안 사용자 검토와 실제 제출 승인을 구분하며 DB/환경 수집·자동 활성화는 하지 않는다.

후속 [담당·제출 경로 확인](docs/SPATIAL_DATA_SUBMISSION_GUIDE.md)에서 부곡 녹지과031-481-2406·대부도 대부개발과031-481-6992와 시청의 국민신문고/정보공개포털 안내를 확인했다. 신청 폼/본인인증 이후 접수 동작은 미검증이다. 초안 수신 후보를 갱신했으며 실제 연락·로그인/개인정보 입력·발송/접수·DB/환경 수집은 하지 않았다.

[권장 채널·최종 요청 본문](docs/SPATIAL_DATA_FINAL_REQUESTS.md)을 정리했다. 기존 배치도·편입조서·좌표 자료 확보를 위해 정보공개포털/안산시/장소별2건을 권고하며, 지점 해석 질의는 자료 확인 후 필요할 때 일반 민원으로 분리한다. 최종 검토용 본문2개만 작성했고 실제 제출/개인정보 입력 없이 자동 모니터링 비활성을 유지했다.

사용자가 정보공개포털/안산시/2건 준비를 선택해 [입력 항목·제출 절차](docs/INFORMATION_DISCLOSURE_PREPARATION.md)와 개인정보 없는 복사용 텍스트2개를 만들었다. 공식 메인·로그인/비회원 정보입력 화면에서 빈 필드만 확인했고 값 입력·안내 확인란 선택·인증/청구서 작성/임시저장·접수는 하지 않았다. 실제 제출 금지·자동 비활성은 유지한다.

## 이전 단계별 기록

아래 내용은 당시 계획/승인/확인을 보존한 이력이다. 과거의 “현재/다음 승인” 표현이나 실행 명령은 새 실행 권한을 뜻하지 않는다. 최신 사실/제한은 위 문서와 DECISIONS·PROGRESS·VERIFICATION의 최신 절을 따른다.

현재 다음 승인안은 [C3-B 제한 관측 구현 범위](docs/STEP13_C3B_SCOPE.md)다. 우선 비활성 코드·읽기 상태 표시/출처 구분을 제안하며 기존 활성화/주기 기동 차단과 타이머 미등록을 유지한다. 실제 제한 실행은 쿼터·DB 저장 상한·대상 정책·시작/종료 및 별도 활성화 릴리스 승인 후다. 사용자 승인 후 비활성 코드를 구현·수동 확인했다. [수동 절차](docs/MANUAL_SCENARIOS_STEP13_C3.md)·[정제 결과](docs/step13_c3b_verification.json)를 참고한다. 상태는 IMPLEMENTED_DISABLED이고 실행 진입점은 환경변수로 해제할 수 없는 차단 상태다. 외부 수집/새 DB 쓰기를 실행하지 않았다.

다음 검토는 [C3 자동 모니터링 계획·승인 사항](docs/STEP13_C3_PLAN.md)이다. 비활성 준비 구현(A)→제한 관측 실행(B)→실제 제안 운영(C)을 분리했다. 현재 자동 실행·주기 지정 차단을 유지하며, 우선 권고는 타이머/새 쓰기 없는 C3-A 대상 조회·읽기 진단 준비다. C3-A는 사용자 승인 후 구현·읽기 확인했다. [로컬 읽기 진단](docs/MANUAL_SCENARIOS_STEP13_C3.md)은 실제 대상0·샘플11 제외를 확인했고 전후 DB 감사는 불변이었다. 자동 활성화/주기 지정 차단과 C3-B 별도 승인을 유지한다.

다음 승인안은 [C2-B 가상 제안·알림·승인 수동 시연](docs/STEP13_C2B_REVIEW.md)이다. 기존 샘플 한 곳·서버 소유 가상 운영 시나리오와 시연 전용 만료·최대3건 상태 전이를 구체화했다. 사용자 승인 후 구현·수동 확인했다. 가상 제안3건은 APPROVED/REJECTED/EXPIRED 각1건이며 검증 일정9~11은 모두 취소했다. [수동 절차](docs/MANUAL_SCENARIOS_STEP13_C2B.md)·[정제 결과](docs/step13_c2b_verification.json)를 참고한다. 기본 비활성·실제 UNKNOWN/자동 운영 차단은 유지한다.

다음 작업 승인안: [13-C2 수동 대안 요청·승인 경계 계획](docs/STEP13_C2_PLAN.md). 현재 UNKNOWN 자료로는 새 제안/승인 성공을 검증할 수 없어 C2-A 방어형 연결과 C2-B 근거 확보·생성/승인을 분리했다. C2-A는 사용자 승인 후 구현·수동 확인했다. 수동 대안 요청은 UNKNOWN 근거로 UNAVAILABLE을 반환하며 승인 API는 준비 전 쓰기를 차단한다. [수동 절차](docs/MANUAL_SCENARIOS_STEP13_C2.md)·[검증 결과](docs/step13_c2a_verification.json)를 참고한다. C2-B/C3는 별도 승인 전이다.
연구 논문 기반 피톤치드 추정 및 능동형 산림욕 플래너. STEP10 실행 기반/STEP11 실제2곳·환경 연결, STEP12 계산·분석/대화 API·단일 Agent를 구현했다. 승인된 가상 샘플1곳/원천7행을 별도 등록했고 샘플 AVAILABLE 저장·재사용/프로필 분리와 실제 DRAFT 차단을 확인했다. 명시 gemma4:e2b·제한 입력의 샘플 참고 시연 범위를 확정했다. 자유로운 문장·후속 요청의 정확성은 미완료이며 STEP13-A 조회·지도 로더·상세/차트·비교·제한 샘플 플래너 화면을 구현했다. 지도 정상 연결은 미확인이다. STEP13-B의 명시 동의 샘플 일정 CRUD·제안/알림 읽기를 구현했으며 실제 일정 저장·모니터링·제안/알림 생성은 제한 또는 별도 승인 대기다.
## 시작
작업 전 AGENTS.md, docs/PLAN.md, PROGRESS.md, DECISIONS.md를 읽고 단계 승인을 받는다. 기존 파일을 무조건 덮어쓰지 않는다. Spring/Python은 .env를 자동으로 읽지 않는다. 루트 .env.example은 사용자 변경으로 삭제됐으며 재생성하지 않는다. 비밀값은 환경변수로 주입하고 GitHub/Drive/로그에 기록하지 않는다.
## 저장소
GitHub: https://github.com/shinohshim-cyber/forest_agent.git
Drive: https://drive.google.com/drive/folders/1nqOwBMQnK2nAjqvzuVJpAsEZ_VRK-D0Z
## 문서
설계 v1.1 원본, API v1.2, Agent v1.3, 최신 정책 DECISIONS.md. 승인된 스키마·모델/장소 SQL 적용 상태는 DATABASE_STEP11/VERIFICATION을 따른다. 자동 테스트 및 스타일 검사 제외.

승인된 범위·미확정 사항·환경·변경 파일은 [STEP12 작업 계획](docs/STEP12_PLAN.md), 구현 계약은 [STEP12 API](docs/API_SPEC_STEP12.md), 직접 실행 절차는 [수동 확인 안내](docs/MANUAL_SCENARIOS_STEP12.md)에 정리했다. 연구 모델은 운영 범위 미검증으로 실제 계산 UNAVAILABLE, 미래 대기질이 없으면 종합 점수null이다. 샘플 계산 성공을 실제 추천/건강·안전 검증으로 표시하지 않는다.

STEP12 서버는 루트에서 `./scripts/Invoke-Step12Server.ps1 -Service Ai -EnvFile .env`, 다른 터미널에서 `./scripts/Invoke-Step12Server.ps1 -Service Spring -EnvFile .env -SpringProfile bootstrap`으로 명시 주입할 수 있다. 같은 INTERNAL_API_TOKEN이 필요하며 도구가 비밀값을 생성/출력하거나 .env를 수정하지 않는다. DB 연결이 가능한 경우에만 `-SpringProfile db -SslMode disable -EnvironmentReferencePolicy`로 승인된 개인 시연용 설정을 선택한다. 종료 시 프로세스 환경을 복원한다.

승인된 모델 비교는 Ai 명령에 `-OllamaModel gemma4:e2b`를 명시해 재현한다. 선택된 Provider가 ollama일 때만 EnvFile의 모델보다 우선해 해당 프로세스에 적용하며 다운로드/자동 전환·기본 모델 채택은 수행하지 않는다. `.env`의 내부 토큰이 공란이면 이미 주입한 프로세스 토큰을 유지하고, 양쪽 모두 없으면 기동을 거부한다. 두 서버에 동일 토큰을 제공한다. [비교 결과](docs/step12_recommendation_verification.json)의8.859초는 최종 수동1회 관측이며 첫 실행/응답시간 보장이 아니다.

최신 [반복 확인](docs/step12_stability_verification.json)에서는 `방문일은 2027-07-10입니다. 피톤치드 우선으로 산림을 추천해주세요.`라는 전체 문장이 샘플 참고3개를 반복 반환했다. 짧은 날짜 표현의 startDate 누락과 날짜 보충 후속502는 남아 있어 제한 없는 자연어 안정성은 미완료다. 기본 gemma2는 새 프롬프트에서 재확인하지 않았으며 Groq는 미설정/미실행이다. 실제 연구 계산과 안전 추천의 제한은 유지한다.

[시연 모델·입력 범위](docs/STEP12_DEMO_SCOPE_REVIEW.md)는 사용자 확정 완료다. .env/기본 선택은 유지하며 시연 실행에 gemma4:e2b를 명시한다. [STEP13 계획](docs/STEP13_PLAN.md)의13-A는 사용자 승인 후 구현/수동 확인했다. [화면 실행·API 연결/수동 절차](docs/MANUAL_SCENARIOS_STEP13_A.md)를 참고한다. 실제 지도 SDK 연결은 실패 대체 화면만 확인했고 정상 마커/동기화는 미확인이다. 13-B는 사용자 승인 후 구현했다. [저장 정책/API 계약](docs/API_SPEC_STEP13.md)과 [일정 수동 확인](docs/MANUAL_SCENARIOS_STEP13_B.md)을 참고한다. plan-storage-v1은 명시 동의한 가상 샘플만 저장하며 실제 UNKNOWN을 거부한다. 13-C 모니터링·제안/알림 생성·승인/거절·읽음 변경은 별도 정책/구현 승인 범위다. 2026-12-11 DB 재접속 후 최종 보강 코드의 샘플 생성·논리 취소 재검증까지 완료했다. 결과와 남은 미확인은 [VERIFICATION](docs/VERIFICATION.md)의 최신 절을 따른다.

연결 문제는 `./scripts/Invoke-DbConnectivity.ps1`로 자격증명 없는 DNS/TCP 점검, 저장 결과는 `./scripts/Invoke-DbPreflight.ps1 -EnvFile .env -Jdbc -SslMode disable -InspectStep12`로 읽기 전용 개수/상태/FK 점검을 할 수 있다. [샘플7행 등록 기록](docs/SAMPLE_DATA_STEP12_REVIEW.md)은 승인 후 적용 완료다. SQL09/ApplyApprovedSample은 재실행하지 않는다. 현재 샘플 확인은 같은 읽기 도구의 `-InspectSample`을 사용한다. 가상 입력/고정2027-07-10 시각과 실제 정보를 구분한다.

## 로컬 실행 (PowerShell)

Node 24, Java/JDK 21, Python 3.12가 필요하다. 정확한 의존성은 [DEPENDENCIES](docs/DEPENDENCIES.md)를 참고한다. 서버 두 터미널에 동일한 로컬 내부 토큰을 환경변수로 주입한다. 아래 안내용 문자열을 그대로 사용하지 않고 로컬에서 생성한 값을 사용한다. 토큰을 채팅/로그/스크린샷에 출력하지 않는다.

터미널 1 — FastAPI:

```powershell
cd D:\Projects\forest_agent\ai-server
python -m venv .venv
./.venv/Scripts/python.exe -m pip install -r requirements.txt
$env:INTERNAL_API_TOKEN = '<로컬 내부 토큰>'
./.venv/Scripts/python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

LLM_PROVIDER와 Groq/Ollama 모델은 실제 사용할 모델 확정 후 환경변수로 주입한다. 지금은 모델 없이 health만 확인할 수 있다. 자동 Provider 전환은 없다.

터미널 2 — Spring:

```powershell
cd D:\Projects\forest_agent\backend
$env:INTERNAL_API_TOKEN = '<FastAPI와 동일한 로컬 내부 토큰>'
$env:SPRING_PROFILES_ACTIVE = 'bootstrap'
$env:AI_SERVER_URL = 'http://127.0.0.1:8000'
./gradlew.bat bootJar -x test
java -jar build/libs/forest-agent-0.1.0.jar
```

bootstrap은 DB 자동 구성을 명시적으로 제외하며 DB 미연결을 표시한다. db 프로필은 승인된 신규 DB가 준비된 후에만 사용한다. ddl-auto=validate, open-in-view=false, SQL 자동 실행 비활성이다. bootstrap과 db는 정확히 하나만 활성화해야 한다. STEP 10에서 DB 접속/SQL 실행은 하지 않았다.

터미널 3 — React:

```powershell
cd D:\Projects\forest_agent\frontend
npm ci
npm run dev
```

브라우저: http://127.0.0.1:5173 . 프론트 빌드: `npm run build`. Vite는 frontend/.env의 VITE_ 변수만 공개한다. DB/REST 키나 내부 토큰에 VITE_ 접두사를 붙이지 않는다. 기본 /api 프록시는 127.0.0.1:8080이다. 세 서비스는 loopback에 바인딩하며 개인 시연 전용이다. 프록시 없는 정적 호스팅은 구성하지 않았다. 실행 터미널에서 Ctrl+C로 종료한다.

## 수동 상태 조회

```powershell
Invoke-RestMethod http://127.0.0.1:8000/health
Invoke-RestMethod http://127.0.0.1:8080/api/health
Invoke-RestMethod http://127.0.0.1:8080/api/health/ai
```

health는 프로세스 상태와 LLM 설정 여부만 제공한다. providerConfigured=true도 실제 추론 성공을 뜻하지 않는다. STEP 10 상태 조회는 [API 보완](docs/API_SPEC_STEP10.md), STEP 11 내부 읽기 경로는 아래 보완 문서를 참고한다. 실제 결과는 [수동 확인 기록](docs/VERIFICATION.md)에 구분한다.

## STEP 11 현재 상태

JPA 13개 테이블과 산림·환경 조회/내부 읽기 API, 기상청·에어코리아·Kakao Client를 구현했다. DB 프로필/JPA validate와 실제 장소2곳의 목록·상세/샘플 분리·내부 인증을 확인했다. 두 장소의 승인된 환경 연결·첫 저장/중복 방지도 확인했다. bootstrap 모드의 DB 기능은503으로 구분한다. API 상세는 [STEP 11 보완](docs/API_SPEC_STEP11.md) 참조.

Cloudtype 엔드포인트의 TLS_NOT_SUPPORTED/08004 확인 후 사용자가 개인 시연용 명시 disable 예외를 승인했다. 사용자가 만든 forest_agent에 승인된 스키마·DRAFT 모델을 적용하고 기존 .env 계정으로 JPA/API를 확인했다. 후속 승인으로 실제 장소2곳과 기상/대기 스냅샷을 저장했다. [DB 적용 기록](docs/DATABASE_STEP11.md)과 [수원·안산 후보/공급원 상태](docs/DATA_SOURCES_STEP11.md)를 참고한다.

```powershell
# 루트에서 명시적으로 DB 변수만 임시 주입하는 읽기 전용 점검. 값은 출력하지 않음.
./scripts/Invoke-DbPreflight.ps1 -EnvFile .env -Jdbc
```

개인 시연용 지정 대상에 한해 사용자가 명시 승인한 비암호화 접속 예외는 [최신 결정](docs/DECISIONS.md)을 따른다. 기본 SSL 모드는 require로 유지하며 자동 전환하지 않는다. 승인된 예외 점검은 `./scripts/Invoke-DbPreflight.ps1 -EnvFile .env -Jdbc -SslMode disable`로 실행한다. 앱 실행도 해당 터미널에서 DB_SSL_MODE=disable을 명시해야 하며 루트 .env를 수정하거나 자동 로딩하지 않는다. 사용자 선택에 따라 기존 관리자 계정을 개발 확인에 사용했으며 최소권한 계정으로 표시하지 않는다. 이미 완료된 스키마 적용 옵션(-ApplyApprovedSchema)이나 철회된 SQL07을 실행하지 않는다. 지원팀 문의는 진행하지 않는다.

서버 실행에는 DB_HOST/DB_PORT/DB_NAME/DB_USERNAME/DB_PASSWORD/DB_SSL_MODE, 선택 DB_SSL_ROOT_CERT, INTERNAL_API_TOKEN을 OS/IDE에서 주입한다. 신규 계정 생성 없이 기존 계정을 유지하라는 사용자 지시를 적용한다. 외부 API는 KMA_API_KEY/AIRKOREA_API_KEY/KAKAO_REST_API_KEY, 검증된 forest_sources.yml과 신선도/발표 지연 정책이 필요하다. 공공 API 키는 포털의 Decoding 키를 환경변수로 제공하며 URI 인코딩은 Client가 한 번 수행한다. API 키/URI 원문 logging을 활성화하지 않는다.

## 외부 공급원 수동 확인

빌드한 JAR로 `./scripts/Invoke-ExternalApiPreflight.ps1 -EnvFile .env`를 실행하면 DB 없이 공식 문서 예제 격자/관측소로 기존 Spring Client의 키·응답 파싱을 확인한다. 키는 명시적으로만 임시 주입하며 출력하지 않는다. `-AirDiagnostic`은 고정 관측소의 응답 코드·시각 형식만 확인한다. 이 도구는 산림별 격자/관측소 매핑이나 환경 저장을 수행하지 않는다.

`-StationEvidence`는 같은 AIRKOREA_API_KEY로 별도 측정소정보 서비스의 수원·안산 후보를 조회한다. 대기오염정보(ArpltnInforInqireSvc)와 측정소정보(MsrstnInfoInqireSvc)는 구분한다. 좌표 정밀도 파서 보완 후 각각8곳/총16곳의 위경도를 확인했고 지역 외 검색 결과1곳은 제외했다. 산림별 매핑은 [대표점 검토](docs/FOREST_MAPPING_REVIEW.md)를 따른다. `-WeatherDiagnostic`은 첫 페이지의 풍속·강수 구간 형식을 확인한다. 연장 예보의 정성 코드를 물리량으로 변환하지 않고 풍속·강수량을 null로 보존한다. 최신 수동 확인은 VERIFICATION.md를 따른다.

기상청69시각과 에어코리아 관측의 실제 파싱을 확인했고24:00 표기를 보완했다. 초기5곳은 사용자 선택으로 범위만 확정됐으며 대표 좌표/기상 격자/대기 관측소/수종은 대기다. [등록 전 검토](docs/FOREST_SEED_REVIEW.md)를 참고한다. Kakao 응답 좌표를 seed 파일이나 DB로 복사하지 않는다.

독립 공식 WGS84 원본2곳(광교산 산림욕장 ID1·노적봉공원 ID2)을 사용자 승인 후 SQL08로 등록했다. SQL08/스키마 적용 옵션은 재실행하지 않는다. 읽기 확인은 `./scripts/Invoke-DbPreflight.ps1 -EnvFile .env -Jdbc -SslMode disable -InspectPlaces`로 수행한다. 승인된 환경 매핑으로 기상132행·대기2행의 최초 저장/재조회 중복 방지를 확인했다. [환경 연결 근거/한계](docs/ENVIRONMENT_MAPPING_REVIEW.md)와 VERIFICATION을 따른다. 나머지3곳·수종·운영/안전·미래 대기질은 대기다.

환경 조회용 db 서버는 기존 DB/API/내부 토큰 외에 승인된 정책값을 같은 실행 프로세스에 명시 주입한다. 정책 버전은 public-env-20261209-v1이며 .env 자동 로딩이나 영구 환경 변경은 없다. 미설정이면 환경 조회는 UNAVAILABLE이다.

```powershell
$env:WEATHER_PUBLICATION_DELAY_MINUTES = '10'
$env:WEATHER_MAX_AGE_MINUTES = '240'
$env:AIR_MAX_AGE_MINUTES = '120'
```

오프라인 매핑 근거 대조는 `python scripts/review_environment_mapping.py`, DB 없는 공급원 읽기 확인은 `./scripts/Invoke-ExternalApiPreflight.ps1 -EnvFile .env -MappingEvidence`다. 실제 On-Demand 환경 API는 스냅샷을 저장하므로 단순 공급원 진단과 구분한다. 검증용 서버는 확인 후 종료했다.

[13-C 작업안](docs/STEP13_C_PLAN.md)의13-C1은 사용자 승인 후 구현했다. 명시 수동평가·UNKNOWN 요약·로그 재사용·기존 제안 거절/알림 읽음을 연결했다. [C1 수동 절차](docs/MANUAL_SCENARIOS_STEP13_C1.md)를 참고한다. 현재 실제 제안/알림이 없어 정상 거절/읽음 전이는 미확인이다. 자동 Scheduler·새 제안/알림 생성·승인에 의한 일정 변경과 주기/임계값/만료·합성 시나리오는 별도 승인 범위다.

## 2026-12-11 — C3 활성화 전 조건 검토

[활성화 릴리스·실제 시험 검토안](docs/STEP13_C3_ACTIVATION_REVIEW.md)에 실행 차단/상태 표시 보완, 실제 일정 저장 정책·대상, 공급원별/일일/시험 쿼터·예약행 상한, 종료/중지/복구 및 R0~R3 별도 승인을 정리했다. 이번에는 문서만 변경했으며 자동 모니터링은 비활성이다. 다음 권고는 R0 준비 조건 확인이며 소스 구현·정책 적용·실제 시험은 별도 승인 전이다.

## 2026-12-11 — R1 기본 비활성 릴리스

[구현·수동 확인](docs/STEP13_C3_R1_RELEASE.md): 조건부 타이머·필수 실행 설정/대상 ID·cycle/시험 누적 예산·종료/중지/로컬 당일 재시작 차단과 상태 표시를 준비했다. 기본 비활성/타이머 미등록이며 이번 실제 관측·DB/공급원 호출0이다. Java/Frontend 빌드·객체64항목·비활성 Spring 구성·bootstrap API·컴포넌트 PC/모바일을 확인했다. R2 실제 활성화는 별도 승인 전이며 R0에서 제외한 저장량 산정·정책 검토를 재개하지 않았다.

## 2026-12-11 — R2 제한 실제 시험 조건 정리

[R2 검토안](docs/STEP13_C3_R2_TRIAL_REVIEW.md)에 릴리스/대상·쿼터·상한·시험 시각/종료 방식, 빈 대상/양성 시험 구분, 실제 부작용/중지·당일 재시작 제약과 승인 카드를 정리했다. 실행값은 미확정이며 이번에는 문서만 변경했다. 자동 모니터링은 활성화하지 않았고 저장량 산정·저장 정책 검토 제외를 유지한다.

## 2026-12-11 — R2 실제 일정·내부 토큰 준비 계획

[준비 계획·승인 사항](docs/STEP13_C3_R2_TARGET_TOKEN_PLAN.md)에 공통 토큰 실행기/DB 없는 인증 확인, 별도 관측 시험 정책 선택·코드 준비, 실제 일정1건 등록/논리 취소, 최종 R2 실행 승인을 분리했다. 이번에는 문서만 작성했으며 정책/일정·토큰/서버·자동 모니터링은 변경/실행하지 않았다. 다음 권고는 토큰 준비 A만이다.

## 2026-12-14 — 준비 A 공통 토큰·DB 없는 인증 확인

[진단 실행기](docs/INTERNAL_AUTH_PREFLIGHT.md)를 추가했다. 기본은 무실행이며 명시 -Verify에서만 임시 공통 토큰을 두 자식 환경에 전달해 bootstrap Spring/FastAPI의 로컬 인증8회 후 종료한다. 최종8회 모두예상일치·환경/보호파일불변·소유프로세스종료와포트해제를확인했다. 토큰파일/일정/정책변경·DB/공급원/LLM·자동모니터링은없으며준비B/C/R2는별도승인전이다.

## 2026-12-14 — 준비 B 관측 시험 정책·구현 범위 검토

[준비 B 검토안](docs/STEP13_C3_PREPARATION_B_SCOPE.md)에 시험 전용 정책/12키 계약·등록 CLI/중복·쓰기 차단·조회/감사/화면·DB 없는 수동 확인과 승인 구분을 정리했다. 정책/소스 구현·실제 일정/자동 활성화는 아직 수행하지 않았다. 기본 plan-storage-v1의 실제 저장 차단은 유지하며, 다음은 검토안의 정책 계약·비활성 코드 구현 범위 승인이다.

## 2026-12-14 — 준비 B 관측 시험 정책·비활성 구현

[구현·수동 확인](docs/STEP13_C3_PREPARATION_B_IMPLEMENTATION.md): plan-observation-trial-v1/OBSERVATION_TRIAL 전용 로컬 CLI·일반 동작 차단·목적별 DTO/화면·감사 코드를 준비했다. 기본 무실행/자동 비활성이며 DB 없는 객체54항목·Frontend30항목·실행기9경우와 빌드·안내 컴포넌트를 확인했다. 실제 DB/등록/취소·감사·자동 관측은 실행하지 않았다. 다음은 준비 C 승인 카드 작성이며 실제 쓰기/R2는 별도 승인이다.

## 2026-12-14 — 준비 C 실제 일정 승인 카드

[준비 C 카드](docs/STEP13_C3_PREPARATION_C_REVIEW.md)에 제한 DB 읽기 사전 확인과 이후 실제 시험1건 등록/유지·논리 취소의 승인 범위를 정리했다. 다음 권고는 C-읽기만이며, 쓰기 카드는 현재 장소/중복·정확한 기간/참조/취소 시점 확인 전 DRAFT_NOT_READY다. 이번에는 문서만 작성했고 DB/일정/자동 모니터링을 실행하지 않았다.

## 2026-12-14 — 준비 C 제한 읽기 확인

[진단 결과·등록 검토안](docs/STEP13_C3_PREPARATION_C_READ.md): 지정 DB readOnly/REPEATABLE_READ·광교산ID1/실제·모델DRAFT·필요 권한·시험0/활성 기간0을 확인했다. 출력 인코딩 보완 뒤 최종09:54:22KST 읽기·rollback/close·환경 불변을 확인했다. 12/16 10~11시 KST 시험1건 등록/유지안을 제시했으며 실제 등록/취소·자동 모니터링은 하지 않았다. 쓰기는 별도 승인 전이다.

## 2026-12-14 — 준비 C 실제 시험 일정 등록

[등록·독립 읽기 결과](docs/STEP13_C3_PREPARATION_C_REGISTRATION.md): 승인한 광교산ID1·2026-12-16 10~11시KST·고정참조로 신규 일정 **ID12/version0/SCHEDULED**를 등록했다. 등록기1회·동일참조1행/기간·목적12키/null참조·제안0을 별도 읽기로 확인했다. 일정은 유지하며 취소·자동 모니터링은 실행하지 않았다. 다음은 이 ID를 반영한 R2 조건/승인 카드 정리다.

## 2026-12-14 — ID12 R2 카드·통합 마감 전환안

[ID12 제한 시험 카드](docs/STEP13_C3_R2_ID12_CARD.md)에 1대상/1cycle·시간/HTTP/예약 상한 후보와 미확인 쿼터·내부 세션/최종 실행 승인 조건을 반영했다. DRAFT_NOT_READY로 자동 비활성·ID12 유지다. 마감 지연을 줄이기 위해 R2를 보류하고 [STEP14 통합 수동 확인안](docs/STEP14_PLAN.md)의 자동 비활성/제한 샘플 동선을 먼저 확인하는 승인을 권고한다. 이번에는 문서만 작성했다.

## 2026-12-14 — STEP14 통합 수동 확인·지도 설정 수정

[실제 결과/한계](docs/STEP14_RESULT.md)와 [정제 증거](docs/step14_verification.json)를 기록했다. Java/Frontend빌드·Python기동/공통인증·샘플상세/비교·AI4요청/2세션·일정/알림읽기·PC/모바일을 확인했다. 루트 .env의 기존 공개 Kakao JavaScript키만 명시적으로 읽도록 Vite설정을 수정했고 환경파일은 그대로다. SDK 정상표시는 미확인이다. ID12불변·자동비활성·검증프로세스종료/환경복원을 확인했으며 다음은 STEP15 마감 문서다.
