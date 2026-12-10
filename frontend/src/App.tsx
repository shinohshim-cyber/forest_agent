import { AppProvider } from './controllers/AppContext';
import AppRoutes from './routes/AppRoutes';

export default function App() {
  return <AppProvider><AppRoutes /></AppProvider>;
}
