import { useState } from 'react';
import type { Plan } from '../models/plan';
import { useEvaluationController } from '../controllers/useEvaluationController';
import { ErrorNotice, Loading } from './DataStatus';
import { time } from '../utils/format';

export default function EvaluationPanel({ plan }: { plan: Plan }) {
  const { summary, write, reused, evaluate, replanning, replan } = useEvaluationController(plan);
  const [ack, setAck] = useState(false);
  const data = summary.data;
  return <section className="panel"><h2>수동 환경 평가</h2><p className="notice">현재 안전·운영·필수조건과 미래 대기질은 미확인입니다. 평가해도 일정은 변경되지 않으며, 자료 부족으로 대안이나 알림을 만들지 않습니다. 자동 모니터링은 비활성입니다.</p>
    <ErrorNotice error={summary.error} retry={summary.refresh} /><ErrorNotice error={write.error} />{(summary.loading || write.pending) && <Loading text="환경 근거와 현재 일정 버전을 확인하고 있습니다" />}
    {data && <div aria-live="polite"><h3>{data.status === 'UNKNOWN' ? '미확인 · 판단 자료 부족' : data.status === 'FAILED' ? '평가 처리 실패' : '현재 버전의 수동 평가 기록 없음'}</h3>{data.evaluatedAt && <p>마지막 수동 확인 {time(data.evaluatedAt)} (KST)</p>}{data.status === 'UNKNOWN' && <p>안전과 필수조건을 확인할 수 없어 기존 일정을 유지합니다. 종합 기준 점수는 없습니다.</p>}{reused && <p className="muted">같은 근거의 기존 평가를 재사용했습니다. 위 시각은 그 평가의 완료 시각입니다.</p>}</div>}
    {plan.status === 'SCHEDULED' && Date.parse(plan.startAt) > Date.now() && <><label className="acknowledgement"><input type="checkbox" checked={ack} disabled={write.pending} onChange={e => setAck(e.target.checked)} />{plan.isSample ? '가상 샘플의 수동 평가·대안 요청이며 안전 추천이 아님을 확인합니다.' : '현재 조건의 수동 평가·대안 요청을 확인합니다.'}</label><div className="inline-actions"><button className="button primary" disabled={write.pending || !ack} onClick={() => void evaluate(ack)}>수동 평가 확인</button><button className="button" disabled={write.pending || !ack} onClick={() => void replan(ack)}>수동 대안 요청</button><button className="button subtle" disabled={write.pending} onClick={summary.refresh}>평가 결과 새로고침</button></div></>}
    {replanning && <div role="status"><h3>대안 제안 불가 · 판단 근거 부족</h3><p>최신 근거를 다시 확인했지만 안전·운영·필수조건이 미확인이라 대안을 제안할 수 없습니다. 이번 요청으로 일정은 변경하지 않았으며 제안·알림도 생성하지 않았습니다.</p></div>}
    <p className="muted">일반 자료의 제안 승인은 최신 위험·대안 근거와 정책이 준비된 뒤 제공됩니다. 별도 가상 시연의 시간 변경과 구분합니다.</p>
    <p className="muted">통신 오류·화면 이탈 시 결과가 저장됐을 수 있습니다. 자동 재전송하지 않고 평가 결과를 다시 조회해주세요. 이 시각은 일정의 모니터링 평가 시각과 구분합니다.</p>
  </section>;
}
