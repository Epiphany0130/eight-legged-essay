import { useEffect, useState } from 'react';
import { Plus, Trash2, Edit3 } from 'lucide-react';
import { api } from '../api/client';
import type { CategoryStats, QuestionSummary } from '../types';

export function AdminQuestionsPage() {
  const [categories, setCategories] = useState<CategoryStats[]>([]);
  const [questions, setQuestions] = useState<QuestionSummary[]>([]);
  const [selectedCat, setSelectedCat] = useState<number | null>(null);
  const [keyword, setKeyword] = useState('');
  const [newCatName, setNewCatName] = useState('');
  const [editing, setEditing] = useState<{ id?: number; categoryId: number; title: string; answerMarkdown: string } | null>(null);
  const [msg, setMsg] = useState<string | null>(null);

  const loadAll = async () => {
    const [cats, qs] = await Promise.all([
      api.listCategories(),
      api.listQuestions({ categoryId: selectedCat, keyword }),
    ]);
    setCategories(cats);
    setQuestions(qs.items);
  };

  useEffect(() => {
    loadAll().catch(() => {});
  }, [selectedCat, keyword]);

  const handleAddCat = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newCatName.trim()) return;
    await api.adminCreateCategory(newCatName.trim());
    setNewCatName('');
    setMsg('分类已创建');
    loadAll();
  };

  const handleEditQuestion = async (id: number) => {
    const d = await api.getQuestion(id);
    setEditing({ id: d.id, categoryId: d.categoryId, title: d.title, answerMarkdown: d.answerMarkdown });
  };

  const handleSaveQuestion = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editing) return;
    if (editing.id) {
      await api.adminUpdateQuestion(editing.id, {
        categoryId: editing.categoryId,
        title: editing.title,
        answerMarkdown: editing.answerMarkdown,
      });
      setMsg('题目已更新');
    } else {
      await api.adminCreateQuestion({
        categoryId: editing.categoryId,
        title: editing.title,
        answerMarkdown: editing.answerMarkdown,
      });
      setMsg('题目已新增');
    }
    setEditing(null);
    loadAll();
  };

  const handleDelete = async (id: number) => {
    if (!window.confirm('确认删除这道题吗？')) return;
    await api.adminDeleteQuestion(id);
    setMsg('已删除');
    loadAll();
  };

  return (
    <div className="mx-auto max-w-6xl px-3 py-6 sm:px-6 space-y-5">
      <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-bold text-slate-900">管理员 · 题库管理</h1>
          <p className="text-xs text-slate-500">共 {categories.length} 个分类，当前列表 {questions.length} 题</p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <form onSubmit={handleAddCat} className="flex gap-1.5">
            <input
              type="text"
              value={newCatName}
              onChange={(e) => setNewCatName(e.target.value)}
              placeholder="新建分类名..."
              className="rounded-xl border border-slate-200 px-3 py-1.5 text-xs"
            />
            <button
              type="submit"
              className="rounded-xl border border-slate-300 px-3 py-1.5 text-xs font-medium hover:bg-slate-50"
            >
              加分类
            </button>
          </form>
          <button
            type="button"
            onClick={() =>
              setEditing({
                categoryId: selectedCat ?? categories[0]?.id ?? 0,
                title: '',
                answerMarkdown: '',
              })
            }
            disabled={categories.length === 0}
            className="inline-flex items-center gap-1 rounded-xl bg-indigo-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
          >
            <Plus className="h-3.5 w-3.5" />
            <span>手动加题</span>
          </button>
        </div>
      </div>

      {msg && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2 text-xs text-emerald-800">
          {msg}
        </div>
      )}

      {editing && (
        <form onSubmit={handleSaveQuestion} className="rounded-2xl border border-indigo-200 bg-white p-5 shadow-sm space-y-3">
          <h2 className="text-sm font-bold text-slate-900">{editing.id ? '编辑题目' : '新增题目'}</h2>
          <div className="grid sm:grid-cols-3 gap-3">
            <select
              value={editing.categoryId}
              onChange={(e) => setEditing({ ...editing, categoryId: Number(e.target.value) })}
              className="rounded-xl border border-slate-300 px-3 py-2 text-xs"
            >
              {categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
            <input
              type="text"
              required
              value={editing.title}
              onChange={(e) => setEditing({ ...editing, title: e.target.value })}
              placeholder="题目标题"
              className="sm:col-span-2 rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <textarea
            rows={6}
            required
            value={editing.answerMarkdown}
            onChange={(e) => setEditing({ ...editing, answerMarkdown: e.target.value })}
            placeholder="参考解析（支持 Markdown）"
            className="w-full rounded-xl border border-slate-300 p-3 text-xs font-mono"
          />
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setEditing(null)}
              className="rounded-xl border border-slate-300 px-4 py-2 text-xs text-slate-600"
            >
              取消
            </button>
            <button
              type="submit"
              className="rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700"
            >
              保存
            </button>
          </div>
        </form>
      )}

      <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm space-y-3">
        <div className="flex flex-wrap gap-2">
          <select
            value={selectedCat ?? ''}
            onChange={(e) => setSelectedCat(e.target.value ? Number(e.target.value) : null)}
            className="rounded-xl border border-slate-200 px-3 py-2 text-xs"
          >
            <option value="">全部分类</option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name} ({c.totalCount})
              </option>
            ))}
          </select>
          <input
            type="text"
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            placeholder="搜索题目..."
            className="flex-1 min-w-[180px] rounded-xl border border-slate-200 px-3 py-2 text-xs"
          />
        </div>

        <div className="divide-y divide-slate-100 max-h-[60vh] overflow-y-auto">
          {questions.map((q) => (
            <div key={q.id} className="flex items-center justify-between gap-3 py-2.5 px-2 hover:bg-slate-50">
              <div className="min-w-0">
                <div className="text-sm font-medium text-slate-800 truncate">{q.title}</div>
                <div className="text-xs text-slate-400">{q.categoryName}</div>
              </div>
              <div className="flex items-center gap-1 shrink-0">
                <button
                  type="button"
                  onClick={() => handleEditQuestion(q.id)}
                  className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-200"
                >
                  <Edit3 className="h-4 w-4" />
                </button>
                <button
                  type="button"
                  onClick={() => handleDelete(q.id)}
                  className="rounded-lg p-1.5 text-rose-500 hover:bg-rose-50"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
