import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { Navbar } from './components/Navbar';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { StudyPage } from './pages/StudyPage';
import { RandomDrawPage } from './pages/RandomDrawPage';
import { AdminImportPage } from './pages/AdminImportPage';
import { AdminQuestionsPage } from './pages/AdminQuestionsPage';
import { AdminUsersPage } from './pages/AdminUsersPage';

function Protected({
  children,
  adminOnly = false,
  userOnly = false,
}: {
  children: React.ReactNode;
  adminOnly?: boolean;
  userOnly?: boolean;
}) {
  const { user, loading } = useAuth();
  if (loading) {
    return <div className="min-h-screen flex items-center justify-center text-sm text-slate-400">加载中...</div>;
  }
  if (!user) {
    return <Navigate to="/login" replace />;
  }
  if (adminOnly && user.role !== 'ADMIN') {
    return <Navigate to="/" replace />;
  }
  if (userOnly && user.role === 'ADMIN') {
    return <Navigate to="/admin/questions" replace />;
  }
  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />
      {children}
    </div>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter basename="/eightleggedessay">
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route
            path="/"
            element={
              <Protected userOnly>
                <StudyPage />
              </Protected>
            }
          />
          <Route
            path="/random"
            element={
              <Protected userOnly>
                <RandomDrawPage />
              </Protected>
            }
          />
          <Route
            path="/admin/import"
            element={
              <Protected adminOnly>
                <AdminImportPage />
              </Protected>
            }
          />
          <Route
            path="/admin/questions"
            element={
              <Protected adminOnly>
                <AdminQuestionsPage />
              </Protected>
            }
          />
          <Route
            path="/admin/users"
            element={
              <Protected adminOnly>
                <AdminUsersPage />
              </Protected>
            }
          />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
