import { Link } from 'react-router-dom';
import type { Forest } from '../models/domain';
import { useApp } from '../controllers/AppContext';
import SourceInfo from './SourceInfo';

export default function ForestCard({ forest, selected, onSelect }: { forest: Forest; selected?: boolean; onSelect?: () => void }) {
  const { compared, toggleCompare } = useApp();
  const included = compared.includes(forest.id);
  return <article className={`forest-card ${selected ? 'selected' : ''}`}>
    <div className="card-top"><span className="forest-symbol" aria-hidden="true">♧</span><span className={`badge ${forest.isSample ? 'sample' : ''}`}>{forest.isSample ? '가상 샘플' : '실제 장소'}</span></div>
    <h3><Link to={`/forests/${forest.id}`}>{forest.name}</Link></h3><p className="address">{forest.address || '주소 미확인'}</p>
    <div className="card-meta"><span>운영 {forest.operatingInfo ? '제공 정보 확인 필요' : '미확인'}</span><span>안전 미확인</span></div>
    <SourceInfo url={forest.sourceUrl} updatedAt={forest.sourceUpdatedAt} />
    <div className="card-actions"><Link className="text-button" to={`/forests/${forest.id}`}>자료 살펴보기 ↗</Link>
      {onSelect && <button className="text-button" onClick={onSelect} aria-pressed={selected}>지도 선택</button>}
      <button className="text-button" disabled={!included && compared.length >= 3} onClick={() => toggleCompare(forest.id)} aria-pressed={included}>{included ? '비교 해제' : '비교 추가'}</button></div>
  </article>;
}
