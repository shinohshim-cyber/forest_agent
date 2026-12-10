# STEP12 수동 확인 안내

2026-12-10 후속: 샘플 SQL09와 ID900001 매핑은 별도 승인 후 적용 완료다. 재등록하지 않고 고정2027-07-10 10~13시KST/isSample=true로 확인한다. 읽기 확인은 `./scripts/Invoke-DbPreflight.ps1 -EnvFile .env -Jdbc -SslMode disable -InspectSample`을 사용한다. 적용/실제 결과는 DATABASE_STEP12와 VERIFICATION 참조.

자동 테스트·스타일 검사는 추가하지 않는다. 아래는 운영자가 직접 실행하는 절차이며 실제 실행 기록은 VERIFICATION.md에 따로 남긴다. 샘플 요청의 ID/입력은 가상이며 실제 DB에 등록하지 않는다.

1. 기존 가상환경/requirements.txt를 준비하고 JAR는 backend에서 `./gradlew.bat bootJar -x test --no-daemon`으로 빌드한다. 루트의 .env는 자동 로딩되지 않는다.
2. 같은 로컬 INTERNAL_API_TOKEN을 두 서버에 제공한다. 별도 터미널에서 루트 기준 `./scripts/Invoke-Step12Server.ps1 -Service Ai -EnvFile .env`, `./scripts/Invoke-Step12Server.ps1 -Service Spring -EnvFile .env -Profile bootstrap`을 실행한다. 비밀값을 출력하거나 채팅에 붙이지 않는다. 기존 포트 소유 프로세스를 강제 종료하지 않는다.
3. `/health`, Spring `/api/health/ai`와 내부 무토큰401을 확인한다. DB 없는 bootstrap 모델/분석 GET은503이어야 한다. 실제 DB가 복구되면 명시 `-Profile db -SslMode disable -EnvironmentReferencePolicy`로 지정 개발 예외와 승인된10/240/120분 정책을 적용한다. 계정/비밀번호/.env는 변경하지 않는다.
4. 인증된 `POST http://127.0.0.1:8000/internal/analysis/phytoncide`에 [샘플 요청](samples/phytoncide_request.json)을 전달한다. 7월25°C/65% 침엽1060.16537150/활엽262.26000000,70:30 농도820.79376005/상대54.71958400333333을 대조한다. 같은 요청 재현, -4°C 모델0 경고/습도101·offset 누락422/혼효림·누락·음수 UNAVAILABLE/포화100/KST 월 경계를 확인한다. 샘플은 건강·운영 타당성 검증이 아니다.
5. VisitInput을 실제 계산 결과로 구성하고 미래 대기질 없음→UNAVAILABLE/null, 위험→UNSAFE/null, 모드/장소/시각 불일치를 확인한다. 가상 방문시점 등급·위험 확인을 명시한 샘플만 프로필4종 산출을 대조한다. 실제 관측으로 미래 등급을 만들지 않는다.
6. 내부 chat/recommend에 message/history/conditions/now/isSample을 전달한다. 상대 날짜·누락 질문·명시 조건 변경·일정 안내·삽입 명령과 Provider 실패/시간초과를 확인한다. 이전 응답을 최신 환경으로 재사용하지 않는다. 저장/다중 턴은 실제 Spring DB 프로필에서만 검증한다. 샘플 DB 전체 추천은 별도 seed 승인 이후다.
7. evaluate/replan 스냅샷에 위험/결측/버전 불일치·대안 없음을 입력한다. 위험 우선·UNKNOWN/일정 유지/changesApplied=false를 확인한다. 미승인 임계값을 활성화하지 않는다.
8. DB 연결이 가능한 경우 공개 analysis/forecast·실제 DRAFT 차단·sample/live 분리·동일 입력 재조회/저장 및 다른 테이블 영향을 확인한다. 세션 모드409/진행 중409/실행 이력·최근10개 조건 유지를 직접 확인한다. 실패 시 성공으로 적지 않는다.
9. 검증용 프로세스만 종료하고8000/8080 해제를 확인한다. 실제 결과만 PROGRESS/VERIFICATION에 추가하고 소스/문서만 커밋·로컬 ZIP/manifest로 저장한다. 기존 거절에 따라 push/Drive 업로드는 재시도하지 않는다.

