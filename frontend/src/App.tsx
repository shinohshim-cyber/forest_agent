import { Navigate, Route, Routes } from 'react-router-dom';
import HealthView from './views/HealthView';

export default function App() {
  return <Routes>
    <Route path="/" element={<HealthView />} />
    <Route path="*" element={<Navigate to="/" replace />} />
  </Routes>;
}
