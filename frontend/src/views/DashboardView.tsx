import { Link } from 'react-router-dom';
import { useForestController } from '../controllers/useForestController';
import { useApp } from '../controllers/AppContext';
import ForestCard from '../components/ForestCard';
import { ErrorNotice, Loading, Empty } from '../components/DataStatus';

export default function DashboardView() {
  const { sample } = useApp();
  const list = useForestController();
  return <><section className="hero"><div className="hero-copy"><p className="eyebrow">A QUIETER WAY TO PLAN</p><h1>가까운 숲을,<br /><em>조금 더 깊이.</em></h1><p>숲의 환경과 시간별 자료를 살펴보고<br />확인된 근거로 나만의 여정을 준비하세요.</p><div className="hero-actions"><Link className="button primary" to="/forests">숲 찾아보기 <span>↗</span></Link><Link className="button subtle" to="/planner">AI 플래너 ✧</Link></div></div><div className="forest-art" aria-hidden="true"><div className="sun" /><div className="hill hill-back" /><div className="hill hill-front" /><span className="tree tree-one">↟</span><span className="tree tree-two">↟</span><span className="tree tree-three">↟</span><p>TAKE A BREATH.<br />FOLLOW THE FOREST.</p></div></section>
    <section className="overview-strip"><div><span className="eyebrow">지금 살펴볼 자료</span><strong>{list.data ? `${list.data.total}곳` : list.error ? '미확인' : '확인 중'}</strong><span>{sample ? '가상 샘플 장소' : '등록된 실제 장소'}</span></div><div><span className="eyebrow">연구 추정 지수</span><strong>실험적 모델</strong><span>{sample ? '시연 자료에 한해 계산' : '실제 적용 검증 대기'}</span></div><div><span className="eyebrow">방문 시점 대기질</span><strong>미확보</strong><span>종합 점수 산출 불가</span></div></section>
    <section><div className="section-heading"><div><p className="eyebrow">EXPLORE THE FOREST</p><h2>{sample ? '연구 엔진을 살펴보는 샘플' : '가까이에서 만나는 숲'}</h2></div><Link className="text-button" to="/forests">모든 장소 보기 →</Link></div><ErrorNotice error={list.error} retry={list.refresh} />{list.loading && <Loading />}{list.data && (list.data.items.length ? <div className="forest-grid">{list.data.items.slice(0, 3).map(f => <ForestCard key={f.id} forest={f} />)}</div> : <Empty>등록된 장소가 없습니다.</Empty>)}</section>
    <aside className="guidance"><span aria-hidden="true">✧</span><div><h2>숫자에 담긴 의미도 함께 확인하세요</h2><p>피톤치드 지수는 연구 모델의 실험적 추정입니다. 실제 측정값이나 건강 기준이 아니며, 위험 정보가 없다고 안전한 것은 아닙니다.</p></div><Link to="/planner" className="text-button">참고 비교 살펴보기 ↗</Link></aside></>;
}
