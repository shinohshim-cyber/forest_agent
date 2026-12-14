import type { Plan } from '../models/plan';
import { isObservationTrial } from '../services/planPurpose';

export default function ObservationTrialNotice({ plan }: { plan: Plan }) {
  if (!isObservationTrial(plan)) return null;
  return <section className="notice" aria-label="관측 시험 목적">
    <h2>실제 관측 시험 · 방문 추천 아님</h2>
    <p>안전·운영 미확인, 연구 계산·종합 점수는 제공하지 않습니다. 가상 샘플과 구분합니다.</p>
    <p>일반 수정·수동 평가·대안/제안 처리는 차단됩니다. 읽기와 최신 버전의 명시 취소만 제공합니다.</p>
    <p>자동 관측은 대상·쿼터·기간·상한을 포함한 별도 실행 승인 전에는 시작하지 않습니다.</p>
    <p className="muted">시험 참조 {plan.trialReference} · {plan.storagePolicyVersion}</p>
  </section>;
}
