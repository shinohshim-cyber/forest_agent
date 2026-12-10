import type { AnalysisSlot } from '../models/domain';
import { number, reason } from '../utils/format';
import { Safety } from './DataStatus';
export default function ScoreCard({ slot }: { slot: AnalysisSlot }) {
  const available = slot.phytoncide.status === 'AVAILABLE';
  return <div className="score-grid">
    <section className="score-card"><span>피톤치드 상대 추정 지수</span><strong>{available ? number(slot.phytoncide.score, 2) : '산출 불가'}{available && <small> / 100</small>}</strong>
      <p>{available ? `추정 농도 ${number(slot.phytoncide.concentrationNgSm3, 2)} ng/Sm³` : reason(slot.phytoncide.reason)}</p><span className="badge">실험적 모델 · {slot.phytoncide.modelStatus}</span></section>
    <section className="score-card"><span>종합 방문 점수</span><strong>{slot.visitScore.status === 'AVAILABLE' ? number(slot.visitScore.score, 2) : '산출 불가'}</strong><p>{reason(slot.visitScore.reason)}</p><Safety status={slot.safetyStatus} /></section>
  </div>;
}
