import { Link } from 'react-router-dom';
export default function PendingView({ notifications = false }: { notifications?: boolean }) {
  return <><header className="page-heading"><p className="eyebrow">YOUR FOREST JOURNEY</p><h1>{notifications ? '알림' : '내 일정'}</h1><p>{notifications ? '환경 변화와 대안의 근거를 확인하는 공간입니다.' : '사용자가 확인한 여정을 모아두는 공간입니다.'}</p></header><section className="panel pending-view"><span className="empty-symbol" aria-hidden="true">{notifications ? '◷' : '▦'}</span><h2>{notifications ? '알림 연결을 준비하고 있습니다' : '일정 저장 연결을 준비하고 있습니다'}</h2><p>{notifications ? '아직 실제 알림을 조회하거나 대안을 승인할 수 없습니다. 자료 부족을 가짜 제안으로 만들지 않습니다.' : '현재는 숲과 참고 시간대를 살펴볼 수 있습니다. 이 화면에서 일정이 저장되거나 자동으로 변경되지는 않습니다.'}</p><Link className="button primary" to="/planner">AI 플래너 살펴보기 ↗</Link></section></>;
}
