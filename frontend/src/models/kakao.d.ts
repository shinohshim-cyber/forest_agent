export {};
declare global {
  interface Window { kakao?: { maps: KakaoMaps } }
  interface KakaoMaps {
    load(callback: () => void): void;
    LatLng: new (latitude: number, longitude: number) => unknown;
    LatLngBounds: new () => { extend(point: unknown): void };
    Map: new (element: HTMLElement, options: { center: unknown; level: number }) => { setBounds(bounds: unknown): void; panTo(point: unknown): void; relayout(): void };
    Marker: new (options: { position: unknown; map: unknown; title: string }) => { setMap(map: unknown | null): void };
    event: { addListener(target: unknown, name: string, listener: () => void): void; removeListener(target: unknown, name: string, listener: () => void): void };
  }
}
