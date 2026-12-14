import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { usePlanDetailController } from '../controllers/usePlansController';
import { Empty, ErrorNotice, Loading } from '../components/DataStatus';
import PlanConfirmDialog from '../components/PlanConfirmDialog';
import PlanEditor from '../components/PlanEditor';
import { planStatuses } from './PlansView';
import { time } from '../utils/format';
import EvaluationPanel from '../components/EvaluationPanel';
import ProposalReject from '../components/ProposalReject';
import DemoReplanningPanel from '../components/DemoReplanningPanel';
import AutomaticEvaluationPanel from '../components/AutomaticEvaluationPanel';
import ObservationTrialNotice from '../components/ObservationTrialNotice';
import { isObservationTrial } from '../services/planPurpose';

export default function PlanDetailView() {
  const { id = '' } = useParams();
  const { plan, proposals } = usePlanDetailController(id);
  const [editing, setEditing] = useState(false);
  const [cancel, setCancel] = useState(false);
  const data = plan.data;
  return <><Link className="back-link" to="/plans">← 일정 목록</Link><ErrorNotice error={plan.error} retry={plan.refresh} />{plan.loading && <Loading />}
    {data && <><header className="page-heading"><p className="eyebrow">{isObservationTrial(data) ? 'OBSERVATION TRIAL' : data.isSample ? 'VIRTUAL SAMPLE PLAN' : 'VISIT PLAN'} · {planStatuses[data.status]}</p><h1>{data.forestName}</h1><p>{time(data.startAt)} — {time(data.endAt)} (KST)</p></header>
      <ObservationTrialNotice plan={data} />
      <div className="notice">{data.isSample ? '가상 샘플이며 실제 방문 대상이 아닙니다. ' : ''}안전·운영·필수조건 미확인 · 종합 방문 점수 없음 · 자동 모니터링 연결 대기</div>
      <section className="panel"><h2>저장한 조건</h2><dl className="condition-summary"><div><dt>일정 / 버전</dt><dd>{data.id} / {data.version}</dd></div><div><dt>선호 프로필</dt><dd>{data.preferences.profile}</dd></div><div><dt>출발지</dt><dd>{data.preferences.departureArea || '지정 없음'}</dd></div><div><dt>교통수단</dt><dd>{data.preferences.transportType || '지정 없음'}</dd></div><div><dt>이동 제한</dt><dd>{data.preferences.maxTravelMinutes === null ? '지정 없음' : `${data.preferences.maxTravelMinutes}분`}</dd></div><div><dt>선호 시간 / 비 피하기</dt><dd>{data.preferences.preferredTime || '지정 없음'} / {data.preferences.avoidRain === null ? '지정 없음' : data.preferences.avoidRain ? '예' : '아니요'}</dd></div><div><dt>저장 정책</dt><dd>{data.storagePolicyVersion || '미확인'}</dd></div><div><dt>기준 점수</dt><dd>{data.visitScoreId ? `참조 ${data.visitScoreId}` : '없음 · 결측을 0점으로 저장하지 않음'}</dd></div></dl><p className="muted">저장 {time(data.createdAt)} · 변경 {time(data.updatedAt)} (KST)</p><p className="muted">최근 평가: {data.lastEvaluatedAt ? time(data.lastEvaluatedAt) : '미평가'} · 대화 {data.sessionId || '연결 없음'}</p>
        <div className="inline-actions"><button className="button subtle" onClick={plan.refresh}>최신 상태 조회</button>{data.status === 'SCHEDULED' && <>{data.isSample && !isObservationTrial(data) && <button className="button primary" onClick={() => setEditing(true)}>일정 수정</button>}<button className="button subtle" onClick={() => setCancel(true)}>일정 취소</button></>}</div>
      </section>
      {!isObservationTrial(data) && <EvaluationPanel key={`evaluation:${data.id}:${data.version}`} plan={data} />}
      <AutomaticEvaluationPanel key={`automatic:${data.id}:${data.version}`} plan={data} />
      {!isObservationTrial(data) && <DemoReplanningPanel key={`demo:${data.id}:${data.version}`} plan={data} proposals={proposals.data || []} refresh={() => { plan.refresh(); proposals.refresh(); }} />}
      {editing && data.status === 'SCHEDULED' && <PlanEditor key={`${data.id}:${data.version}`} plan={data} close={() => { setEditing(false); plan.refresh(); }} />}
      {!isObservationTrial(data) && <section className="panel"><h2>저장된 대안 제안</h2><p className="muted">기존 제안을 조회하고 유효한 제안을 명시 거절할 수 있습니다. 별도 활성화된 가상 시연만 제안 생성·승인을 제공합니다. 실제 자료의 자동 변경은 없습니다.</p><ErrorNotice error={proposals.error} retry={proposals.refresh} />{proposals.loading && <Loading />}{proposals.data && (!proposals.data.length ? <Empty>저장된 제안이 없습니다. 모니터링은 아직 연결되지 않았습니다.</Empty> : proposals.data.map(p => <article key={p.id}><h3>{p.evidenceKind === 'SYNTHETIC_SCENARIO' ? '가상 시연 · ' : ''}{p.status}</h3><ProposalReject key={`${data.id}:${data.version}:${p.id}`} plan={data} proposal={p} refresh={proposals.refresh} /><p>{p.reason}</p><p className="muted">만료 {time(p.expiresAt)} (KST)</p></article>))}</section>}
      {cancel && <PlanConfirmDialog plan={data} cancel close={() => setCancel(false)} saved={() => { setCancel(false); setEditing(false); plan.refresh(); proposals.refresh(); }} />}
    </>}
  </>;
}
