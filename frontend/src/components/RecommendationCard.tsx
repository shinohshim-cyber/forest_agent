import { Link } from 'react-router-dom';
import type { Recommendation } from '../models/domain';
import { number, time } from '../utils/format';
import { Safety } from './DataStatus';

export default function RecommendationCard({ item, name, save }: { item: Recommendation; name: string; save?: () => void }) {
  return <article className="recommendation-card"><div className="card-top"><span className="rank">{item.rank}</span><Safety status={item.analysis.safetyStatus} /></div>
    <h3>{name}</h3><p className="recommend-time">{time(item.startAt)} — {time(item.endAt)} <small>KST</small></p>
    <div className="recommend-numbers"><div><span>추정 농도</span><strong>{number(item.analysis.phytoncide.concentrationNgSm3, 2)}</strong><small>ng/Sm³</small></div><div><span>종합 점수</span><strong>{item.analysis.visitScore.status === 'AVAILABLE' ? number(item.analysis.visitScore.score) : '산출 불가'}</strong><small>이동시간 미확인</small></div></div>
    <p>{item.reason}</p><p className="muted">피톤치드 ID {item.analysis.phytoncide.id || '미확인'} · 근거 시각 {time(item.analysis.validAt)} (KST)</p>
    <div className="card-actions"><Link to={`/forests/${item.forestId}`} className="text-button">시간대별 근거 보기 ↗</Link>{save ? <button className="text-button" onClick={save}>샘플 일정 저장</button> : <span className="muted">실제 일정 저장은 조건 검증 대기</span>}</div>
  </article>;
}
