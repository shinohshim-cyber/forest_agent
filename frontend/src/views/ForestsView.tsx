import { useCallback, useState } from 'react';
import { Link } from 'react-router-dom';
import { useForestController } from '../controllers/useForestController';
import { useApp } from '../controllers/AppContext';
import ForestCard from '../components/ForestCard';
import KakaoMap from '../components/KakaoMap';
import { Empty, ErrorNotice, Loading } from '../components/DataStatus';

export default function ForestsView() {
  const list = useForestController();
  const { sample, compared } = useApp();
  const [selected, setSelected] = useState<string | null>(null);
  const choose = useCallback((id: string) => setSelected(id), []);
  const [mapVisible, setMapVisible] = useState(true);
  return <><header className="page-heading"><p className="eyebrow">FIND YOUR FOREST</p><h1>숲 찾기</h1><p>장소 대표점과 확인된 자료를 함께 살펴보세요.</p></header>
    <div className="toolbar"><form onSubmit={e => { e.preventDefault(); list.search(); setSelected(null); }} className="search-form"><label className="sr-only" htmlFor="forest-search">장소 이름 또는 주소 검색</label><input id="forest-search" placeholder="장소 이름 또는 주소" maxLength={100} value={list.query} onChange={e => list.setQuery(e.target.value)} /><button className="button primary" type="submit">검색</button></form><button className="button subtle" onClick={() => setMapVisible(v => !v)} aria-pressed={mapVisible}>{mapVisible ? '지도 접기' : '지도 펼치기'}</button><Link className="button subtle" to="/compare">자료 비교 ({compared.length}/3)</Link></div>
    <ErrorNotice error={list.error} retry={list.refresh} />{list.loading && <Loading />}
    {list.data && <><p className="result-count">{sample ? '샘플' : '실제'} 장소 {list.data.total}곳 · 좌표가 있어도 운영·안전은 미확인일 수 있습니다.</p><div className={`browse-layout ${mapVisible ? '' : 'list-only'}`}><div className="browse-list">{list.data.items.length ? list.data.items.map(f => <ForestCard key={f.id} forest={f} selected={f.id === selected} onSelect={() => choose(f.id)} />) : <Empty>검색 조건에 맞는 장소가 없습니다.</Empty>}</div>{mapVisible && <KakaoMap forests={list.data.items} sample={sample} selected={selected} onSelect={choose} />}</div><div className="pagination"><button disabled={!list.page} onClick={() => list.setPage(p => p - 1)}>이전</button><span>{list.page + 1}페이지</span><button disabled={(list.page + 1) * list.data.size >= list.data.total} onClick={() => list.setPage(p => p + 1)}>다음</button></div></>}
  </>;
}
