import { analysis } from '../api/analysisApi';
import { forestDetail } from '../api/forestApi';
import { atKst, validDate } from '../utils/format';
import { useApp } from './AppContext';
import { useResource } from './useResource';

export function useCompareController() {
  const { sample, date, hour, compared } = useApp();
  return useResource(compared.length && validDate(date) ? `compare:${sample}:${date}:${hour}:${compared.join(',')}` : null, async signal => {
    return Promise.all(compared.map(async id => {
      const [detail, analysisResult] = await Promise.allSettled([
        forestDetail(id, sample, signal),
        analysis(id, sample, atKst(date, hour), signal),
      ]);
      return {
        id,
        forest: detail.status === 'fulfilled' ? detail.value : null,
        slot: analysisResult.status === 'fulfilled' ? analysisResult.value : null,
        detailError: detail.status === 'rejected' ? asError(detail.reason, '장소 정보 조회 실패') : null,
        analysisError: analysisResult.status === 'rejected' ? asError(analysisResult.reason, '분석 자료 조회 실패') : null,
      };
    }));
  });
}

function asError(value: unknown, fallback: string): Error {
  return value instanceof Error ? value : new Error(fallback);
}
