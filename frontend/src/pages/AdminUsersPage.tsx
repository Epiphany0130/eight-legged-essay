import { useEffect, useState } from 'react';
import { Coins, PlusCircle, ShieldCheck, Trash2, UserCheck, UserX } from 'lucide-react';
import { api } from '../api/client';
import type { AdminUserView } from '../types';

export function AdminUsersPage() {
  const [users, setUsers] = useState<AdminUserView[]>([]);
  const [loading, setLoading] = useState(true);
  const [customAmounts, setCustomAmounts] = useState<Record<number, string>>({});
  const [msg, setMsg] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadUsers = async () => {
    setLoading(true);
    try {
      const list = await api.adminListUsers();
      setUsers(list);
    } catch (e: any) {
      setError(e?.message || '加载用户列表失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadUsers();
  }, []);

  const handleTopUp = async (user: AdminUserView, delta: number) => {
    if (!delta || Number.isNaN(delta)) return;
    setError(null);
    setMsg(null);
    try {
      const updated = await api.adminTopUpCredits(user.id, delta);
      setUsers((prev) => prev.map((u) => (u.id === user.id ? updated : u)));
      setCustomAmounts((prev) => ({ ...prev, [user.id]: '' }));
      setMsg(`已为用户 ${user.username} ${delta > 0 ? `补充 ${delta}` : `扣减 ${Math.abs(delta)}`} 积分（当前补充积分余额：${updated.bonusCredits}）`);
    } catch (e: any) {
      setError(e?.message || '调整积分失败');
    }
  };

  const handleToggleStatus = async (user: AdminUserView) => {
    setError(null);
    setMsg(null);
    try {
      const updated = await api.adminUpdateUserStatus(user.id, !user.enabled);
      setUsers((prev) => prev.map((u) => (u.id === user.id ? updated : u)));
      setMsg(`已${updated.enabled ? '启用' : '禁用'}用户 ${user.username}`);
    } catch (e: any) {
      setError(e?.message || '更新状态失败');
    }
  };

  const handleDelete = async (user: AdminUserView) => {
    if (!window.confirm(`确认删除用户「${user.username}」及其刷题记录吗？此操作不可恢复。`)) return;
    setError(null);
    setMsg(null);
    try {
      await api.adminDeleteUser(user.id);
      setUsers((prev) => prev.filter((u) => u.id !== user.id));
      setMsg(`已删除用户 ${user.username}`);
    } catch (e: any) {
      setError(e?.message || '删除用户失败');
    }
  };

  return (
    <div className="mx-auto max-w-6xl px-3 py-6 sm:px-6 space-y-5">
      <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-bold text-slate-900">管理员 · 用户与积分管理</h1>
          <p className="text-xs text-slate-500 mt-1">
            共 {users.length} 个账号。每日免费积分用完后会自动消耗管理员补充的持久化积分；直接看解析始终不消耗积分。
          </p>
        </div>
      </div>

      {msg && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-xs sm:text-sm text-emerald-800">
          {msg}
        </div>
      )}
      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-2.5 text-xs sm:text-sm text-rose-700">
          {error}
        </div>
      )}

      <div className="rounded-2xl border border-slate-200 bg-white shadow-sm overflow-hidden">
        {loading ? (
          <div className="p-10 text-center text-sm text-slate-400">加载用户中...</div>
        ) : (
          <div className="divide-y divide-slate-100">
            {users.map((u) => (
              <div
                key={u.id}
                className="p-4 sm:p-5 flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4 hover:bg-slate-50/70"
              >
                <div className="space-y-1.5">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="text-sm font-bold text-slate-900">{u.username}</span>
                    {u.role === 'ADMIN' ? (
                      <span className="inline-flex items-center gap-1 rounded-full bg-indigo-100 px-2.5 py-0.5 text-[11px] font-semibold text-indigo-700">
                        <ShieldCheck className="h-3 w-3" />
                        管理员
                      </span>
                    ) : (
                      <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-[11px] font-medium text-slate-600">
                        普通用户
                      </span>
                    )}
                    <span
                      className={`rounded-full px-2.5 py-0.5 text-[11px] font-medium ${
                        u.enabled ? 'bg-emerald-50 text-emerald-700' : 'bg-rose-50 text-rose-700'
                      }`}
                    >
                      {u.enabled ? '正常' : '已禁用'}
                    </span>
                  </div>

                  {u.role === 'USER' && (
                    <div className="flex flex-wrap items-center gap-3 text-xs text-slate-600">
                      <span className="inline-flex items-center gap-1 font-medium text-amber-700">
                        <Coins className="h-3.5 w-3.5" />
                        今日可用总积分：{u.remainingToday}
                      </span>
                      <span>
                        今日免费已用：{u.usedToday} / {u.dailyLimit}
                      </span>
                      <span>补充积分余额：{u.bonusCredits}</span>
                    </div>
                  )}
                </div>

                {u.role === 'USER' && (
                  <div className="flex flex-wrap items-center gap-2">
                    <button
                      type="button"
                      onClick={() => handleTopUp(u, 50)}
                      className="inline-flex items-center gap-1 rounded-xl border border-amber-200 bg-amber-50 px-3 py-1.5 text-xs font-semibold text-amber-800 hover:bg-amber-100"
                    >
                      <PlusCircle className="h-3.5 w-3.5" />
                      +50 积分
                    </button>
                    <button
                      type="button"
                      onClick={() => handleTopUp(u, 100)}
                      className="inline-flex items-center gap-1 rounded-xl border border-amber-200 bg-amber-50 px-3 py-1.5 text-xs font-semibold text-amber-800 hover:bg-amber-100"
                    >
                      <PlusCircle className="h-3.5 w-3.5" />
                      +100 积分
                    </button>
                    <form
                      onSubmit={(e) => {
                        e.preventDefault();
                        const val = Number(customAmounts[u.id]);
                        if (val) handleTopUp(u, val);
                      }}
                      className="flex items-center gap-1"
                    >
                      <input
                        type="number"
                        value={customAmounts[u.id] ?? ''}
                        onChange={(e) => setCustomAmounts((prev) => ({ ...prev, [u.id]: e.target.value }))}
                        placeholder="自定义"
                        className="w-20 rounded-xl border border-slate-200 px-2.5 py-1.5 text-xs"
                      />
                      <button
                        type="submit"
                        className="rounded-xl bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                      >
                        补充
                      </button>
                    </form>

                    <button
                      type="button"
                      onClick={() => handleToggleStatus(u)}
                      className={`inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium ${
                        u.enabled
                          ? 'border-slate-200 text-slate-600 hover:bg-slate-100'
                          : 'border-emerald-200 bg-emerald-50 text-emerald-700 hover:bg-emerald-100'
                      }`}
                    >
                      {u.enabled ? <UserX className="h-3.5 w-3.5" /> : <UserCheck className="h-3.5 w-3.5" />}
                      <span>{u.enabled ? '禁用' : '启用'}</span>
                    </button>

                    <button
                      type="button"
                      onClick={() => handleDelete(u)}
                      className="rounded-xl p-1.5 text-rose-500 hover:bg-rose-50"
                      title="删除用户"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
