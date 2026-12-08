import { Link, useLocation } from 'react-router-dom';
import { BookOpen, Shuffle, Upload, Settings, LogOut, Coins, Users } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export function Navbar() {
  const { user, quota, logout } = useAuth();
  const { pathname } = useLocation();

  if (!user) return null;

  const isAdmin = user.role === 'ADMIN';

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
          <Link
            to={isAdmin ? '/admin/questions' : '/'}
            className="flex items-center gap-2 font-bold text-slate-900 shrink-0"
          >
            <span className="inline-flex h-8 w-8 items-center justify-center rounded-lg bg-indigo-600 text-white text-sm font-bold">
              八
            </span>
            <span className="hidden sm:inline text-base">
              {isAdmin ? '八股管理后台' : '八股刷题台'}
            </span>
          </Link>

          <nav className="flex items-center gap-1">
            {isAdmin ? (
              <>
                {navItem('/admin/questions', '题库管理', <Settings className="h-4 w-4" />)}
                {navItem('/admin/import', '导入 PDF', <Upload className="h-4 w-4" />)}
                {navItem('/admin/users', '用户与积分', <Users className="h-4 w-4" />)}
              </>
            ) : (
              <>
                {navItem('/', '题库刷题', <BookOpen className="h-4 w-4" />)}
                {navItem('/random', '随机抽题', <Shuffle className="h-4 w-4" />)}
              </>
            )}
          </nav>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          {!isAdmin && quota && (
            <div
              title={`今日可用 AI 积分 ${quota.remainingToday}（每日免费 ${quota.dailyLimit} + 补充积分 ${quota.bonusCredits}；仅 AI 点评与引导各消耗 1 积分，直接看解析不消耗积分）`}
              className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-1 text-xs font-semibold ${
                quota.remainingToday > 0
                  ? 'border-amber-200 bg-amber-50 text-amber-800'
                  : 'border-rose-200 bg-rose-50 text-rose-700'
              }`}
            >
              <Coins className="h-3.5 w-3.5" />
              <span>
                AI 积分 {quota.remainingToday}
                {quota.bonusCredits > 0 ? ` (含补充${quota.bonusCredits})` : `/${quota.dailyLimit}`}
              </span>
            </div>
          )}
          <span className="hidden md:inline-flex items-center gap-1.5 rounded-full bg-slate-100 px-3 py-1 text-xs font-medium text-slate-700">
            {user.username}
            {isAdmin && (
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
