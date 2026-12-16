# 다른 PC 작업 재개 안내 — 2026-12-16

## 인계 상태

오늘 이 PC에서의 제품 작업을 마치고 사용자 요청으로 지정 Google Drive 폴더에 비밀값 제외 인계 패키지를 업로드한다. 최신 실제 확인은 [E3 노적봉공원](PERSONAL_DEMO_SELECTED_LIVE_RESULT.md): Groq SEARCH_FOREST/ANSWERED·대화67/메시지130·131·독립 SQL SUCCESS다. 이전 칠보산 실제 조회와 E2의3곳 선택/합계1회·로컬 경계 확인도 보존한다. 광교산 문장의 실제 모델 해석·일반 추천/연구 운영·상시 운영은 미완료다.

작업용 포트5173/18081/18083/8080/8000이 비어 있음을 확인했다. 프로젝트/사용자 파일·이력/당일claim을 삭제하거나 사용자 앱을 강제 종료하지 않는다. 기존 소스 백업은 보존하고 이번 인계 자료만 날짜별 폴더로 묶는다. 현재DB 접속/새 추론/수집·관측은 이 인계 작업에서 실행하지 않는다.

## 패키지 구성

- project/: 패키지 manifest의 archiveCommit에 해당하는 Git HEAD 소스/문서. .git/환경 비밀값·설치 패키지·캐시/로그·빌드 산출물/기존 백업 제외.
- handoff/START_HERE.md: 이 안내의 독립 복사본.
- handoff/uncommitted-local-settings.patch: 이 PC의 사용자 미커밋 .gitignore/Gradle Wrapper 변경. 원본은 그대로 두며 자동 적용하지 않는다.
- handoff/generated-bin-inventory.json: 사용자 untracked backend/bin의 경로/크기/해시 목록. 컴파일 파일은 소스에서 재생성하며 원본은 이 PC에 보존한다.
- handoff/environment-keys.env.example: 로컬 환경변수 이름만 추출한 빈 양식. 실제 .env/계정/비밀번호·키/토큰은 업로드하지 않는다.
- handoff/monitoring/2026-12-16.claimed: 기존0바이트 당일 관측 실행 방지 표식 복사본. .runtime 전체/프로세스 잠금 파일은 옮기지 않는다.
- handoff/CONTENTS.json: 기준 커밋·포함/제외 및 로컬 변경/표식 해시. 외부 manifest는 ZIP SHA256/크기·Drive 검증 결과와 GitHub 상태를 기록한다.

ZIP은 DB 덤프/설치 환경 전체 복제본이 아니다. Cloudtype의 기존 forest_agent 데이터는 원격DB에 유지하며 DB 재생성/SQL/seed를 실행하지 않는다. .env의 실제 값은 이 PC 원본을 보존한다. 다른 PC에는 사용자가 승인한 별도 보안 수단으로 준비해야 하며 이 공개되지 않은 인계 ZIP에도 포함하지 않는다.

## 새 PC 준비 순서

1. GitHub main을 clone/pull하거나 패키지 project/를 사용한다. Git 이력을 유지하려면 clone을 권장한다. 최종 receiptCommit과 archiveCommit이 다르면 후자는 ZIP 소스 기준, 전자는 업로드 영수증 문서만 추가한 후속 커밋인지 diff로 확인한다. 패치를 자동 적용하지 않는다.

```powershell
git clone https://github.com/shinohshim-cyber/forest_agent.git D:\Projects\forest_agent
Set-Location D:\Projects\forest_agent
git status --short
git log -1 --oneline
```

