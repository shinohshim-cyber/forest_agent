# STEP13-C2-A 수동 확인 안내

승인 범위는 STEP13_C2_PLAN의 C2-A다. 실행 결과는 VERIFICATION/step13_c2a_verification.json을 따른다. 아래 절차 자체는 성공 증거가 아니다.

1. 기존 .env를 허용 변수만 프로세스에 명시 주입한다. 고정 샘플 재현은 기존 분석과 같은 입력 설정을 사용한다. 설정이 달라 ANALYSIS_INPUT_CONFLICT가 나면 결과를 덮거나 검사를 우회하지 않는다. 실제 환경 참고 조회 설정과 구분한다.
2. 지정 forest_agent 읽기 감사 후 기존 샘플/추천 출처로 미래 일정 1건을 명시 생성한다. 자동 모니터링·제안 생성 false/주기 미설정, 새 SQL/seed·합성 위험·LLM 호출 없음이다.
3. POST /api/plans/{id}/replan에 isSample:true, expectedVersion:문자열, acknowledgeSampleEvaluation:true를 보낸다. UNAVAILABLE/REPLAN_NOT_JUSTIFIED, evaluation UNKNOWN/SUCCESS/requiresReplan:false, planWriteApplied:false를 확인한다. SUCCESS는 평가 처리 성공이며 안전 확인이나 대안 생성이 아니다.
4. 반복 요청의 평가 logId/완료시각 재사용·일정 버전/기간/기준점/lastEvaluatedAt 유지·제안/알림 증가 없음을 확인한다. 재사용 전에도 서버의 현재 근거와 버전을 검증한다.
5. 동의 누락/false·문자열 모드·낡은 버전·반대 모드·후보/점수/안전 주입을 확인한다. POST /api/plans/{id}/approve는 proposalId, expectedVersion, isSample, acknowledgeApproval:true만 받는다. 형식/동의/소속/버전/활성/만료를 검증하며 적법한 PENDING에도 준비 전에는 PROPOSAL_APPROVAL_UNAVAILABLE409로 쓰기를 차단한다. 현재 행이 없으면 그 분기는 미확인이다.
6. PC/모바일의 동의 전 비활성·대기 중 중복 차단·근거 부족/일정 유지·승인 미제공 안내를 확인한다. 화면 이탈/통신 오류 후 자동 재전송하지 않고 일정/평가를 다시 조회한다. 평가 조회만으로 대안 요청 HTTP 응답 도착을 주장하지 않는다.
7. 검증 일정을 논리 취소하고 취소 후409·현재 버전 평가 없음·기존 로그 보존을 확인한다. 최종 읽기 감사와 검증용 프로세스만 종료/포트 해제를 확인한다.

정상 제안 생성/승인·만료/경합·상류 오류는 실제 실행한 경우만 확인 처리한다. 위험/안전 자료를 가짜 행으로 보충하지 않는다. C2-B·C3, 임계값/만료·주기·실제 저장/연구 운영 승인은 제외한다.
