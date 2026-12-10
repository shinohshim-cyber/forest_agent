import { NavLink, Outlet } from 'react-router-dom';
import { useApp } from '../../controllers/AppContext';
import { validDate } from '../../utils/format';

const navigation = [['/', '개요', '◈'], ['/forests', '숲 찾기', '♧'], ['/compare', '자료 비교', '▥'], ['/planner', 'AI 플래너', '✧'], ['/plans', '내 일정', '▦'], ['/notifications', '알림', '◷']] as const;
export default function AppShell() {
  const { sample, date, hour, compared, setSample, setDate, setHour } = useApp();
  return <div className="app-shell"><a className="skip-link" href="#main">본문으로 이동</a>
    <aside className="sidebar"><NavLink to="/" className="brand"><span className="brand-mark" aria-hidden="true">f.</span><span>forest agent<small>숲을 이해하는 작은 여정</small></span></NavLink>
      <nav aria-label="주 메뉴">{navigation.map(([url, name, icon]) => <NavLink to={url} end={url === '/'} key={url}><span aria-hidden="true">{icon}</span>{name}{url === '/compare' && compared.length > 0 && <small>{compared.length}</small>}</NavLink>)}</nav>
      <div className="sidebar-note"><span className="leaf-line" aria-hidden="true">↟</span><p>숲의 수치를 넘어,<br />확인한 근거를 함께.</p><NavLink to="/health">연결 상태 ↗</NavLink></div>
    </aside>
    <div className="workspace"><header className="topbar"><span className="edition">FOREST JOURNAL <span>개인 시연</span></span><div className="mode-switch" aria-label="데이터 모드"><button aria-pressed={!sample} className={!sample ? 'active' : ''} onClick={() => setSample(false)}>실제 자료</button><button aria-pressed={sample} className={sample ? 'active' : ''} onClick={() => setSample(true)}>샘플 시연</button></div></header>
      <div className="context-bar"><p>{sample ? '시연용 예시 데이터 · 실제 관측·위치가 아닙니다' : '실제 장소 · 연구 모델 운영 적용은 검증 대기입니다'}</p><div className="date-controls"><label>기준 날짜 <input type="date" value={date} onInput={e => setDate(e.currentTarget.value)} onChange={e => setDate(e.target.value)} /></label><label>시작 시각 <select value={hour} onChange={e => setHour(Number(e.target.value))}>{Array.from({ length: 24 }, (_, i) => <option key={i} value={i}>{String(i).padStart(2, '0')}:00</option>)}</select></label><span>KST</span></div></div>
      {!validDate(date) && <div className="notice error" role="alert">유효한 기준 날짜를 선택해주세요. 자료 요청을 중지했습니다.</div>}
      <main id="main" key={String(sample)}><Outlet /></main><footer className="footer">Forest Agent <span>실험적 추정 · 건강·안전을 보장하지 않습니다</span></footer>
    </div><nav className="mobile-nav" aria-label="모바일 메뉴">{navigation.map(([url, name, icon]) => <NavLink to={url} end={url === '/'} key={url}><span aria-hidden="true">{icon}</span><small>{name}</small></NavLink>)}</nav>
  </div>;
}
