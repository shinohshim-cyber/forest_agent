import type { Plan } from '../models/plan';
import { useAutomaticEvaluation } from '../controllers/useMonitoringController';
import { ErrorNotice, Loading } from './DataStatus';
import { time } from '../utils/format';

export default function AutomaticEvaluationPanel({ plan }: { plan: Plan }) {
  const resource = useAutomaticEvaluation(plan);
  const data = resource.data;
  return <section className="panel"><h2>자동 관측 평가 기록</h2><ErrorNotice error={resource.error} retry={resource.refresh} />
    {resource.loading && <Loading />}
    {data && <div aria-live="polite"><p>{plan.isSample ? '샘플은 자동 대상에서 제외됩니다.' : data.status === 'NOT_EVALUATED' ? '현재 일정 버전의 자동 평가 기록 없음' : data.status === 'UNKNOWN' ? '자동 관측 · 판단 근거 미확인' : '자동 관측 처리 실패'}</p>
      {data.evaluatedAt && <p>원래 평가 완료 {time(data.evaluatedAt)} (KST){data.reused ? ' · 같은 근거 재사용' : ''}</p>}
      {data.status === 'FAILED' && <p>오류 {data.reason}</p>}
    </div>}
    <p className="muted">수동 평가와 별도 출처로 조회합니다. 이 조회는 자동 평가·외부 수집·일정 변경을 시작하지 않습니다.</p>
    <button className="button subtle" disabled={resource.loading} onClick={resource.refresh}>자동 기록 새로고침</button>
  </section>;
}
