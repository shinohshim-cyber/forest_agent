import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import type { Plan, PlanDraft } from '../models/plan';
import { usePlanWrite } from '../controllers/usePlanWrite';
import { ErrorNotice, Loading } from './DataStatus';
import { time } from '../utils/format';
import ObservationTrialNotice from './ObservationTrialNotice';

export default function PlanConfirmDialog({ draft, plan, cancel, close, saved }: { draft?: PlanDraft; plan?: Plan; cancel?: boolean; close: () => void; saved: (plan?: Plan) => void }) {
  const dialog = useRef<HTMLDialogElement>(null);
  const back = useRef<HTMLButtonElement>(null);
  const write = usePlanWrite();
  const [ack, setAck] = useState(false);
  const pending = useRef(false); pending.current = write.pending;
  useEffect(() => { const node = dialog.current; node?.showModal(); back.current?.focus(); return () => node?.close(); }, []);
  const data = draft || plan!;
  async function confirm() {
    if (write.pending) return;
    if (cancel && plan) { if (await write.cancel(plan)) saved(); }
    else if (draft) { const result = await write.save(draft, ack, plan); if (result) saved(result.value); }
  }
  return <dialog ref={dialog} className="plan-dialog" aria-labelledby="plan-confirm-title" onCancel={event => { event.preventDefault(); if (!pending.current) close(); }}>
    <p className="eyebrow">{data.isSample ? 'VIRTUAL SAMPLE ONLY' : 'VISIT PLAN'}</p><h2 id="plan-confirm-title">{cancel ? '이 일정을 취소할까요?' : plan ? '일정 변경을 확인해주세요' : '샘플 일정 저장을 확인해주세요'}</h2>
    <h3>{data.forestName}</h3><p>{time(data.startAt)} — {time(data.endAt)} (KST)</p>
    <p className="notice">{data.isSample ? '가상 샘플이며 실제 방문 대상이 아닙니다. ' : ''}안전·운영·이동 조건은 미확인이고 종합 방문 점수와 모니터링 기준 점수는 없습니다. 현재 실제 모니터링은 실행되지 않습니다.</p>
    {!cancel && <><p>선호: {data.preferences.profile} · 정책: {data.preferences.policyVersion}</p><dl className="condition-summary"><div><dt>출발지 / 교통수단</dt><dd>{data.preferences.departureArea || '지정 없음'} / {data.preferences.transportType || '지정 없음'}</dd></div><div><dt>이동 제한</dt><dd>{data.preferences.maxTravelMinutes === null ? '지정 없음' : `${data.preferences.maxTravelMinutes}분`}</dd></div><div><dt>선호 시간</dt><dd>{data.preferences.preferredTime || '지정 없음'}</dd></div><div><dt>비 피하기</dt><dd>{data.preferences.avoidRain === null ? '지정 없음' : data.preferences.avoidRain ? '예' : '아니요'}</dd></div></dl><label className="acknowledgement"><input type="checkbox" checked={ack} disabled={write.pending} onChange={e => setAck(e.target.checked)} />가상 샘플 일정과 안전 미확인 안내를 확인했고, 이 조건으로 {plan ? '변경' : '저장'}합니다.</label></>}
    {cancel && plan && <ObservationTrialNotice plan={plan} />}
    {cancel && <p>일정 기록은 남고 상태가 취소로 바뀝니다. 이전 버전이면 취소하지 않습니다.</p>}
    <ErrorNotice error={write.error} />{write.pending && <Loading text="서버에서 근거와 최신 버전을 확인하고 있습니다" />}
    <p className="muted">통신 오류·화면 이탈 시 서버에서 처리됐을 수 있습니다. 자동 재전송하지 않으며, 다시 요청하기 전에 <Link to="/plans" onClick={close}>일정 목록</Link>에서 저장 결과를 확인해주세요.</p>
    <div className="inline-actions"><button ref={back} className="button subtle" disabled={write.pending} onClick={close}>돌아가기</button><button className="button primary" disabled={write.pending || (!cancel && !ack)} onClick={() => void confirm()}>{write.pending ? '확인 중…' : cancel ? '일정 취소 확인' : plan ? '변경 확인' : '저장 확인'}</button></div>
  </dialog>;
}
