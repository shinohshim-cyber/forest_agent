let loading: Promise<KakaoMaps> | null = null;
export function loadKakaoMap(): Promise<KakaoMaps> {
  const key = import.meta.env.VITE_KAKAO_MAP_JS_KEY;
  if (typeof key !== 'string' || !key.trim()) return Promise.reject(new Error('지도 설정이 준비되지 않았습니다. 장소 목록은 계속 이용할 수 있습니다.'));
  if (!loading) loading = new Promise((resolve, reject) => {
    const script = document.createElement('script');
    const timer = window.setTimeout(() => fail(), 12_000);
    function fail() { window.clearTimeout(timer); script.remove(); loading = null; reject(new Error('지도 연결을 확인하지 못했습니다. 장소 목록은 계속 이용할 수 있습니다.')); }
    script.src = 'https://dapi.kakao.com/v2/maps/sdk.js?' + new URLSearchParams({ appkey: key.trim(), autoload: 'false' });
    script.async = true;
    script.onerror = fail;
    script.onload = () => {
      const maps = window.kakao?.maps;
      if (!maps) { fail(); return; }
      maps.load(() => { window.clearTimeout(timer); resolve(maps); });
    };
    document.head.appendChild(script);
  });
  return loading;
}
