let loading: Promise<KakaoMaps> | null = null;
export function loadKakaoMap(): Promise<KakaoMaps> {
  const key = import.meta.env.VITE_KAKAO_MAP_JS_KEY;
  if (typeof key !== 'string' || !key.trim()) return Promise.reject(new Error('지도 설정이 준비되지 않았습니다. 장소 목록은 계속 이용할 수 있습니다.'));
  if (!loading) loading = new Promise((resolve, reject) => {
    const script = document.createElement('script');
    let settled = false;
    const timer = window.setTimeout(() => fail(), 12_000);
    function fail() {
      if (settled) return;
      settled = true;
      window.clearTimeout(timer);
      script.onload = null;
      script.onerror = null;
      script.remove();
      loading = null;
      reject(new Error('지도 연결을 확인하지 못했습니다. 네트워크와 지도 서비스의 허용 주소 설정을 확인한 뒤 다시 시도해주세요. 장소 목록은 계속 이용할 수 있습니다.'));
    }
    script.src = 'https://dapi.kakao.com/v2/maps/sdk.js?' + new URLSearchParams({ appkey: key.trim(), autoload: 'false' });
    script.async = true;
    script.onerror = fail;
    script.onload = () => {
      const maps = window.kakao?.maps;
      if (!maps) { fail(); return; }
      try {
        maps.load(() => {
          if (settled) return;
          settled = true;
          window.clearTimeout(timer);
          script.onload = null;
          script.onerror = null;
          resolve(maps);
        });
      } catch {
        fail();
      }
    };
    document.head.appendChild(script);
  });
  return loading;
}