2. AGENTS.md→README→PLAN/PROGRESS/DECISIONS→이 안내와 E3 결과를 읽는다. 새 PC의 기존 작업이 있으면 덮어쓰지 않는다. archiveCommit은 외부 manifest/CONTENTS에서 확인하고 ZIP SHA256도 대조한다.
3. 기존 확인 환경은 Windows Python3.12.6/Java21.0.13.1/Node24.22.1/npm11.19.1이다. package-lock/requirements.txt의 고정 의존성을 사용하며 임의 업데이트하지 않는다. 이 문서는 새 PC의 호환성을 이미 검증한 결과가 아니다.
4. Git에 저장된 Gradle Wrapper8.14.3을 사용한다. 별도 보관한 로컬 패치는9.7.1 URL에8.14.3 체크섬이 남아 있어 그대로 적용/실행하지 않는다. 변경 권한을 사용자가 새로 정하기 전에는 기존 Git 설정을 유지한다.

```powershell
Set-Location D:\Projects\forest_agent\frontend
npm ci
npm run build
Set-Location D:\Projects\forest_agent
py -3.12 -m venv ai-server/.venv
ai-server/.venv/Scripts/python.exe -m pip install -r ai-server/requirements.txt
Set-Location D:\Projects\forest_agent\backend
.\gradlew.bat bootJar -x test
Set-Location D:\Projects\forest_agent
```

이 설치/빌드 명령은 새 PC에서 별도로 수행할 준비 절차이며 이번 PC 인계에서 실행하지 않았다. 자동 테스트/스타일/CI/CD는 추가하지 않는다. node_modules/.venv/Gradle 캐시/JAR는 ZIP에 없으므로 의존성/빌드가 필요하다.

5. 기존 지정DB svc.sel3.cloudtype.app:31579/forest_agent만 사용한다. 기존 계정/비밀번호 유지·forest_agent_app 생성 금지·JPAvalidate/sql-init never·승인된 개발 SSLdisable 예외를 지킨다. 환경 이름 양식을 참고해 로컬 .env를 별도로 준비하고 값이 Git/Drive에 올라가지 않도록 한다. Groq는 명시 선택이며 모델 자동 전환은 금지한다. 카카오 SDK 키와 도메인 설정은 기존 정책을 따른다.
6. 같은 날짜에 이동한다면 handoff/monitoring/2026-12-16.claimed를 새 프로젝트의 .runtime/monitoring/2026-12-16.claimed로 **기존 파일을 덮어쓰지 않고** 복사한다. 오늘 제한 관측1회는 이미 완료했으며 날짜가 바뀌어도 자동 재실행 승인을 뜻하지 않는다. 잠금파일을 복사하거나 claim을 삭제해 실행을 우회하지 않는다. 기본 모니터링은 계속 비활성이다.
7. 먼저 서비스 없는 preview만 확인한다.

```powershell
python scripts/run_personal_demo.py
```

개인 실제 실행 명령은 [DEMO_RUNBOOK](DEMO_RUNBOOK.md)을 따른다. 시작은 DB 접속을 수반하고 버튼 전송은 실제 Groq 요청/대화 쓰기를 만든다. 이번 PC 이동 지시는 새 PC의 추가 실제 추론/관측을 자동 실행할 권한이 아니다. 새 작업 범위를 확인한 후 진행한다.

## 유지할 제약과 다음 시작점

모니터링 비활성·3장소 합계1회·실패/취소 한도 소모·연구DRAFT/실제UNAVAILABLE·종합null/안전UNKNOWN을 유지한다. E3 완료 승인으로 노적봉/다른 장소 추론을 반복하지 않는다. 다음 PC에서는 환경 복구/서비스 없는 preview 확인을 시작점으로 삼고 제품 기능 개발·새 실제 요청/관측은 해당 범위를 별도 승인한다.

GitHub는 https://github.com/shinohshim-cyber/forest_agent.git 이다. 업로드 목적지는 [지정 Google Drive 폴더](https://drive.google.com/drive/folders/1nqOwBMQnK2nAjqvzuVJpAsEZ_VRK-D0Z)이며 공유권한은 변경하지 않는다. 실제 업로드 성공/검증 ID는 완료 후 PROGRESS/VERIFICATION과 외부 manifest에 기록한다. 과거 “Drive 보류”는 이번 인계 업로드 지시로 해제했으며 향후 임의 업로드/기관 연락 권한으로 확대하지 않는다.
