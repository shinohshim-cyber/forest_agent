export function number(value: number | null | undefined, digits = 1): string {
  return typeof value === 'number' && Number.isFinite(value)
    ? new Intl.NumberFormat('ko-KR', { maximumFractionDigits: digits }).format(value) : '미확인';
}
export function time(value: string | null | undefined): string {
  if (!value || !Number.isFinite(Date.parse(value))) return '미확인';
  return new Intl.DateTimeFormat('ko-KR', { timeZone: 'Asia/Seoul', year: 'numeric', month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit', hour12: false }).format(new Date(value));
}
export function clock(value: string): string { return new Intl.DateTimeFormat('ko-KR', { timeZone: 'Asia/Seoul', hour: '2-digit', minute: '2-digit', hour12: false }).format(new Date(value)); }
export function today(): string {
  const parts = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Seoul', year: 'numeric', month: '2-digit', day: '2-digit' }).formatToParts(new Date());
  return ['year', 'month', 'day'].map(key => parts.find(p => p.type === key)?.value).join('-');
}
export function validDate(value: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const parsed = new Date(value + 'T00:00:00+09:00');
  return Number.isFinite(parsed.getTime()) && new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Seoul', year: 'numeric', month: '2-digit', day: '2-digit' }).format(parsed) === value;
}
export function atKst(date: string, hour: number): string {
  if (!validDate(date) || !Number.isInteger(hour) || hour < 0 || hour > 23) throw new Error('유효한 날짜와 시간을 선택해주세요.');
  return `${date}T${String(hour).padStart(2, '0')}:00:00+09:00`;
}
export function rangeKst(date: string, hour: number) {
  const from = atKst(date, hour);
  const [y, m, d] = date.split('-').map(Number);
  const to = new Date(Date.UTC(y, m - 1, d, hour + 3)).toISOString().slice(0, 19) + '+09:00';
  return { from, to };
}
export function sourceUrl(value: string | null | undefined): string | undefined {
  try { const u = new URL(value || ''); return ['https:', 'http:'].includes(u.protocol) && !u.username && !u.password ? u.href : undefined; }
  catch { return undefined; }
}
export function idPath(id: string): string {
  if (!/^[1-9]\d{0,18}$/.test(id) || BigInt(id) > 9223372036854775807n) throw new Error('올바른 장소 또는 대화 번호가 아닙니다.');
  return encodeURIComponent(id);
}
export const reasons: Record<string, string> = {
  WEATHER_MAPPING_MISSING: '이 장소의 기상 자료 연결이 준비되지 않았습니다.',
  AIR_STATION_MAPPING_MISSING: '참고 대기 관측소 연결이 준비되지 않았습니다.',
  FORECAST_RANGE_UNAVAILABLE: '선택한 시간대에 제공된 기상 예보가 없습니다.',
  FRESHNESS_POLICY_NOT_CONFIGURED: '환경 자료의 유효 기간 설정이 준비되지 않았습니다.',
  VISIT_TIME_AIR_QUALITY_MISSING: '방문 시점의 대기질 자료가 없습니다.',
  MODEL_NOT_APPROVED_FOR_LIVE: '실제 자료의 연구 모델 적용은 검증 대기입니다.',
  SPECIES_DATA_MISSING: '수종 면적 자료가 확인되지 않았습니다.',
};
export function reason(value: string | null | undefined): string { return value ? reasons[value] || value : '자료가 확인되지 않았습니다.'; }
