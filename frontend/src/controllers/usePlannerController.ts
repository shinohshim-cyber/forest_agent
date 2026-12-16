import { useEffect, useRef, useState } from 'react';
import { sendMessage, sessions, messages } from '../api/agentApi';
import type { ChatMessage, ChatResponse } from '../models/domain';
import { validDate } from '../utils/format';
import { useApp } from './AppContext';
import { useResource } from './useResource';
import { personalDemo, personalPlaces, personalScreenState } from '../utils/personalDemo';

export function usePlannerController() {
  const { sample, date } = useApp();
  const [personalPlace, setPersonalPlace] = useState(personalScreenState.place);
  const example = personalDemo ? personalPlace.message : `방문일은 ${date}입니다. 피톤치드 우선으로 산림을 추천해주세요.`;
  const [message, setMessage] = useState(example);
  const [response, setResponse] = useState<ChatResponse | null>(null);
  const [error, setError] = useState<Error | null>(null);
  const [pending, setPending] = useState(false);
  const [sent, setSent] = useState('');
  const [sessionId, setSessionId] = useState<string | undefined>();
  const active = useRef<AbortController | null>(null);
  const sending = useRef(false);
  const attempted = useRef(personalDemo && personalScreenState.attempted);
  const [personalAttempted, setPersonalAttempted] = useState(personalDemo && personalScreenState.attempted);
  const [showHistory, setShowHistory] = useState(false);
  const [sessionPage, setSessionPage] = useState(0);
  const [historyId, setHistoryId] = useState<string | null>(null);
  const [messagePage, setMessagePage] = useState(0);
  const history = useResource(showHistory ? `sessions:${sample}:${sessionPage}` : null, signal => sessions(sessionPage, signal));
  const transcript = useResource(historyId ? `messages:${historyId}:${messagePage}` : null, signal => messages(historyId!, messagePage, signal));

  function reset() { active.current?.abort(); active.current = null; sending.current = false; setPending(false); setResponse(null); setError(null); setSent(''); setSessionId(undefined); setHistoryId(null); }
  useEffect(() => { reset(); setMessage(example); return () => active.current?.abort(); }, [sample, date]);
  function selectPersonalPlace(name: string) {
    if (!personalDemo || sample || sending.current || attempted.current || personalScreenState.attempted) return;
    const selected = personalPlaces.find(place => place.name === name);
    if (!selected) return;
    personalScreenState.place = selected;
    setPersonalPlace(selected); setMessage(selected.message);
  }
  async function send() {
    if (sending.current || (personalDemo ? sample || attempted.current || personalScreenState.attempted : !message.trim() || !validDate(date))) return;
    if (personalDemo) { personalScreenState.attempted = true; attempted.current = true; setPersonalAttempted(true); }
    const outgoing = personalDemo ? personalPlace.message : message.trim();
    const controller = new AbortController();
    active.current = controller;
    sending.current = true;
    setPending(true); setError(null); setResponse(null); setSent(outgoing);
    try {
      const result = await sendMessage(outgoing, sample, personalDemo || sample ? undefined : sessionId, sample, controller.signal);
      if (controller.signal.aborted || active.current !== controller) return;
      setSessionId(result.sessionId); setResponse(result); history.refresh();
    } catch (value) {
      if (!controller.signal.aborted && active.current === controller) setError(value instanceof Error ? value : new Error('대화 응답을 확인할 수 없습니다.'));
    } finally {
      if (active.current === controller) { sending.current = false; setPending(false); active.current = null; }
    }
  }
  function selectHistory(id: string) { if (pending) return; setHistoryId(id); setMessagePage(0); }
  const mismatch = !!response && ((response.conditions.startDate !== null && response.conditions.startDate !== date) || (sample && (response.conditions.startDate !== date || response.conditions.profile !== 'PHYTONCIDE')));
  const canSend = !pending && (personalDemo ? !sample && !personalAttempted : !!message.trim() && validDate(date));
  return { message, setMessage, example, response, error, pending, sent, sessionId, mismatch, send, reset, canSend, personalDemo, personalAttempted,
    personalPlaces, personalPlace, selectPersonalPlace,
    showHistory, setShowHistory, sessionPage, setSessionPage, history, historyId, selectHistory, transcript, messagePage, setMessagePage };
}
