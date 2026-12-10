import { analysis } from '../api/analysisApi';
import { forestDetail } from '../api/forestApi';
import { atKst, validDate } from '../utils/format';
import { useApp } from './AppContext';
import { useResource } from './useResource';

export function useCompareController() {
  const { sample, date, hour, compared } = useApp();
  return useResource(compared.length && validDate(date) ? `compare:${sample}:${date}:${hour}:${compared.join(',')}` : null, async signal => {
    return Promise.all(compared.map(async id => {
      try { const [forest, slot] = await Promise.all([forestDetail(id, sample, signal), analysis(id, sample, atKst(date, hour), signal)]); return { id, forest, slot, error: null }; }
      catch (error) { return { id, forest: null, slot: null, error: error instanceof Error ? error : new Error('비교 자료 조회 실패') }; }
    }));
  });
}
