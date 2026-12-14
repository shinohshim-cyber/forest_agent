import { useNavigate } from 'react-router-dom';
import type { Plan } from '../models/plan';
import type { Profile } from '../models/domain';
import { usePlanEditor } from '../controllers/usePlanEditor';
import { Empty, ErrorNotice, Loading } from './DataStatus';
import PlanConfirmDialog from './PlanConfirmDialog';
import { useApp } from '../controllers/AppContext';
import { isObservationTrial } from '../services/planPurpose';

export default function PlanEditor({ plan, close }: { plan?: Plan; close?: () => void }) {
  if (plan && isObservationTrial(plan)) return <Empty>관측 시험 일정은 일반 편집 대상이 아닙니다.</Empty>;
  return <OrdinaryPlanEditor plan={plan} close={close} />;
}

function OrdinaryPlanEditor({ plan, close }: { plan?: Plan; close?: () => void }) {
  const { sample } = useApp();
  const edit = usePlanEditor(plan);
  const navigate = useNavigate();
  if (!sample) return <Empty>실제 장소의 안전·운영·필수조건이 미확인이라 일정 저장과 변경은 제공하지 않습니다.</Empty>;
  return <section className="panel"><h2>{plan ? '샘플 일정 변경' : '샘플 일정 직접 추가'}</h2><p className="muted">현재 샘플 근거는 2027-07-10 10~13시 KST입니다. 그 밖의 기간이나 확인할 수 없는 필수조건은 서버가 거부합니다. 이 형식은 날짜·시간·선호만 지정하는 가상 시연입니다.</p>
    <ErrorNotice error={edit.forests.error} retry={edit.forests.refresh} />{edit.forests.loading && <Loading />}
    <form className="plan-form" onSubmit={e => { e.preventDefault(); edit.review(); }}>
      <label>장소<select value={edit.forestId} onChange={e => edit.setForestId(e.target.value)} required><option value="">장소 선택</option>{edit.forests.data?.items.map(f => <option key={f.id} value={f.id}>{f.name}</option>)}</select></label>
      <label>방문 날짜<input type="date" value={edit.date} onInput={e => edit.setDate(e.currentTarget.value)} onChange={e => edit.setDate(e.target.value)} required /></label>
      <label>방문 시작 시각<select value={edit.hour} onChange={e => edit.setHour(Number(e.target.value))}>{Array.from({ length: 24 }, (_, h) => <option key={h} value={h}>{String(h).padStart(2, '0')}:00 KST</option>)}</select></label>
      <label>방문 길이 (시간)<input type="number" min="1" max="72" step="1" value={edit.hours} onChange={e => edit.setHours(Number(e.target.value))} required /></label>
      <label>선호 프로필<select value={edit.profile} onChange={e => edit.setProfile(e.target.value as Profile)}><option value="PHYTONCIDE">피톤치드</option><option value="BALANCED">균형</option><option value="WEATHER">기상</option><option value="AIR_QUALITY">대기질</option></select></label>
      <div className="inline-actions">{close && <button type="button" className="button subtle" onClick={close}>편집 닫기</button>}<button className="button primary" disabled={!edit.forests.data?.items.length}>조건 검토</button></div>
    </form><ErrorNotice error={edit.error} />
    {edit.draft && <PlanConfirmDialog draft={edit.draft} plan={plan} close={() => edit.setDraft(null)} saved={saved => { if (saved) { edit.setDraft(null); if (plan) close?.(); navigate(`/plans/${saved.id}`, { replace: true }); } }} />}
  </section>;
}
