import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import type { AnalysisSlot } from '../models/domain';
import { clock, number, time } from '../utils/format';

export default function ForecastChart({ slots }: { slots: AnalysisSlot[] }) {
  const points = slots.map(slot => ({ at: clock(slot.validAt), phyto: slot.phytoncide.status === 'AVAILABLE' ? slot.phytoncide.score : null, visit: slot.visitScore.status === 'AVAILABLE' ? slot.visitScore.score : null }));
  const any = points.some(p => p.phyto !== null || p.visit !== null);
  return <section className="panel"><div className="section-heading"><h2>시간대별 상대 지수</h2><span className="muted">KST · 결측은 연결하지 않습니다</span></div>
    {any ? <div className="chart" role="img" aria-label="시간별 피톤치드 상대 추정 지수와 종합 방문 점수. 아래 표에서 같은 값을 확인할 수 있습니다."><ResponsiveContainer width="100%" height="100%"><LineChart data={points} margin={{ top: 12, right: 24, bottom: 8, left: 0 }}><CartesianGrid strokeDasharray="4 4" vertical={false} /><XAxis dataKey="at" tick={{ fontSize: 11 }} /><YAxis domain={[0, 100]} width={35} /><Tooltip /><Line name="상대 추정 지수" dataKey="phyto" stroke="#28705b" strokeWidth={3} connectNulls={false} dot={{ r: 4 }} /><Line name="종합 방문 점수" dataKey="visit" stroke="#bd782c" connectNulls={false} /></LineChart></ResponsiveContainer></div> : <p className="notice">현재 자료로 지수 선을 표시할 수 없습니다. 결측은 0이 아닙니다.</p>}
    <div className="table-scroll"><table><caption>시간대별 지수 · 실험적 추정이며 안전 보장이 아닙니다</caption><thead><tr><th>대상 시각 (KST)</th><th>추정 농도 (ng/Sm³)</th><th>상대 지수</th><th>종합 점수</th></tr></thead><tbody>{slots.map(s => <tr key={s.validAt}><th>{time(s.validAt)}</th><td>{s.phytoncide.status === 'AVAILABLE' ? number(s.phytoncide.concentrationNgSm3, 2) : '산출 불가'}</td><td>{s.phytoncide.status === 'AVAILABLE' ? number(s.phytoncide.score, 2) : '산출 불가'}</td><td>{s.visitScore.status === 'AVAILABLE' ? number(s.visitScore.score, 2) : '산출 불가'}</td></tr>)}</tbody></table></div>
  </section>;
}
