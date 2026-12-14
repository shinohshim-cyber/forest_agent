import { useState } from 'react';
import type { Forest, Profile } from '../models/domain';
import type { Plan, PlanDraft } from '../models/plan';
import { defaultPreferences, localParts, planPeriod } from '../services/planDraft';
import { listForests } from '../api/forestApi';
import { useResource } from './useResource';
import { useApp } from './AppContext';
import { ordinaryPreferences } from '../services/planPurpose';

export function usePlanEditor(plan?: Plan) {
  const app = useApp();
  const original = plan ? localParts(plan.startAt) : { date: app.date, hour: app.hour };
  const [date, setDate] = useState(original.date);
  const [hour, setHour] = useState(original.hour);
  const [hours, setHours] = useState(plan ? (Date.parse(plan.endAt) - Date.parse(plan.startAt)) / 3600_000 : 1);
  const [forestId, setForestId] = useState(plan?.forestId || '');
  const [profile, setProfile] = useState<Profile>(plan?.preferences.profile || 'PHYTONCIDE');
  const [draft, setDraft] = useState<PlanDraft | null>(null);
  const [error, setError] = useState<Error | null>(null);
  const forests = useResource(`plan-forests:${app.sample}`, signal => listForests(app.sample, '', 0, signal));
  function review() {
    setError(null);
    try {
      const selected: Forest | undefined = forests.data?.items.find(f => f.id === forestId);
      if (!selected) throw new Error('등록된 장소를 선택해주세요.');
      const period = planPeriod(date, hour, hours);
      setDraft({ forestId: selected.id, forestName: selected.name, isSample: app.sample, startAt: period.startAt, endAt: period.endAt,
        preferences: { ...(plan ? ordinaryPreferences(plan) : defaultPreferences(date)), startDate: date, endDate: period.endDate, profile } });
    } catch (value) { setError(value instanceof Error ? value : new Error('입력 조건을 확인해주세요.')); }
  }
  return { date, setDate, hour, setHour, hours, setHours, forestId, setForestId, profile, setProfile, forests, draft, setDraft, error, review };
}
