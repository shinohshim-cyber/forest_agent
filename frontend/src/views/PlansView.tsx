import { Link } from 'react-router-dom';
import { usePlansController } from '../controllers/usePlansController';
import { useApp } from '../controllers/AppContext';
import { Empty, ErrorNotice, Loading } from '../components/DataStatus';
import type { PlanStatus } from '../models/plan';
import { time } from '../utils/format';
import MonitoringStatusPanel from '../components/MonitoringStatusPanel';
import { isObservationTrial } from '../services/planPurpose';

export const planStatuses: Record<PlanStatus, string> = { SCHEDULED: '예정', CANCELLED: '취소됨', COMPLETED: '완료' };
export default function PlansView() {
  const { sample } = useApp();
  const { list, status, setStatus, page, setPage } = usePlansController();
  return <><header className="page-heading"><p className="eyebrow">YOUR FOREST JOURNEY</p><h1>내 일정</h1><p>명시적으로 확인해 저장한 일정입니다. 실제 자료와 가상 샘플을 구분합니다.</p></header>
    <p className="notice">{sample ? '가상 시연용 일정이며 실제 방문·안전 추천이 아닙니다. 자동 모니터링과 제안 생성은 연결 대기입니다.' : '실제 장소의 안전·운영·필수조건이 미확인이라 현재 신규 저장·수정을 거부합니다.'}</p>
    <MonitoringStatusPanel sample={sample} />
    <div className="toolbar"><label>일정 상태 <select value={status} onChange={e => setStatus(e.target.value as PlanStatus | '')}><option value="">전체</option>{Object.entries(planStatuses).map(([key, name]) => <option key={key} value={key}>{name}</option>)}</select></label><button className="button subtle" onClick={list.refresh}>목록 새로고침</button>{sample && <Link className="button primary" to="/plans/new">샘플 일정 추가 ↗</Link>}</div>
    <ErrorNotice error={list.error} retry={list.refresh} />{list.loading && <Loading />}
    {list.data && <><p className="muted">{sample ? '샘플' : '실제'} 일정 {list.data.total}건 · 서버의 현재 모드·상태 필터 결과</p>{!list.data.items.length ? <Empty>이 조건에 저장된 일정이 없습니다.</Empty> : <div className="plan-list">{list.data.items.map(p => <article className="panel" key={p.id}><div className="card-top"><span className="badge">{isObservationTrial(p) ? '실제 관측 시험 · 방문 추천 아님' : p.isSample ? '가상 샘플' : '실제 장소'}</span><span>{planStatuses[p.status]}</span></div><h2><Link to={`/plans/${p.id}`}>{p.forestName}</Link></h2><p>{time(p.startAt)} — {time(p.endAt)} (KST)</p><p className="muted">일정 {p.id} · 버전 {p.version} · 안전 미확인 · {p.visitScoreId ? '기준점 참조 있음' : '종합 기준 점수 없음'}</p><Link className="text-button" to={`/plans/${p.id}`}>일정 상세 보기 ↗</Link></article>)}</div>}<div className="pagination"><button disabled={!page} onClick={() => setPage(v => v - 1)}>이전 일정</button><span>{page + 1}페이지</span><button disabled={(page + 1) * list.data.size >= list.data.total} onClick={() => setPage(v => v + 1)}>다음 일정</button></div></>}
  </>;
}