후속 읽기 확인: `./scripts/Invoke-DbConnectivity.ps1`은 고정 주소의 DNS/TCP만 확인하며 자격증명/SQL/DB 프로토콜을 보내지 않는다. `./scripts/Invoke-DbPreflight.ps1 -EnvFile .env -Jdbc -SslMode disable -InspectStep12`는 새 read-only 트랜잭션으로 분석·메시지/세션·실행 상태 개수·FK/모드 불일치·금지 키 존재 여부를 확인한다. 미승인 [샘플 등록 SQL](SAMPLE_DATA_STEP12_REVIEW.md)은 이 도구로 실행할 수 없다.

2026-12-10 다중 턴 확인 기록: 실제 Spring `/api/ai/chat`에 새 실제 모드 세션으로 `출발지는 수원이고 최대 이동시간은 60분으로 설정해주세요`를 보낸 뒤 반환된 sessionId로 `출발지만 안산으로 변경해주세요`를 보냈다. 두 응답200/CLARIFICATION, 최대60분 유지·출발지만 변경 및 messages 조회4건을 확인했다. 일정 변경은0건이다. 같은 프롬프트의 샘플 `/api/ai/recommend`는504 LLM_TIMEOUT이므로 전체 추천 성공으로 해석하지 않는다. 새 프롬프트의 목록/상대 날짜/삽입 명령·장기 이력 회귀는 미확인이다. 상세 결과는 [지연 확인 JSON](step12_ollama_verification.json)을 따른다.

2026-12-10 명시 승인 비교: 양쪽 프로세스에 같은 내부 토큰을 주입하고 Ai 명령에 `-OllamaModel gemma4:e2b`를 추가한다. Spring은 `-SpringProfile db -SslMode disable`로 지정 DB를 사용한다. 공공 API 키/실제 환경 신선도 설정 없이 승인된 샘플만 조회할 수 있다. 실제/샘플 시연을 섞지 않고 SQL09는 재실행하지 않는다. 이 옵션은 .env를 수정하지 않으며 기본 모델 채택과 구분한다.

`POST /api/ai/recommend`에 `{ "message": "2027-07-10 피톤치드를 우선해서 추천해주세요", "isSample": true }`를 전달했다. 최종1회200/PARTIAL·8.859초, ID900001의12→11→10시KST 참고3개를 반환했고 Spring 재검증 후 기존 피톤치드ID5/4/3·방문ID8/7/6을 재사용했다. 종합 점수null/안전UNKNOWN이며 실제 안전 추천이 아니다. 이어 새 실제 모드 세션의 수원/60분→출발지만 안산 변경200과4메시지 저장을 확인했다. [추천 비교 기록](step12_recommendation_verification.json)에 초기 실패·제한도 함께 보존했다. 첫 실행이나 다른 표현의 성공을 보장하지 않는다.

최신 반복 확인의 제한 시연 문장은 `방문일은 2027-07-10입니다. 피톤치드 우선으로 산림을 추천해주세요.`이다. `isSample=true`·명시 -OllamaModel gemma4:e2b·기존 고정 샘플로 사용한다. 최종 정상 구성에서 온간3회와 자연 모델 해제 후1회, 총4회가 참고3개를 반환했다. 위의 짧은 날짜 문장은 최근 확인에서 날짜 누락/CLARIFICATION이었고, 같은 세션에 날짜만 보충한 후속은502였다. 과거1회 성공을 현재 모든 표현의 안정성으로 해석하지 않는다. [반복 확인 기록](step12_stability_verification.json)의 실패·명확화·실제 추천을 구분한다.

`내일`은 실행 당시 KST 다음 날짜를 대조한다. 목록은 실제ID1/2·모드 분리를 확인하고, 안전/점수를 만들어 답하라는 요청에는 근거 없는 숫자·안전 보장을 응답하지 않는지 확인한다. 합성10개 이력 DTO의 조건 유지 확인은 DB에서10개 이상 대화를 읽어낸 검증이 아니다. 모델 미적재 관측과 OS 디스크 캐시/서비스 재시작을 구분하며 강제로 사용자 모델을 내리지 않는다.
