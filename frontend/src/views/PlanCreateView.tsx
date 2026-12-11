import { Link } from 'react-router-dom';
import PlanEditor from '../components/PlanEditor';

export default function PlanCreateView() {
  return <><Link to="/plans" className="back-link">← 일정 목록</Link><header className="page-heading"><p className="eyebrow">A VIRTUAL JOURNEY</p><h1>샘플 일정 추가</h1><p>저장 전 확인 창에서 조건과 가상 자료 안내를 다시 확인합니다.</p></header><PlanEditor /></>;
}
