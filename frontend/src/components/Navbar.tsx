import { Link, useLocation } from 'react-router-dom';
import { BookOpen, Shuffle, Upload, Settings, LogOut } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export function Navbar() {
  const { user, logout } = useAuth();
  const { pathname } = useLocation();

  if (!user) return null;

  const navItem = (to: string, label: string, icon: React.ReactNode) => {
    const active = pathname === to;
    return (
      <Link
        to={to}
        className={`flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium transition-colors whitespace-nowrap ${
          active
            ? 'bg-indigo-600 text-white shadow-sm'
            : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
        }`}
      >
        {icon}
        <span>{label}</span>
      </Link>
    );
  };

  return (
    <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur">
      <div className="mx-auto flex max-w-7xl items-center justify-between gap-2 px-3 py-2.5 sm:px-6">
        <div className="flex items-center gap-2 sm:gap-4 overflow-x-auto">
          <Link to="/" className="flex items-center gap-2 font-bold text-slate-900 shrink-0">
            <span className="inline-flex h-8 w-8 items-center justify-center rounded-lg bg-indigo-600 text-white text-sm font-bold">
              八
            </span>
            <span className="hidden sm:inline text-base">八股刷题台</span>
          </Link>
          <nav className="flex items-center gap-1">
            {navItem('/', '题库刷题', <BookOpen className="h-4 w-4" />)}
            {navItem('/random', '随机抽题', <Shuffle className="h-4 w-4" />)}
            {user.role === 'ADMIN' && (
              <>
                {navItem('/admin/import', '导入PDF', <Upload className="h-4 w-4" />)}
                {navItem('/admin/questions', '题库管理', <Settings className="h-4 w-4" />)}
              </>
            )}
          </nav>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          <span className="hidden md:inline-flex items-center gap-1.5 rounded-full bg-slate-100 px-3 py-1 text-xs font-medium text-slate-700">
            {user.username}
            {user.role === 'ADMIN' && (
              <span className="rounded bg-indigo-100 px-1.5 py-0.5 text-[10px] font-semibold text-indigo-700">
                管理员
              </span>
            )}
          </span>
          <button
            type="button"
            onClick={logout}
            title="退出登录"
            className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-medium text-slate-600 hover:bg-slate-100"
          >
            <LogOut className="h-3.5 w-3.5" />
            <span className="hidden sm:inline">退出</span>
          </button>
        </div>
      </div>
    </header>
  );
}
