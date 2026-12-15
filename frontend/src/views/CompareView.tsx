import { Link } from 'react-router-dom';
import { useCompareController } from '../controllers/useCompareController';
import { useApp } from '../controllers/AppContext';
import { Empty, ErrorNotice, Loading, Safety } from '../components/DataStatus';
import SourceInfo from '../components/SourceInfo';
import { number, reason, time, validDate, atKst } from '../utils/format';

export default function CompareView() {
  const { compared, toggleCompare, clearCompare, date, hour, sample } = useApp();
  const data = useCompareController();
  return <><header className="page-heading"><p className="eyebrow">COMPARE WITH CONTEXT</p><h1>같은 시각의 숲 비교</h1><p>점수와 함께 자료의 빈 곳도 살펴보세요. 실제 자료와 샘플은 서로 비교하지 않습니다.</p></header>
    <div className="toolbar"><Link className="button primary" to="/forests">비교 장소 고르기 ↗</Link><button className="button subtle" onClick={clearCompare} disabled={!compared.length}>선택 비우기</button><span className="muted">{compared.length}/3곳 · {validDate(date) ? time(atKst(date, hour)) : '날짜를 선택해주세요'} (KST)</span></div>
    {sample && <p className="notice">현재 샘플은 가상 장소 1곳입니다. 장소 간 비교를 위해 실제 자료와 섞지 않습니다. 상세 화면에서 3개 시간대를 비교할 수 있습니다.</p>}
    {!compared.length && <Empty>숲 목록에서 비교할 장소를 추가해주세요. 같은 모드에서 최대 3곳을 선택할 수 있습니다.</Empty>}
    {data.loading && <Loading /> }<ErrorNotice error={data.error} retry={data.refresh} />
    {data.data && <div className="compare-grid">{data.data.map(row => <section className="panel" key={row.id}><div className="section-heading"><h2>{row.forest?.name || `장소 ${row.id}`}</h2><button className="text-button" onClick={() => toggleCompare(row.id)}>제외</button></div>
      {row.forest && <><p>{row.forest.address || '주소 미확인'}</p><SourceInfo url={row.forest.sourceUrl} updatedAt={row.forest.sourceUpdatedAt} /></>}
      {row.detailError && <div><p className="muted">장소 기본정보를 확인하지 못했습니다.</p><ErrorNotice error={row.detailError} retry={data.refresh} /></div>}
      {row.analysisError && <div><p className="muted">분석 자료를 확인하지 못했습니다.{row.forest && ' 확인된 장소 정보는 유지합니다.'}</p><ErrorNotice error={row.analysisError} retry={data.refresh} /></div>}
      {(!row.slot || !('forestId' in row.slot)) && <Safety status="UNKNOWN" />}
      {row.slot && ('forestId' in row.slot ? <><Safety status={row.slot.safetyStatus} /><dl className="comparison-values"><div><dt>상대 추정 지수</dt><dd>{row.slot.phytoncide.status === 'AVAILABLE' ? number(row.slot.phytoncide.score, 2) : '산출 불가'}</dd></div><div><dt>추정 농도</dt><dd>{row.slot.phytoncide.status === 'AVAILABLE' ? number(row.slot.phytoncide.concentrationNgSm3, 2) + ' ng/Sm³' : '산출 불가'}</dd></div><div><dt>종합 방문 점수</dt><dd>{row.slot.visitScore.status === 'AVAILABLE' ? number(row.slot.visitScore.score, 2) : '산출 불가'}</dd></div><div><dt>운영 정보</dt><dd>미확인</dd></div><div><dt>실제 이동시간</dt><dd>미확인</dd></div></dl><p className="muted">{reason(row.slot.visitScore.reason)}</p><Link to={`/forests/${row.id}`} className="text-button">자료 근거 보기 ↗</Link></> : <p className="notice">산출 불가 · {reason(row.slot.reason)}</p>)}
      {row.forest && (!row.slot || !('forestId' in row.slot)) && <Link to={`/forests/${row.id}`} className="text-button">자료 근거 보기 ↗</Link>}
    </section>)}</div>}
  </>;
}
