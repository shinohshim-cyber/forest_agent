import { useMonitoringController } from '../controllers/useMonitoringController';
import { ErrorNotice, Loading } from './DataStatus';
import { time } from '../utils/format';

export default function MonitoringStatusPanel({ sample }: { sample: boolean }) {
  const resource = useMonitoringController();
  const data = resource.data;
  return <section className="panel"><h2>제한 관측 모니터링</h2><ErrorNotice error={resource.error} retry={resource.refresh} />
    {resource.loading && <Loading text="관측 실행 상태를 조회하고 있습니다" />}
    {data && <div aria-live="polite"><h3>{data.enabled && data.executionAllowed ? '관측 실행 상태' : '비활성 · 실행 승인 대기'}</h3>
      <p>{data.timerRegistered ? '타이머 등록됨' : '타이머 미등록'} · {data.executionAllowed ? '실행 허용' : '자동 실행 차단'}</p>
      {data.lastCycle ? <><p>마지막 실행 시도 {time(data.lastCycle.startedAt)} (KST)</p><p>상태 {data.lastCycle.status} · 처리 {data.lastCycle.completed} · 재사용 {data.lastCycle.reused} · 실패 {data.lastCycle.failed}</p></> : <p>자동 실행 이력 없음</p>}
      <p className="muted">주기·쿼터·저장 상한과 시험 기간은 별도 승인 대상입니다. 실행 상태는 프로세스 재시작 시 초기화되며, 저장된 평가 완료 기록과 구분합니다.</p>
    </div>}
    {sample && <p className="notice">샘플·가상 시연은 자동 모니터링 대상에서 제외됩니다.</p>}
    <button className="button subtle" disabled={resource.loading} onClick={resource.refresh}>관측 상태 새로고침</button>
  </section>;
}
