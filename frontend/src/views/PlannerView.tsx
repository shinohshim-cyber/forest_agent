import { useApp } from '../controllers/AppContext';
import { usePlannerController } from '../controllers/usePlannerController';
import { Empty, ErrorNotice, Loading } from '../components/DataStatus';
import RecommendationCard from '../components/RecommendationCard';
import { reason, time } from '../utils/format';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import type { PlanDraft } from '../models/plan';
import { recommendationDraft } from '../services/planDraft';
import PlanConfirmDialog from '../components/PlanConfirmDialog';

const conditionNames: Record<string, string> = {
  startDate: '방문일', endDate: '종료일', departureArea: '출발지', transportType: '교통수단',
  maxTravelMinutes: '최대 이동 시간', preferredTime: '선호 시간', avoidRain: '비 피하기 여부', profile: '선호 기준',
  departureAreaAndTransportType: '출발지와 교통수단', forestName: '산림 이름',
  dateRangeWithin72Hours: '72시간 이내의 올바른 날짜 범위', futureDate: '미래 방문일',
};
export default function PlannerView() {
  const { sample } = useApp();
  const chat = usePlannerController();
  const [draft, setDraft] = useState<PlanDraft | null>(null);
  const navigate = useNavigate();
  const response = chat.response;
  const names = new Map(response?.evidence.map(e => [e.forest.id, e.forest.name]) || []);
  return <><header className="page-heading"><p className="eyebrow">A LITTLE HELP FROM YOUR PLANNER</p><h1>{chat.personalDemo ? '실제 장소 조회' : '숲으로 가는 계획'}</h1><p>{chat.personalDemo ? '세 장소 중 한 곳을 선택해 조회합니다. 전체 조회는 합계 한 번이며 방문일 입력은 필요하지 않습니다.' : '방문일과 선호를 알려주세요. 확인한 근거와 확인하지 못한 조건을 함께 보여드립니다.'}</p></header>
    <div className="planner-layout"><section className="panel planner-input"><span className="badge">{chat.personalDemo ? '개인 시연 · 장소 조회 1회' : sample ? '제한된 샘플 시연' : '실험적 자연어 대화'}</span><h2>{chat.personalDemo ? '조회할 장소 선택' : '어떤 여정을 생각하시나요?'}</h2>
      <p>{chat.personalDemo ? (sample ? '상단에서 실제 자료로 전환해주세요. 이 시연에서는 샘플 요청을 보내지 않습니다.' : '준비된 문장으로 실제 장소를 조회합니다. 실패하거나 취소한 요청도 다시 보내지 않습니다.') : sample ? '상단 방문일을 선택하면 확인된 문장 형식으로 새 시연 대화를 시작합니다.' : '장소와 방문일을 완전한 문장으로 적어주세요. 문장 해석이나 후속 질문이 실패할 수 있습니다.'}</p>
      <form onSubmit={e => { e.preventDefault(); void chat.send(); }}>
        {chat.personalDemo && <><label htmlFor="personal-place">조회할 장소</label><select id="personal-place" value={chat.personalPlace.name} disabled={sample || chat.pending || chat.personalAttempted} onChange={e => chat.selectPersonalPlace(e.target.value)}>{chat.personalPlaces.map(place => <option key={place.name} value={place.name}>{place.name}</option>)}</select></>}
        <label htmlFor="planner-message">{chat.personalDemo || sample ? '시연 요청 문장' : '요청 내용'}</label><textarea id="planner-message" rows={6} value={chat.message} readOnly={chat.personalDemo || sample} maxLength={2000} onChange={e => chat.setMessage(e.target.value)} placeholder="방문일과 선호를 알려주세요" />
        <p className="input-help">{chat.personalDemo ? '장소 정보 조회이며 방문 추천이나 안전 판정이 아닙니다. 자동 모니터링은 비활성입니다.' : sample ? '고정 샘플: 2027-07-10 10~13시 KST · 피톤치드 참고 비교. 날짜로만 시작하는 표현은 누락될 수 있습니다.' : '일정은 이 대화로 자동 변경되지 않습니다. 현재 미래 대기질·실제 이동시간·위험/운영 정보는 미확인입니다.'}</p>
        <div className="inline-actions"><button className="button primary" disabled={!chat.canSend} type="submit">{chat.pending ? '응답 기다리는 중…' : chat.personalDemo ? '실제 장소 조회' : sample ? '새 시연 대화로 추천 ✧' : '대화 보내기 ✧'}</button><button type="button" className="button subtle" disabled={chat.pending} onClick={chat.reset}>대화 비우기</button></div>
      </form>
      {!sample && !chat.personalDemo && <button className="text-button" disabled={chat.pending} onClick={() => chat.setMessage(chat.example)}>방문일을 명시한 예시 사용</button>}
      <p className="muted">{chat.sessionId ? `응답 대화 ${chat.sessionId}` : chat.personalAttempted ? '이 화면에서 조회를 시도했습니다' : '이 화면에서 아직 전송하지 않았습니다'} · 자동 재전송하지 않습니다</p>
      {chat.personalDemo && <p className="notice">{chat.personalAttempted ? '이 화면의 장소 선택과 추가 전송은 중지했습니다. 대화 비우기는 조회 횟수를 복원하지 않습니다.' : '세 장소를 합쳐 한 번만 조회합니다. 이 실행의 남은 횟수는 서버에서 확인하며 새로고침이나 다른 탭으로 복원되지 않습니다.'}</p>}
      <ErrorNotice error={chat.error} />{chat.pending && <Loading text="환경 자료와 요청을 확인하고 있습니다. 최대 120초까지 걸릴 수 있습니다." />}
    </section><section className="planner-output" aria-live="polite" aria-busy={chat.pending}>
      {chat.sent && <div className="user-message"><small>보낸 요청</small><p>{chat.sent}</p></div>}
      {!response && !chat.pending && <Empty><span className="empty-symbol" aria-hidden="true">✧</span><h2>{chat.personalDemo ? '등록된 장소 확인' : '근거가 있는 여정의 시작'}</h2><p>{chat.personalDemo ? '응답이 도착하면 실제 장소 근거를 이곳에서 확인할 수 있습니다.' : '응답이 도착하면 해석한 조건과 참고 시간대를 이곳에서 확인할 수 있습니다.'}</p></Empty>}
      {response && <><div className="assistant-message"><span className="eyebrow">FOREST AGENT · {({ ANSWERED: '응답', CLARIFICATION: '조건 확인 필요', NO_MATCH: '결과 없음', PARTIAL: '부분 자료 · 참고 비교' })[response.status]}</span><p>{response.answer}</p>
        <dl className="condition-summary"><div><dt>해석된 방문일</dt><dd>{response.conditions.startDate || '미확인'}</dd></div><div><dt>프로필</dt><dd>{response.conditions.profile}</dd></div><div><dt>출발지</dt><dd>{response.conditions.departureArea || '미확인'}</dd></div><div><dt>이동 제한</dt><dd>{response.conditions.maxTravelMinutes === null ? '지정 없음' : `${response.conditions.maxTravelMinutes}분`}</dd></div></dl>
        <dl className="condition-summary"><div><dt>종료일</dt><dd>{response.conditions.endDate || '지정 없음'}</dd></div><div><dt>교통수단</dt><dd>{response.conditions.transportType || '미확인'}</dd></div><div><dt>선호 시간</dt><dd>{response.conditions.preferredTime || '지정 없음'}</dd></div><div><dt>비 피하기</dt><dd>{response.conditions.avoidRain === null ? '지정 없음' : response.conditions.avoidRain ? '예' : '아니요'}</dd></div></dl>
        {response.warnings.length > 0 && <div className="notice">{response.warnings.map((warning, index) => <p key={index}>{reason(warning)}</p>)}</div>}
        {response.missingFields.length > 0 && <p className="notice">확인할 조건: {Array.from(new Set(response.missingFields.map(k => Object.hasOwn(conditionNames, k) ? conditionNames[k] : '추가 조건'))).join(', ')}</p>}
        {chat.mismatch && <p className="notice error">선택한 방문일/프로필과 해석 결과가 다릅니다. 참고 결과를 선택 조건에 맞는 추천으로 표시하지 않습니다.</p>}
        <small className="muted">요청 {response.requestId}</small></div>
        {!chat.mismatch && response.recommendations.map(r => <RecommendationCard key={`${r.forestId}:${r.startAt}`} item={r} name={names.get(r.forestId) || `장소 ${r.forestId}`} save={sample && !chat.pending ? () => setDraft(recommendationDraft(r, names.get(r.forestId) || `장소 ${r.forestId}`, response.conditions, response.sessionId, response.messageId)) : undefined} />)}
        {!chat.mismatch && response.evidence.length > 0 && !response.recommendations.length && <div className="panel"><h2>확인한 장소</h2>{response.evidence.map(e => <p key={e.forest.id}>{e.forest.name} · {e.forest.isSample ? '가상 샘플' : '실제 장소'} · 운영/안전 미확인</p>)}</div>}
      </>}
    </section></div>
    <section className="history-section"><button className="text-button" onClick={() => chat.setShowHistory(v => !v)} disabled={chat.pending}>{chat.showHistory ? '대화 기록 접기' : '이전 대화 기록 보기'} →</button>
      {chat.showHistory && <div className="panel"><p className="muted">전체 모드 기준 {chat.sessionPage + 1}페이지에서 현재 모드에 해당하는 대화만 표시합니다. 기록 열람은 현재 요청에 자동으로 이어붙이지 않습니다.</p><ErrorNotice error={chat.history.error} retry={chat.history.refresh} />{chat.history.loading && <Loading />}
        <div className="history-list">{chat.history.data?.items.filter(s => s.isSample === sample).map(s => <button disabled={chat.pending} key={s.id} aria-pressed={chat.historyId === s.id} onClick={() => chat.selectHistory(s.id)}>대화 {s.id} · {time(s.updatedAt)} (KST)</button>)}</div>
        {chat.history.data && <div className="pagination"><button disabled={!chat.sessionPage || chat.pending} onClick={() => chat.setSessionPage(n => n - 1)}>이전 대화 목록</button><button disabled={chat.pending || (chat.sessionPage + 1) * chat.history.data.size >= chat.history.data.total} onClick={() => chat.setSessionPage(n => n + 1)}>다음 대화 목록</button></div>}
        <ErrorNotice error={chat.transcript.error} />{chat.transcript.loading && <Loading />}
        {chat.transcript.data && <div className="transcript"><h3>대화 {chat.historyId}의 저장된 메시지</h3>{chat.transcript.data.items.map(m => <article key={m.id}><strong>{m.role === 'USER' ? '사용자' : 'Forest Agent'}</strong><small>{time(m.createdAt)} (KST)</small><p>{m.content}</p></article>)}<div className="pagination"><button disabled={!chat.messagePage} onClick={() => chat.setMessagePage(n => n - 1)}>이전 메시지</button><span>{chat.messagePage + 1}페이지</span><button disabled={(chat.messagePage + 1) * chat.transcript.data.size >= chat.transcript.data.total} onClick={() => chat.setMessagePage(n => n + 1)}>다음 메시지</button></div></div>}
      </div>}
    </section>
    {draft && response && draft.recommendationMessageId === response.messageId && !chat.mismatch && <PlanConfirmDialog draft={draft} close={() => setDraft(null)} saved={saved => { if (saved) navigate(`/plans/${saved.id}`); }} />}
  </>;
}
