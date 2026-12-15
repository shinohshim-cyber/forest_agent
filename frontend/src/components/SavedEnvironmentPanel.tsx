import type { SavedEnvironment, SavedFreshness } from '../models/domain';
import { useApp } from '../controllers/AppContext';
import { number, time } from '../utils/format';
import SourceInfo from './SourceInfo';

const labels: Record<SavedFreshness, string> = {
  WITHIN_REFERENCE_AGE: '참고 기간 이내 · 현재 제공 여부 미확인', STALE: '오래된 저장 자료',
  UNKNOWN: '시각 기준 미확인', INVALID_TIME: '자료 시각 오류 · 현재 참고값으로 사용하지 않습니다',
  SAMPLE_NOT_CURRENT: '샘플 · 현재 실제 자료가 아닙니다',
};
const reasons: Record<string, string> = {
  WEATHER_MAPPING_MISSING: '기상 격자 연결 미확인', SAVED_WEATHER_MISSING: '저장된 기상 자료 없음',
  SAVED_PERIOD_MISSING: '선택 시간대 저장 예보 없음', SAVED_ROW_LIMIT: '100개 표시 상한에 도달했습니다',
  AIR_STATION_MAPPING_MISSING: '참고 대기 관측소 연결 미확인', SAVED_AIR_MISSING: '저장된 대기 관측 없음',
};

export default function SavedEnvironmentPanel({ data, refresh }: { data: SavedEnvironment; refresh: () => void }) {
  const { setDate, setHour } = useApp();
  const w = data.weather;
  const a = data.air;
  const observation = a.observation;
  function showStart() {
    if (!w.availableFrom) return;
    const parts = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Seoul', year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', hourCycle: 'h23' }).formatToParts(new Date(w.availableFrom));
    const part = (key: string) => parts.find(p => p.type === key)!.value;
    setDate(`${part('year')}-${part('month')}-${part('day')}`);
    setHour(Number(part('hour')));
  }
  return <section className="panel" aria-label="저장된 환경 자료">
    <div className="section-heading"><h2>저장된 환경 자료</h2><button className="text-button" onClick={refresh}>저장 자료 다시 읽기</button></div>
    <p>DB에 저장된 참고 자료입니다. 공급원의 현재 제공 여부를 확인하지 않았습니다.</p>
    <p className="muted">선택 구간 {time(data.from)} ~ {time(data.to)} (끝 시각 제외, KST) · 읽기 {time(data.readAt)} (KST)</p>
    <div className="notice">실제 연구 모델 적용 대기 · 피톤치드·종합 점수 산출 불가 · 안전 상태 미확인</div>
    <h3>저장 기상 예보</h3>
    <p>{labels[w.freshness]} · 발표 후 {number(w.issueAgeMinutes, 0)}분 · 격자 {w.locationCode || '미확인'}</p>
    <p className="muted">저장 발표 {time(w.latestStoredIssuedAt)} · 로컬 예상 발표 {time(w.expectedIssuedAt)} (KST)</p>
    {w.latestStoredIssuedAt && w.expectedIssuedAt && Date.parse(w.latestStoredIssuedAt) < Date.parse(w.expectedIssuedAt) && <p>예상 발표보다 이전 자료입니다. 더 최근 발표의 실제 제공 여부는 미확인입니다.</p>}
    {w.reason && <p role="status">{reasons[w.reason] || '저장 자료 상태 미확인'}</p>}
    {w.availableFrom && <><p className="muted">저장 예보 범위 {time(w.availableFrom)} ~ {time(w.availableTo)} (각 슬롯 시각, KST)</p><button className="text-button" onClick={showStart}>저장 예보 시작 시각 보기</button></>}
    {w.slots.map(row => <article className="observation" key={row.id}>
      <h4>예보 대상 {time(row.validAt)} (KST)</h4>
      <div className="metrics"><div><span>기온</span><strong>{number(row.temperatureC)} °C</strong></div><div><span>습도</span><strong>{number(row.humidityPct)} %</strong></div><div><span>풍속</span><strong>{number(row.windMps)} m/s</strong></div><div><span>강수량</span><strong>{number(row.rainMm)} mm</strong></div><div><span>강수 확률</span><strong>{number(row.rainProbabilityPct)} %</strong></div></div>
      <p className="muted">발표 {time(row.issuedAt)} · 수집 {time(row.fetchedAt)} (KST) · {row.source} · 격자 {row.locationCode}</p>
    </article>)}
    <SourceInfo url={w.sourceUrl} label="기상청 출처" />
    <h3>저장 참고 대기 관측 · {a.stationName || '관측소 미확인'}</h3>
    <p>{labels[a.freshness]} · 관측 후 {number(a.observationAgeMinutes, 0)}분</p>
    {a.reason && <p role="status">{reasons[a.reason] || '저장 자료 상태 미확인'}</p>}
    {observation && <><p>PM10 {number(observation.pm10)} · PM2.5 {number(observation.pm25)} µg/m³</p><p className="muted">관측 {time(observation.observedAt)} · 수집 {time(observation.fetchedAt)} (KST) · {observation.source}</p></>}
    <p>이 관측을 선택한 미래 방문 시점의 대기질로 사용하지 않습니다. 결측은 미확인이며 0이 아닙니다.</p>
    <SourceInfo url={a.sourceUrl} label="에어코리아 출처" /><p className="muted">표시 기준 {data.referencePolicyVersion} · 기상 발표 240분 / 대기 관측 120분</p>
  </section>;
}
