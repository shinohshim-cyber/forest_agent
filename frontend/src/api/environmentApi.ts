import { apiClient } from './apiClient';
import type { SavedEnvironment } from '../models/domain';
import { idPath } from '../utils/format';

const date = (value: string) => typeof value === 'string' && /(?:Z|[+-]\d{2}:\d{2})$/.test(value) && Number.isFinite(Date.parse(value));
const optionalDate = (value: string | null) => value === null || date(value);
const freshness = (value: string) => ['WITHIN_REFERENCE_AGE', 'STALE', 'UNKNOWN', 'INVALID_TIME', 'SAMPLE_NOT_CURRENT'].includes(value);

export async function savedEnvironment(id: string, sample: boolean, from: string, to: string, signal: AbortSignal): Promise<SavedEnvironment> {
  const data = (await apiClient.get<SavedEnvironment>(`/forests/${idPath(id)}/saved-environment`, {
    params: { from, to, isSample: sample }, signal,
  })).data;
  const fail = () => { throw new Error('저장 환경 자료의 장소·모드·시각 또는 응답 형식을 확인할 수 없습니다.'); };
  if (!data || data.forestId !== id || data.isSample !== sample || data.readMode !== 'STORED_ONLY'
    || data.referencePolicyVersion !== 'saved-env-view-v1' || data.latestProviderConfirmed !== false
    || !date(data.readAt) || !date(data.from) || !date(data.to)
    || Date.parse(data.from) !== Date.parse(from) || Date.parse(data.to) !== Date.parse(to)) fail();
  const { weather: w, air: a } = data;
  if (!w || !a || !Array.isArray(w.slots) || w.slots.length > 100
    || !['STORED', 'MISSING'].includes(w.status) || !['STORED', 'MISSING'].includes(a.status)
    || !freshness(w.freshness) || !freshness(a.freshness)
    || ![w.latestStoredIssuedAt, w.expectedIssuedAt, w.availableFrom, w.availableTo].every(optionalDate)
    || (w.status === 'STORED') !== (w.slots.length > 0) || (a.status === 'STORED') !== (a.observation !== null)) fail();
  for (const row of w.slots) {
    idPath(row.id);
    if (row.forestId !== id || row.isSample !== sample || ![row.issuedAt, row.validAt, row.fetchedAt].every(date)
      || row.issuedAt !== w.latestStoredIssuedAt || Date.parse(row.validAt) < Date.parse(from)
      || Date.parse(row.validAt) >= Date.parse(to)
      || (!sample && (row.source !== 'KMA_VILAGE_FCST' || row.locationCode !== w.locationCode))
      || ![row.temperatureC, row.humidityPct, row.windMps, row.rainMm, row.rainProbabilityPct].every(v => v === null || typeof v === 'number' && Number.isFinite(v))) fail();
  }
  if (a.observation) {
    const row = a.observation;
    idPath(row.id);
    if (row.forestId !== id || row.isSample !== sample || ![row.observedAt, row.fetchedAt].every(date)
      || (!sample && (row.source !== 'AIRKOREA_STATION' || row.stationName !== a.stationName))
      || ![row.pm10, row.pm25].every(v => v === null || typeof v === 'number' && Number.isFinite(v))) fail();
  }
  return data;
}
