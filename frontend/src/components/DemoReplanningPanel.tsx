import { useState } from 'react';
import type { Plan, Proposal } from '../models/plan';
import { useDemoController } from '../controllers/useDemoController';
import { ErrorNotice, Loading } from './DataStatus';
import { time } from '../utils/format';

export default function DemoReplanningPanel({ plan, proposals, refresh }: { plan: Plan; proposals: Proposal[]; refresh: () => void }) {
  const { scenario, write, request, approve } = useDemoController(plan, refresh);
  const [ack, setAck] = useState(false);
  const [selected, setSelected] = useState<Proposal | null>(null);
  const [confirm, setConfirm] = useState(false);
  if (!plan.isSample) return null;
  const pending = proposals.find(p => p.evidenceKind === 'SYNTHETIC_SCENARIO' && p.scenarioId === scenario.data?.scenarioId
    && p.proposalPolicyVersion === 'replan-sample-demo-v1' && p.status === 'PENDING' && p.basePlanVersion === plan.version && Date.parse(p.expiresAt) > Date.now());
  return <section className="panel"><h2>가상 운영 시나리오 수동 시연</h2><ErrorNotice error={scenario.error} retry={scenario.refresh} /><ErrorNotice error={write.error} />
    {(scenario.loading || write.pending) && <Loading text="가상 시나리오와 최신 일정 근거를 확인하고 있습니다" />}
    {!scenario.loading && !scenario.data?.enabled && <p>현재 일정은 시연 대상이 아니거나 시연 실행이 비활성입니다. 승인된 산림·기간·조건과 실행 설정이 일치할 때만 제공합니다.</p>}
    {scenario.data?.enabled && <><p className="notice">서버 소유 가상 운영 중단 시나리오입니다. 실제 위험·운영 공지·안전 확인이 아닙니다. 종합 점수는 없으며 일반 평가의 UNKNOWN은 유지됩니다.</p>
      <p>가상 중단: {time(plan.startAt)} — {time(plan.endAt)} (KST)</p><p>가상 대안: {time(scenario.data.alternativeStartAt!)} — {time(scenario.data.alternativeEndAt!)} (KST)</p>
      <label className="acknowledgement"><input type="checkbox" checked={ack} disabled={write.pending} onChange={e => setAck(e.target.checked)} />가상 운영 상태로 제안·알림을 생성하는 시연임을 확인합니다.</label>
      <button className="button" disabled={!ack || write.pending} onClick={() => void request(ack)}>가상 제안 생성 확인</button>
      {pending && <button className="button primary" disabled={write.pending} onClick={() => { setConfirm(false); setSelected(pending); }}>가상 시간 변경 검토</button>}
    </>}
    {selected && <div className="notice" role="dialog" aria-modal="false" aria-label="가상 시간 변경 확인"><h3>가상 시연 일정 변경 확인</h3>
      <p>현재 {time(plan.startAt)} — {time(plan.endAt)} (KST)</p><p>변경 {time(selected.startAt)} — {time(selected.endAt)} (KST)</p>
      <p>실제 안전 확인이나 점수 개선이 아닙니다. 최신 근거와 버전을 다시 검증한 뒤 샘플 일정의 시간만 변경합니다.</p>
      <label><input type="checkbox" checked={confirm} disabled={write.pending} onChange={e => setConfirm(e.target.checked)} />가상 시연 시간 변경을 별도로 승인합니다.</label>
      <div className="inline-actions"><button className="button primary" disabled={!confirm || write.pending} onClick={() => void approve(selected, confirm)}>가상 변경 승인 확인</button><button className="button subtle" disabled={write.pending} onClick={() => setSelected(null)}>검토 닫기</button></div>
    </div>}
    <p className="muted">통신 오류 시 자동 재전송하지 말고 최신 일정·제안을 조회해주세요. 같은 제안의 만료 시각을 연장하거나 처리된 제안을 다시 만들지 않습니다.</p>
  </section>;
}
