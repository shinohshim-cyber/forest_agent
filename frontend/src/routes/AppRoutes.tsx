import { Navigate, Route, Routes } from 'react-router-dom';
import { lazy, Suspense } from 'react';
import AppShell from '../components/layout/AppShell';
import { Loading } from '../components/DataStatus';
import DashboardView from '../views/DashboardView';
import ForestsView from '../views/ForestsView';
const PlansView = lazy(() => import('../views/PlansView'));
const PlanDetailView = lazy(() => import('../views/PlanDetailView'));
const PlanCreateView = lazy(() => import('../views/PlanCreateView'));
const NotificationsView = lazy(() => import('../views/NotificationsView'));
const ForestDetailView = lazy(() => import('../views/ForestDetailView'));
const CompareView = lazy(() => import('../views/CompareView'));
const PlannerView = lazy(() => import('../views/PlannerView'));
const HealthView = lazy(() => import('../views/HealthView'));

export default function AppRoutes() {
  return <Suspense fallback={<Loading text="화면을 준비하고 있습니다" />}><Routes><Route element={<AppShell />}><Route index element={<DashboardView />} /><Route path="forests" element={<ForestsView />} /><Route path="forests/:id" element={<ForestDetailView />} /><Route path="compare" element={<CompareView />} /><Route path="planner" element={<PlannerView />} /><Route path="plans" element={<PlansView />} /><Route path="plans/new" element={<PlanCreateView />} /><Route path="plans/:id" element={<PlanDetailView />} /><Route path="notifications" element={<NotificationsView />} /><Route path="health" element={<HealthView />} /><Route path="*" element={<Navigate to="/" replace />} /></Route></Routes></Suspense>;
}
