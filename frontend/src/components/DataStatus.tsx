import type { ReactNode } from 'react';
import { ApiRequestError } from '../api/apiClient';

export function ErrorNotice({ error, retry }: { error: Error | null; retry?: () => void }) {
  if (!error) return null;
  return <div className="notice error" role="alert"><strong>요청을 확인하지 못했습니다</strong><p>{error.message}</p>
    {error instanceof ApiRequestError && <small>오류 {error.detail.code}{error.detail.requestId && ` · 요청 ${error.detail.requestId}`}</small>}
    {retry && <button className="text-button" onClick={retry}>다시 조회</button>}</div>;
}
export function Loading({ text = '자료를 확인하고 있습니다' }: { text?: string }) { return <div className="loading" role="status"><span className="spinner" />{text}</div>; }
export function Empty({ children }: { children: ReactNode }) { return <div className="empty">{children}</div>; }
export function Safety({ status }: { status?: string }) { return <span className={`badge ${status === 'UNSAFE' ? 'danger' : 'caution'}`}>{status === 'UNSAFE' ? '위험 확인' : status === 'SAFE_CONFIRMED' ? '확인된 조건에 한해 안전' : '안전 미확인'}</span>; }
