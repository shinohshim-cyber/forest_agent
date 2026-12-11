import { useMonitoringController } from '../controllers/useMonitoringController';
import { ErrorNotice, Loading } from './DataStatus';
import { time } from '../utils/format';
import type { MonitoringStatus } from '../models/monitoring';

const states: Record<string, string> = {
  DISABLED: '비활성 · 실행 승인 대기', PREPARED: '실행 준비 · 타이머 미등록', WAITING: '다음 관측 대기',
  RUNNING: '관측 실행 중', STOPPED: '관측 중지', COMPLETED: '시험 횟수 종료', EXPIRED: '시험 기간 종료',
};
const reasons: Record<string, string> = {
  MAX_CYCLES: '최대 실행 횟수 도달', END_TIME: '시험 종료시각 도달', STOP_REQUESTED: '중지 요청',
  HTTP_TRIAL_LIMIT: '시험 호출 상한 도달', ROW_TRIAL_LIMIT: '시험 저장 예약 상한 도달',
  PROCESS_STOPPED: '프로세스 종료', NO_EXECUTION_WINDOW: '실행 가능한 시간 없음',
};
export default function MonitoringStatusPanel({ sample }: { sample: boolean }) {
  const resource = useMonitoringController();
  const data = resource.data;
  return <section className="panel"><h2>제한 관측 모니터링</h2><ErrorNotice error={resource.error} retry={resource.refresh} />
    {resource.loading && <Loading text="관측 실행 상태를 조회하고 있습니다" />}
    {data && <MonitoringStatusDetails data={data} />}
    {sample && <p className="notice">샘플·가상 시연은 자동 모니터링 대상에서 제외됩니다.</p>}
    <button className="button subtle" disabled={resource.loading} onClick={resource.refresh}>관측 상태 새로고침</button>
  </section>;
}

export function MonitoringStatusDetails({ data }: { data: MonitoringStatus }) {
  return <div aria-live="polite"><h3>{states[data.trial.state] ?? '관측 상태 확인 필요'}</h3>
      <p>{data.timerRegistered ? '타이머 등록됨' : '타이머 미등록'} · {data.executionAllowed ? '실행 허용' : '자동 실행 차단'}</p>
      {data.trial.nextAt && <p>다음 예정 {time(data.trial.nextAt)} (KST)</p>}
      {data.trial.endsAt && <p>시험 종료 {time(data.trial.endsAt)} (KST)</p>}
      {data.trial.stopReason && <p className="notice">중지 사유: {reasons[data.trial.stopReason] ?? data.trial.stopReason}</p>}
      {data.trial.active && data.trial.stopReason && <p className="notice">새 작업은 중지했으며 진행 중 작업의 종료를 기다리고 있습니다.</p>}
      {data.enabled && <><p>시작한 관측 {data.trial.cyclesStarted}회 · 공급원 HTTP 시도 {data.trial.httpAttempts}회 (기상 {data.trial.weatherHttpAttempts} · 대기 {data.trial.airHttpAttempts})</p>
        <p className="muted">시험 누적 예약: 환경 {data.trial.snapshotRowsReserved}행 · 분석/방문 {data.trial.analysisRowsReserved}행 · 로그 {data.trial.logRowsReserved}행. 실제 신규 저장 행수와 다릅니다.</p></>}
      {data.lastCycle ? <><p>마지막 실행 시도 {time(data.lastCycle.startedAt)} (KST)</p><p>상태 {data.lastCycle.status} · 처리 {data.lastCycle.completed} · 재사용 {data.lastCycle.reused} · 실패 {data.lastCycle.failed}</p></> : <p>자동 실행 이력 없음</p>}
      <p className="muted">주기·쿼터·저장 상한과 시험 기간은 별도 승인 대상입니다. 실행 상태는 프로세스 재시작 시 초기화되며, 저장된 평가 완료 기록과 구분합니다.</p>
    </div>;
}
