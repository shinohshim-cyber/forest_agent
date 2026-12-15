import { forestDetail } from '../api/forestApi';
import { forecast } from '../api/analysisApi';
import { savedEnvironment } from '../api/environmentApi';
import { rangeKst, validDate } from '../utils/format';
import { useApp } from './AppContext';
import { useResource } from './useResource';

export function useForestDetailController(id: string) {
  const { sample, date, hour } = useApp();
  const forest = useResource(`detail:${id}:${sample}`, signal => forestDetail(id, sample, signal));
  const slots = useResource(sample && forest.data && validDate(date) ? `forecast:${id}:${sample}:${date}:${hour}` : null, signal => {
    const range = rangeKst(date, hour);
    return forecast(id, sample, range.from, range.to, sample ? 'PHYTONCIDE' : 'BALANCED', signal);
  });
  const saved = useResource(!sample && forest.data && validDate(date) ? `saved:${id}:${sample}:${date}:${hour}` : null, signal => {
    const range = rangeKst(date, hour);
    return savedEnvironment(id, sample, range.from, range.to, signal);
  });
  return { forest, slots, saved };
}
