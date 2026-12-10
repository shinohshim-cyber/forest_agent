import { createContext, useContext, useState } from 'react';
import type { ReactNode } from 'react';
import { today } from '../utils/format';

interface AppState { sample: boolean; date: string; hour: number; compared: string[]; setSample: (v: boolean) => void; setDate: (v: string) => void; setHour: (v: number) => void; toggleCompare: (id: string) => void; clearCompare: () => void }
const Context = createContext<AppState | null>(null);
export function AppProvider({ children }: { children: ReactNode }) {
  const [sample, updateSample] = useState(false);
  const [date, setDate] = useState(today);
  const [hour, setHour] = useState(10);
  const [compared, setCompared] = useState<string[]>([]);
  function setSample(value: boolean) { if (sample === value) return; updateSample(value); setDate(value ? '2027-07-10' : today()); setHour(10); setCompared([]); }
  const toggleCompare = (id: string) => setCompared(ids => ids.includes(id) ? ids.filter(v => v !== id) : ids.length < 3 ? [...ids, id] : ids);
  return <Context.Provider value={{ sample, date, hour, compared, setSample, setDate, setHour, toggleCompare, clearCompare: () => setCompared([]) }}>{children}</Context.Provider>;
}
export function useApp() { const value = useContext(Context); if (!value) throw new Error('화면 설정을 찾을 수 없습니다.'); return value; }
