import { useEffect, useRef, useState } from 'react';
import type { Forest } from '../models/domain';
import { loadKakaoMap } from '../services/kakaoMapLoader';

export default function KakaoMap({ forests, selected, onSelect, sample }: { forests: Forest[]; selected?: string | null; onSelect?: (id: string) => void; sample: boolean }) {
  const container = useRef<HTMLDivElement>(null);
  const [error, setError] = useState<string | null>(null);
  const [ready, setReady] = useState(false);
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    let alive = true;
    const clean: (() => void)[] = [];
    setReady(false); setError(null);
    if (sample) return;
    const valid = forests.filter(f => !f.isSample && Number.isFinite(f.latitude) && Number.isFinite(f.longitude) && Math.abs(f.latitude) <= 90 && Math.abs(f.longitude) <= 180);
    if (!valid.length) return;
    loadKakaoMap().then(maps => {
      if (!alive || !container.current) return;
      const element = container.current;
      const position = (f: Forest) => new maps.LatLng(f.latitude, f.longitude);
      const map = new maps.Map(element, { center: position(valid[0]), level: 7 });
      const bounds = new maps.LatLngBounds();
      valid.forEach(f => {
        const point = position(f); bounds.extend(point);
        const marker = new maps.Marker({ position: point, map, title: f.name });
        const select = () => onSelect?.(f.id);
        maps.event.addListener(marker, 'click', select);
        clean.push(() => { maps.event.removeListener(marker, 'click', select); marker.setMap(null); });
      });
      if (valid.length > 1) map.setBounds(bounds);
      const chosen = valid.find(f => f.id === selected);
      if (chosen) map.panTo(position(chosen));
      const resize = new ResizeObserver(() => { map.relayout(); if (chosen) map.panTo(position(chosen)); else if (valid.length > 1) map.setBounds(bounds); });
      resize.observe(element); clean.push(() => resize.disconnect());
      setReady(true);
    }).catch(value => { if (alive) setError(value instanceof Error ? value.message : '지도 연결을 확인해주세요.'); });
    return () => { alive = false; clean.forEach(fn => fn()); container.current?.replaceChildren(); };
  }, [forests, selected, sample, onSelect, attempt]);
  return <section className="map-panel" aria-label="장소 지도">
    <div ref={container} className="map-canvas" />
    {!ready && <div className="map-placeholder" role="status"><span aria-hidden="true">↟</span><h3>{sample ? '샘플 위치는 지도에 표시하지 않습니다' : error ? '지도를 이용할 수 없습니다' : forests.length ? '지도를 준비하고 있습니다' : '표시할 장소가 없습니다'}</h3><p>{sample ? '가상 자료의 좌표를 실제 산림 위치로 표시하지 않습니다. 목록에서 연구 엔진의 참고 결과를 살펴보세요.' : error || '확인된 장소만 지도에 표시합니다.'}</p>{error && !sample && <button className="button subtle" onClick={() => setAttempt(value => value + 1)}>지도 다시 시도</button>}</div>}
    <div className="map-caption">{sample ? '시연용 가상 자료' : '실제 장소 대표점 · 산림 내부 환경 실측 위치와 다를 수 있습니다'}</div>
  </section>;
}
