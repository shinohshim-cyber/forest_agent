import { useHealth } from '../hooks/useHealth';

export default function HealthView() {
  const { spring, ai, loading, checkedAt, refresh } = useHealth();
  return <section className="mx-auto max-w-4xl px-6 py-14 md:py-24">
    <header className="mb-12">
      <p className="mb-4 text-sm font-semibold tracking-widest text-emerald-800">FOREST AGENT</p>
      <h1 className="text-4xl font-semibold tracking-tight md:text-5xl">숲으로 향하는 첫걸음</h1>
      <p className="mt-5 max-w-xl text-lg leading-relaxed text-stone-600">
        산림욕 플래너를 준비하고 있습니다. 지금은 서비스 연결 상태를 확인할 수 있습니다.
      </p>
    </header>
    <section aria-labelledby="status-title" className="rounded-3xl border border-stone-200 bg-white p-6 shadow-sm md:p-8">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <h2 id="status-title" className="text-xl font-semibold">실행 상태</h2>
        <button onClick={() => void refresh()} disabled={loading}
          className="rounded-full bg-emerald-900 px-5 py-2.5 font-medium text-white hover:bg-emerald-800 disabled:opacity-50">
          {loading ? '확인 중…' : '다시 확인'}
        </button>
      </div>
      <div aria-live="polite" aria-busy={loading} className="mt-6 grid gap-4 md:grid-cols-2">
        <article className="rounded-2xl bg-stone-50 p-5">
          <h3 className="font-semibold">서비스 서버</h3>
          <p className="mt-2 text-stone-600">{loading ? '연결 확인 중' : spring.error || (spring.data?.status === 'UP' ? '연결됨' : '상태 확인 필요')}</p>
        </article>
        <article className="rounded-2xl bg-stone-50 p-5">
          <h3 className="font-semibold">분석 서버</h3>
          <p className="mt-2 text-stone-600">{loading ? '연결 확인 중' : ai.error || (ai.data?.status === 'UP' ? '연결됨' : '상태 확인 필요')}</p>
          {ai.data && <p className="mt-2 text-sm text-stone-500">
            {ai.data.providerConfigured ? 'LLM 설정 있음 · 실제 호출 미확인' : 'LLM 설정 대기'}
          </p>}
        </article>
      </div>
      <p className="mt-6 text-sm text-stone-500">최근 확인: {checkedAt ? checkedAt + ' (KST)' : '아직 확인하지 않음'}</p>
    </section>
    <aside className="mt-6 rounded-2xl border border-amber-200 bg-amber-50 px-6 py-5 text-sm leading-relaxed text-amber-950">
      이 화면은 서비스 연결 상태만 확인합니다. 데이터베이스는 {spring.data?.databaseStatus === 'NOT_CONNECTED' ? '연결하지 않았습니다' : '이 응답만으로 연결을 확정할 수 없습니다'}.
      산림 조회·샘플 참고 비교·명시 확인한 가상 일정 저장과 알림 읽기를 메뉴에서 확인할 수 있습니다. 모니터링·제안 생성·실제 연구 계산은 검증 또는 연결 대기입니다.
    </aside>
  </section>;
}
