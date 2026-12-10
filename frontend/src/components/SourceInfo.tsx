import { sourceUrl, time } from '../utils/format';
export default function SourceInfo({ url, updatedAt, label = '자료 출처' }: { url: string | null | undefined; updatedAt?: string | null; label?: string }) {
  const href = sourceUrl(url);
  return <div className="source-info">{href ? <a href={href} target="_blank" rel="noreferrer">{label} ↗</a> : <span>{label} 미확인</span>}{updatedAt !== undefined && <span>갱신 {time(updatedAt)} (KST)</span>}</div>;
}
