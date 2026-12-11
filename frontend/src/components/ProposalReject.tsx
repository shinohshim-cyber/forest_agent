import type { Plan, Proposal } from '../models/plan';
import { useRejectController } from '../controllers/useEvaluationController';
import { ErrorNotice } from './DataStatus';

export default function ProposalReject({ plan, proposal, refresh }: { plan: Plan; proposal: Proposal; refresh: () => void }) {
  const action = useRejectController(plan, refresh);
  if (plan.status !== 'SCHEDULED' || proposal.status !== 'PENDING' || proposal.basePlanVersion !== plan.version || Date.parse(proposal.expiresAt) <= Date.now()) return null;
  return <div><p className="muted">거절하면 현재 일정은 유지되고 이 제안만 거절 상태가 됩니다.</p><ErrorNotice error={action.error} /><button className="button subtle" disabled={action.pending} onClick={() => void action.reject(proposal)}>{action.pending ? '확인 중…' : '이 제안 거절 확인'}</button></div>;
}
