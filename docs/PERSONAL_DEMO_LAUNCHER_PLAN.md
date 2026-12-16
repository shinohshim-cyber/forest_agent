# 개인 시연 정식 실행기 구성 계획

후속 상태: 사용자 진행 승인으로 [구현·수동 확인](PERSONAL_DEMO_LAUNCHER_RESULT.md)을 완료했다. 아래 계획/아직 파일 없음·승인 요청은 작성 당시 이력이며 최신 실행 명령/제한은 결과와 실행 안내를 따른다.

2026-12-16 KST · 계획만 작성 · 기준 main35dd5fc

실제 Groq 조회·DB 대화 저장·제한 관측1회는 [확인 완료](LIMITED_MONITORING_EXECUTION_RESULT.md)다. 그러나 Groq/관측에 사용한 임시 실행기는 .runtime에 있어 소스 백업에 포함되지 않고, 저장소의 run_readonly_demo.py/vite.readonly.config.ts는 AI 쓰기 요청을 차단한다. 현재 성공 증거와 사용자가 다시 실행할 제품 경로를 구분해야 한다.

## 목표·구현 승인 범위

**한 명령으로 Spring/FastAPI/Vite를 시작하고, 실제 AI 플래너 화면에서 명시된 장소 조회1회와 저장/종료까지 재현할 개인 시연 실행기**를 추가한다. 기본은 미리보기, --start와 --provider groq를 명시해야 기동한다. 모니터링/공급원 수집·일정 변경은 활성화하지 않는다. 오늘 관측 claim/STOP/기존 사용자 프로세스는 그대로 보존한다.

예상 명령(아직 파일 없음/실행하지 않음):

```powershell
python scripts/run_personal_demo.py
python scripts/run_personal_demo.py --start --provider groq --env-file .env --ssl-mode disable
```

실행기에서 내부 공유 토큰을 생성하고 localhost의18081/18083/5173만 사용한다. Groq 키/모델은 FastAPI에만, DB 값은 Spring에만 전달한다. .env 기본Provider=ollama와 DB 정보는 보존한다. 모델은 .env의 GROQ_MODEL을 읽고 없으면 중단하며 자동 전환/다운로드하지 않는다. 공급원 키/수집 신선도는 Spring에 전달하지 않는다. 모니터링/proposals/replan-demo는false, JPAvalidate/sql-init never다.

## 화면/API 범위

- 실제3곳 목록/상세·저장 환경 GET·상태·저장 대화 목록/메시지 GET을 허용한다. 기존 저장 조회 계약·Axios→Controller→View 구조를 유지한다.
- AI 쓰기는 /api/ai/chat의 isSample=false/sessionId 없는 새 대화 **최대1건**만 전달한다. 첫 시연 입력은 “칠보산이라는 이름의 등록된 숲 목록을 보여주세요.”로 고정 검증한다. 다른 문장/후속 세션·샘플 추천/분석·일정/알림 쓰기는 전용 시연 경계에서 명시 오류로 차단한다. 기존 제품 API/일반 Planner의 정책은 바꾸지 않는다.
- 상한은 요청을 upstream에 넘기기 전에 차감한다. 실패/timeout/연결 취소도 소모하며 자동 재전송하지 않는다. 한 실행기에서 Vite만 재기동해 상한을 초기화하지 않고, 자식 종료 시 전체 세션을 종료한다. 브라우저 취소만으로 Spring의 이미 시작한 저장/추론이 롤백된다고 주장하지 않는다.
- 허용된1건도 실제 세션 최대1·사용자1·성공 답변1·실행로그1을 생성하고 상태를 갱신한다. 실패/성공 이력은 자동 삭제하지 않는다. 실제 연구 점수/안전 판정·스냅샷/분석 저장·일정 변경을 이 기능의 결과로 만들지 않는다.
- 실행 안내에 정확한 입력/한도와 “저장 자료 다시 읽기” 의미를 명시한다. 엔지니어링 설정/토큰/키를 제품 화면에 노출하지 않는다. AI 전송은 사용자의 버튼 동작으로만 발생한다.

## 변경 예정 파일

|파일|변경|
|---|---|
|scripts/run_personal_demo.py 신규|명시 Groq·환경 whitelist·공통 토큰·세 서비스 준비/인증·상한 있는 시연 세션·종료/정제 보고|
|frontend/vite.personal.config.ts 신규|실행기 표식 검증·정해진 GET/1회 실제 POST 허용·그 외 요청 차단·고정 loopback upstream|
|frontend/tsconfig.json|신규 Vite 설정을 기존 TypeScript 확인 범위에 포함|
|docs/PERSONAL_DEMO_LAUNCHER_RESULT.md·정제 확인 신규|실제 수동 결과/실패·주입 여부·소유 프로세스/저장 확인|
|README/DEMO_RUNBOOK/PLAN/NEXT_WORK_PLAN/PROGRESS/VERIFICATION/RELEASE_STATUS|실제 가능한 시작/조회/종료 경로와 기능 한계 갱신|

기존 D4 OwnedProcess를 재사용한다. run_readonly_demo.py/기존 읽기 경계·수집 해시 매니페스트·Backend/FastAPI 업무 코드·연구·DDL/계정·.editorconfig·사용자 .gitignore/Wrapper/bin은 변경하지 않는다. 새 의존성·회원 인증/공개 배포·CI/자동 테스트/스타일 검사는 포함하지 않는다.

## 구현 후 수동 확인

1. DB 없는 preview·명시 Provider/키/대상/포트 검증·정제 실패, Python 구문과 기존 Frontend build를 확인한다. 임시 로컬 응답 경계로 잘못된 문장/모드/세션·2번째 전송/다른 쓰기 차단과 upstream으로 전달되지 않음을 확인한다. 임시 도구는 .runtime에만 둔다.
2. 실제 DB/설정으로 세 서비스를1회 기동하고 목록/저장 환경·플래너 화면을 확인한다. 사용자 승인 범위의 새 실제 Groq 조회1건만 버튼으로 전송해 실제 장소 근거·저장 세션/메시지·실행로그를 대조한다. 별도 warm-up/샘플/추가 추론을 하지 않는다. 키/DB가 실패하면 자동 모델 변경·재전송하지 않는다.
3. Enter 또는 명시 duration/EOF로 소유 트리·핸들·포트를 정리하고 시작/종료 모니터링false·기본/사용자 파일 불변·당일claim 보존을 확인한다. 실행하지 않은 사례/현재 DB 장애는 미확인으로 남긴다. 상시 기동을 완료로 주장하지 않는다.
4. PROGRESS/VERIFICATION과 실행 안내를 갱신하고 diff/비밀값을 확인한 승인 파일만 커밋·GitHub 일반 push/원격 대조·로컬 소스 백업한다. Drive/기관 자료요청은 보류한다.

이번은 문서만 작성했으며 새 파일 구현·빌드·서버/DB/AI/관측을 실행하지 않았다. **승인 요청:** 위 정식 실행기/전용 경계3파일 구현·DB 없는 확인과 실제 화면 조회/저장1건의 수동 확인까지 진행한다. [AGENTS.md](../AGENTS.md)의 “다음 단계는 별도 승인”에 따른 새 구현 범위이며 이미 완료한 관측1회를 다시 활성화하는 승인은 포함하지 않는다.
