import type { Conditions, Recommendation } from '../models/domain';
import type { PlanDraft, Preferences } from '../models/plan';
import { PLAN_POLICY } from '../models/plan';
import { atKst, validDate } from '../utils/format';

export function planPeriod(date: string, hour: number, hours: number) {
  if (!validDate(date) || !Number.isInteger(hours) || hours < 1 || hours > 72) throw new Error('날짜와 1~72시간의 방문 길이를 선택해주세요.');
  const startAt = atKst(date, hour);
  const [y, m, d] = date.split('-').map(Number);
  const endAt = new Date(Date.UTC(y, m - 1, d, hour + hours)).toISOString().slice(0, 19) + '+09:00';
  const endDate = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Seoul', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date(Date.parse(endAt) - 1));
  return { startAt, endAt, endDate: endDate === date ? null : endDate };
}
export function defaultPreferences(date: string): Preferences {
  return { policyVersion: PLAN_POLICY, departureArea: null, startDate: date, endDate: null, transportType: null, maxTravelMinutes: null, preferredTime: null, avoidRain: null, profile: 'PHYTONCIDE' };
}
export function recommendationDraft(item: Recommendation, name: string, conditions: Conditions, sessionId: string, messageId: string): PlanDraft {
  return { forestId: item.forestId, forestName: name, startAt: item.startAt, endAt: item.endAt,
    preferences: { ...conditions, policyVersion: PLAN_POLICY }, isSample: item.analysis.phytoncide.isSample,
    sessionId, recommendationMessageId: messageId, recommendationRank: item.rank };
}
export function localParts(iso: string) {
  const parts = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Seoul', year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', hourCycle: 'h23' }).formatToParts(new Date(iso));
  const value = (key: string) => parts.find(p => p.type === key)?.value || '';
  return { date: `${value('year')}-${value('month')}-${value('day')}`, hour: Number(value('hour')) };
}
