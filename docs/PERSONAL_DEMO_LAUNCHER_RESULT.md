# 정식 개인 시연 실행기 구현 결과

2026-12-16 KST · [승인된 계획](PERSONAL_DEMO_LAUNCHER_PLAN.md) 구현·화면/저장 확인 완료

저장소에 `scripts/run_personal_demo.py`와 `frontend/vite.personal.config.ts`를 추가하고 신규 설정을 tsconfig에 포함했다. 검증용 .runtime 실행기 없이 명령 하나로 Spring18081/FastAPI18083/Vite5173을 시작하고 Groq 실제 조회·저장·종료를 재현할 수 있다. 기존 읽기 실행기/해시·제품 업무 API/Provider 기본값은 변경하지 않았다.

```powershell
Set-Location D:\Projects\forest_agent
# 미리보기: 환경파일/서비스 접근 없음
python scripts/run_personal_demo.py
# 명시 Groq·환경파일·승인된 개발 SSL 예외로 기동
python scripts/run_personal_demo.py --start --provider groq --env-file .env --ssl-mode disable
```

READY 후 [AI 플래너](http://127.0.0.1:5173/planner)의 실제 자료 모드에서 다음 문장으로 기존 입력을 바꾸고 전송한다.

> 칠보산이라는 이름의 등록된 숲 목록을 보여주세요.

## 동작·제한

- Provider/환경파일을 명시하지 않은 start는 거부한다. Groq 키/모델 누락·지정DB 불일치·포트 점유는 대상 서비스 시작 전에 중단한다. 모델은 로컬 GROQ_MODEL을 사용하고 키는 FastAPI에만, DB 값은 Spring에만 전달한다. 파일의 기본Provider=ollama/DB 정보는 그대로다.
- 전용 Vite 경계는 저장 자료/상태/대화 GET과 지정 문장·isSample=false·sessionId 없는 /ai/chat1건만 전달한다. 다른 문장/후속/샘플·분석/추천/일정 쓰기는 차단한다. 원래 제품의 일반 API 정책을 바꾸지 않는다. 이 경계는 개인 localhost 시연용이며 공개 인증/인가가 아니다.
- 요청을 upstream에 전달하기 전 실행별 chat.claim을 배타 생성한다. 동시 요청·실패·브라우저 취소도 한도를 소모하며 Vite 재시작/HMR로 초기화하지 않는다. 자식 종료를 감지하면 전체 세션을 정리하며 자동 재시작하지 않는다. 이미 시작된 Spring 작업이 브라우저 취소만으로 롤백된다고 보장하지 않는다.
- 모니터링/proposals/demo=false, 공급원 키·수집 신선도는 미전달이다. 기존 관측 당일claim/STOP을 보존한다. JPAvalidate/sql-init never·연구DRAFT/실제점수 미산출·UNKNOWN 정책을 유지한다.
- Enter/EOF/명시 duration/중단으로 소유 Job 트리·핸들·포트를 정리한다. Windows CPython/기존 런타임이 필요하며 다른 사용자 프로세스를 종료하지 않는다. 영구 Provider/환경/연구·계정/키 파일을 수정하지 않는다.

실행기 VERIFIED는 서비스 준비/인증·비활성/보호·정리 확인이다. chatRequestClaimed는 전송 한도 소모 표시이며 AI 성공 판정이 아니다. 실제 AI 성공은 화면 응답과 저장 메시지/실행로그로 별도 확인한다.

## 실제 수동 확인

|확인|결과|
|---|---|
|기본/입력|직접·모듈 preview NOT_STARTED, Provider/환경파일 미명시 거부, Groq 누락 fixture는 서비스0/GROQ_CONFIGURATION_REQUIRED, Python AST/import 통과|
|빌드|npm run build의 TypeScript/Vite 성공. 최종 쿼리 모드 검증 보완 후 다시 통과|
|로컬 차단|잘못된 문장/모드/세션·JSON 오류400,8KB 초과413, 일정/샘플추천/실제분석/샘플 GET403. TRUE 대문자/중복 isSample도 차단. 모두 실제 DB/LLM 없는 fixture|
|동시/재시작|동시2요청 중200/429 각1·upstream POST1. 같은 state의 Vite 재시작 후429·추가 전달0|
|실제 화면|신규 실행기의 READY·내부 인증6건, 실제 모드에서 직접 입력/버튼 전송 후 칠보산 실제 장소 표시. 사용자/답변 세션66·메시지128/129, 추천·점수 미생성|
|저장|Spring 메시지 GET의 USER/ASSISTANT2건과 독립 요청ID SQL의 SUCCESS/groq/qwen/qwen3.8-27b·실제모드·실행로그1을 대조|
|두 번째 전송|화면에서 PERSONAL_DEMO_LIMIT 표시. 신규 실제 세션은1개이며 실제 추론 추가 없음|
|저장 자료 화면|실제3곳 목록, 광교산10~13시 저장 기상3슬롯·신풍동 관측·출처/KST/수집09:23·강수량 결측 미확인을 확인. 새 공급원 수집 아님|
|정리/보호|실제 세 서비스 EOF 정리 VERIFIED·모든 소유 트리/핸들/포트 해제·Groq키/내부토큰 로그검출 없음. 시작/종료 모니터링 비활성·카운터0, ID12 전후 동일·기존 관측claim 보존|

실제 화면 확인 후 interactive 입력 대기 중 자식 종료 감지를 보완했다. 최종 입력 폴링 함수는 DB 없는 Windows 자식/파이프로 ENTER/STDIN_EOF/CHILD_EXITED를 확인했고 실제 LLM 요청을 반복하지 않았다. 물리 콘솔 Ctrl+C·모든 OS/권한·장기 기동/공급원/모델 장애는 미확인이다. 실제 duration 재기동은 추가하지 않았다.

[정제 검증](personal_demo_launcher_verification.json)을 따른다. 검증용 proxy/stub/SQL/로그는 .runtime에만 있고 커밋/백업하지 않는다. 자동 테스트/스타일 검사/CI·Java/Backend 빌드·스키마/계정·관측 재실행/추가 샘플은 없다. 검증 서버/탭은 종료했다. 실행기는 개인이 명시 시작할 때만 서비스/1회 요청을 허용하며 상시 운영/전체 자연어·실제 연구 추천 완료를 뜻하지 않는다.
