import { Link, useParams } from 'react-router-dom';
import { useForestDetailController } from '../controllers/useForestDetailController';
import { useApp } from '../controllers/AppContext';
import { Empty, ErrorNotice, Loading } from '../components/DataStatus';
import ForecastChart from '../components/ForecastChart';
import ScoreCard from '../components/ScoreCard';
import SourceInfo from '../components/SourceInfo';
import SavedEnvironmentPanel from '../components/SavedEnvironmentPanel';
import { number, reason, time } from '../utils/format';

export default function ForestDetailView() {
  const { id = '' } = useParams();
  const { sample, compared, toggleCompare } = useApp();
  const { forest, slots, saved } = useForestDetailController(id);
  const data = forest.data;
  const rows = Array.isArray(slots.data) ? slots.data : [];
  const slot = rows[0];
  return <><Link className="back-link" to="/forests">← 숲 목록</Link><ErrorNotice error={forest.error} retry={forest.refresh} />{forest.loading && <Loading />}
    {data && <><header className="page-heading"><p className="eyebrow">FOREST DETAILS · {sample ? 'SAMPLE' : 'LIVE'}</p><h1>{data.name}</h1><p>{data.address || '주소 미확인'}</p><div className="inline-actions"><SourceInfo url={data.sourceUrl} updatedAt={data.sourceUpdatedAt} /><button className="text-button" disabled={!compared.includes(id) && compared.length >= 3} onClick={() => toggleCompare(id)}>{compared.includes(id) ? '비교 해제' : '비교에 추가'}</button></div></header>
      <div className="notice">운영 정보 {data.operatingInfo ? '제공 자료 확인 필요' : '미확인'} · 산림 내부 환경 대표성 미확인 · 위험 미확인은 안전 확인이 아닙니다.</div>
      {!sample && <><ErrorNotice error={saved.error} retry={saved.refresh} />{saved.loading && <Loading text="저장된 환경 자료를 읽고 있습니다" />}{saved.data && <SavedEnvironmentPanel data={saved.data} refresh={saved.refresh} />}</>}
      <ErrorNotice error={slots.error} retry={slots.refresh} />{slots.loading && <Loading text="선택한 3시간의 환경·분석 자료를 확인하고 있습니다" />}
      {slots.data && !Array.isArray(slots.data) && <Empty>환경·분석 자료 산출 불가: {reason(slots.data.reason)}</Empty>}
      {Array.isArray(slots.data) && !rows.length && <Empty>선택한 기간에 제공된 예보가 없습니다.</Empty>}
      {slot && <><ScoreCard slot={slot} /><ForecastChart slots={rows} /><section className="panel"><div className="section-heading"><h2>시간대 환경과 관측 근거</h2><span className="muted">예보와 현재 관측을 구분합니다</span></div>
        {'validAt' in slot.weather ? <><div className="metrics"><div><span>기온</span><strong>{number(slot.weather.temperatureC)} °C</strong></div><div><span>상대 습도</span><strong>{number(slot.weather.humidityPct)} %</strong></div><div><span>풍속</span><strong>{number(slot.weather.windMps)} m/s</strong></div><div><span>강수량</span><strong>{number(slot.weather.rainMm)} mm</strong></div><div><span>강수 확률</span><strong>{number(slot.weather.rainProbabilityPct)} %</strong></div></div><p className="muted">발표 {time(slot.weather.issuedAt)} · 대상 {time(slot.weather.validAt)} · 수집 {time(slot.weather.fetchedAt)} (KST)</p><p className="muted">출처 {slot.weather.source} · 격자 {slot.weather.locationCode}</p></> : <p>기상 자료 미확인: {reason(slot.weather.reason)}</p>}
        {'observedAt' in slot.airObservation ? <div className="observation"><h3>참고 대기 관측 · {slot.airObservation.stationName}</h3><p>PM10 {number(slot.airObservation.pm10)} · PM2.5 {number(slot.airObservation.pm25)} µg/m³</p><p className="muted">관측 {time(slot.airObservation.observedAt)} · 수집 {time(slot.airObservation.fetchedAt)} (KST) · {slot.airObservation.source}</p><p>현재 관측을 미래 방문 시점의 대기질로 사용하지 않습니다.</p></div> : <p>대기 관측 미확인: {reason(slot.airObservation.reason)}</p>}
        <SourceInfo url={slot.phytoncide.sourceUrl} label="연구 모델 출처" /><p className="muted">모델 {slot.phytoncide.modelVersion} · 계산 {time(slot.phytoncide.calculatedAt)} (KST) · 분석 ID {slot.phytoncide.id || '미확인'}</p>
      </section></>}
      <section className="panel"><div className="section-heading"><h2>수종 면적 구성</h2><span className="muted">나무 개체수 비율과 다릅니다</span></div><div className="species-list">{Object.entries(data.speciesRatios).map(([kind, ratio]) => <div key={kind}><span>{({ conifer: '침엽수', broadleaf: '활엽수', mixed: '혼효림', unknown: '미분류' } as Record<string, string>)[kind] || kind}</span><div className="species-track"><span style={{ width: ratio !== null && Number.isFinite(ratio) ? `${Math.max(0, Math.min(1, ratio)) * 100}%` : '0%' }} /></div><strong>{ratio === null ? '미확인' : number(ratio * 100) + '%'}</strong></div>)}</div><p className="muted">자료 버전 {data.speciesVersion || '미확인'} · 분석 반경 {number(data.analysisRadiusM)} m</p><SourceInfo url={data.speciesSourceUrl} label="수종 자료 출처" /></section>
    </>}
  </>;
}
