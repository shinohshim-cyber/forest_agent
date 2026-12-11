import { Link } from 'react-router-dom';
import { useNotificationsController } from '../controllers/useNotificationsController';
import { Empty, ErrorNotice, Loading } from '../components/DataStatus';
import { time } from '../utils/format';

export default function NotificationsView() {
  const { sample, unread, setUnread, page, setPage, list, write, read } = useNotificationsController();
  return <><header className="page-heading"><p className="eyebrow">NOTIFICATIONS</p><h1>알림</h1><p>서버에 저장된 현재 모드의 알림을 조회합니다.</p></header><p className="notice">자동 모니터링은 비활성입니다. 별도 활성화된 가상 시연의 제안 알림과 기존 알림 읽음을 제공합니다. 자료 부족으로 가짜 알림을 만들지 않습니다.</p>
    <div className="toolbar"><label><input type="checkbox" checked={unread} onChange={e => { setUnread(e.target.checked); setPage(0); }} /> 읽지 않은 알림만</label><button className="button subtle" onClick={list.refresh}>알림 새로고침</button></div>
    <ErrorNotice error={write.error} /><ErrorNotice error={list.error} retry={list.refresh} />{list.loading && <Loading />}{list.data && <><p className="muted">{sample ? '샘플' : '실제'} 알림 {list.data.total}건</p>{!list.data.items.length ? <Empty>저장된 알림이 없습니다.</Empty> : list.data.items.map(n => <article key={n.id} className="panel"><span className="badge">{n.readAt ? '읽음' : '읽지 않음'}</span><h2>{n.title}</h2>{!n.readAt && <button className="button subtle" disabled={write.pending} onClick={() => void read(n)}>읽음으로 표시</button>}<p>{n.message}</p><p>{time(n.createdAt)} (KST)</p><Link to={`/plans/${n.planId}`} className="text-button">연결된 일정 보기 ↗</Link></article>)}<div className="pagination"><button disabled={!page} onClick={() => setPage(v => v - 1)}>이전 알림</button><span>{page + 1}페이지</span><button disabled={(page + 1) * list.data.size >= list.data.total} onClick={() => setPage(v => v + 1)}>다음 알림</button></div></>}
  </>;
}
