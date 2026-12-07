import { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { ChevronLeft, ChevronRight, ListFilter, Search, X } from 'lucide-react';
import { api } from '../api/client';
import {
  MASTERY_META,
  type CategoryStats,
  type MasteryStatus,
  type QuestionDetail,
  type QuestionSummary,
} from '../types';
import { QuestionStage } from '../components/QuestionStage';

export function StudyPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [categories, setCategories] = useState<CategoryStats[]>([]);
  const [selectedCat, setSelectedCat] = useState<number | null>(() => {
    const raw = searchParams.get('cat');
    return raw ? Number(raw) : null;
  });
  const [masteryFilter, setMasteryFilter] = useState<string>(() => searchParams.get('mastery') || 'ALL');
  const [keyword, setKeyword] = useState('');
  const [questions, setQuestions] = useState<QuestionSummary[]>([]);
  const [activeId, setActiveId] = useState<number | null>(() => {
    const raw = searchParams.get('q');
    return raw ? Number(raw) : null;
  });
  const [detail, setDetail] = useState<QuestionDetail | null>(null);
  const [loadingList, setLoadingList] = useState(true);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [savingMastery, setSavingMastery] = useState(false);
  const [mobileDrawerOpen, setMobileDrawerOpen] = useState(false);

  const loadCategories = () => {
    api.listCategories().then(setCategories).catch(() => {});
  };

  useEffect(() => {
    loadCategories();
  }, []);

  useEffect(() => {
    setLoadingList(true);
    api
      .listQuestions({ categoryId: selectedCat, masteryStatus: masteryFilter, keyword })
      .then((res) => {
        setQuestions(res.items);
        if (res.items.length > 0) {
          setActiveId((prev) => (prev && res.items.some((q) => q.id === prev) ? prev : res.items[0].id));
        } else {
          setActiveId(null);
          setDetail(null);
        }
      })
      .finally(() => setLoadingList(false));
  }, [selectedCat, masteryFilter, keyword]);

  useEffect(() => {
    if (!activeId) return;
    const next = new URLSearchParams(searchParams);
    next.set('q', String(activeId));
    if (selectedCat) next.set('cat', String(selectedCat));
    else next.delete('cat');
    if (masteryFilter !== 'ALL') next.set('mastery', masteryFilter);
    else next.delete('mastery');
    setSearchParams(next, { replace: true });

    setLoadingDetail(true);
    api
      .getQuestion(activeId)
      .then(setDetail)
      .finally(() => setLoadingDetail(false));
  }, [activeId, selectedCat, masteryFilter]);

  const currentIndex = useMemo(
    () => questions.findIndex((q) => q.id === activeId),
    [questions, activeId]
  );

  const goOffset = (delta: number) => {
    if (questions.length === 0 || currentIndex < 0) return;
    const nextIdx = (currentIndex + delta + questions.length) % questions.length;
    setActiveId(questions[nextIdx].id);
  };

  const handleAutoMastery = (status: MasteryStatus) => {
    if (!detail) return;
    setDetail({ ...detail, masteryStatus: status });
    setQuestions((prev) =>
      prev.map((q) => (q.id === detail.id ? { ...q, masteryStatus: status } : q))
    );
    loadCategories();
  };

  const handleMasteryChange = async (status: MasteryStatus) => {
    if (!detail) return;
    setSavingMastery(true);
    try {
      const updated = await api.updateMastery(detail.id, status);
      setDetail(updated);
      setQuestions((prev) =>
        prev.map((q) => (q.id === detail.id ? { ...q, masteryStatus: status } : q))
      );
      loadCategories();
    } finally {
      setSavingMastery(false);
    }
  };

  const sidebarContent = (
    <div className="flex h-full flex-col bg-white">
      <div className="border-b border-slate-200 p-3 space-y-2.5">
        <div className="flex items-center justify-between lg:hidden">
          <span className="text-sm font-semibold text-slate-800">题目列表 ({questions.length})</span>
          <button
            type="button"
            onClick={() => setMobileDrawerOpen(false)}
            className="rounded-lg p-1 text-slate-500 hover:bg-slate-100"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="relative">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
          <input
            type="text"
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            placeholder="搜索题目关键字..."
            className="w-full rounded-xl border border-slate-200 bg-slate-50 py-2 pl-9 pr-3 text-xs focus:border-indigo-500 focus:bg-white focus:outline-none"
          />
        </div>

        <select
          value={selectedCat ?? ''}
          onChange={(e) => setSelectedCat(e.target.value ? Number(e.target.value) : null)}
          className="w-full rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs text-slate-700 focus:border-indigo-500 focus:outline-none"
        >
          <option value="">全部分类 ({categories.reduce((s, c) => s + c.totalCount, 0)})</option>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name} ({c.masteredCount}/{c.totalCount})
            </option>
          ))}
        </select>

        <div className="flex flex-wrap gap-1">
          {[
            { k: 'ALL', l: '全部' },
            { k: 'UNPRACTICED', l: '未刷' },
            { k: 'UNKNOWN', l: '不会' },
            { k: 'VAGUE', l: '模糊' },
            { k: 'MASTERED', l: '已掌握' },
          ].map((item) => (
            <button
              key={item.k}
              type="button"
              onClick={() => setMasteryFilter(item.k)}
              className={`rounded-lg px-2 py-1 text-[11px] font-medium ${
                masteryFilter === item.k
                  ? 'bg-indigo-600 text-white'
                  : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
              }`}
            >
              {item.l}
            </button>
          ))}
        </div>
      </div>

      <div className="flex-1 overflow-y-auto divide-y divide-slate-100">
        {loadingList ? (
          <div className="p-6 text-center text-xs text-slate-400">加载题库中...</div>
        ) : questions.length === 0 ? (
          <div className="p-6 text-center text-xs text-slate-400">当前筛选条件下暂无题目</div>
        ) : (
          questions.map((q, idx) => {
            const active = q.id === activeId;
            const meta = MASTERY_META[q.masteryStatus];
            return (
              <button
                key={q.id}
                type="button"
                onClick={() => {
                  setActiveId(q.id);
                  setMobileDrawerOpen(false);
                }}
                className={`w-full px-3.5 py-3 text-left transition-colors flex items-start gap-2.5 ${
                  active ? 'bg-indigo-50/90 border-l-3 border-l-indigo-600' : 'hover:bg-slate-50'
                }`}
              >
                <span className={`mt-1.5 h-2 w-2 shrink-0 rounded-full ${meta.dot}`} title={meta.label} />
                <div className="min-w-0 flex-1">
                  <div className={`text-xs sm:text-[13px] leading-snug line-clamp-2 ${active ? 'font-semibold text-indigo-950' : 'text-slate-700'}`}>
                    {idx + 1}. {q.title}
                  </div>
                  <div className="mt-1 text-[11px] text-slate-400">{q.categoryName}</div>
                </div>
              </button>
            );
          })
        )}
      </div>
    </div>
  );

  return (
    <div className="mx-auto max-w-7xl px-3 py-4 sm:px-6">
      <div className="mb-3 flex items-center justify-between lg:hidden">
        <button
          type="button"
          onClick={() => setMobileDrawerOpen(true)}
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-medium text-slate-700 shadow-sm"
        >
          <ListFilter className="h-4 w-4 text-indigo-600" />
          <span>题目列表 ({questions.length})</span>
        </button>
        {questions.length > 0 && (
          <span className="text-xs text-slate-500">
            第 {currentIndex + 1} / {questions.length} 题
          </span>
        )}
      </div>

      {mobileDrawerOpen && (
        <div className="fixed inset-0 z-40 flex lg:hidden">
          <div className="w-80 max-w-[85vw] h-full shadow-xl">{sidebarContent}</div>
          <div className="flex-1 bg-black/30" onClick={() => setMobileDrawerOpen(false)} />
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
        <aside className="hidden lg:block lg:col-span-4 xl:col-span-3 rounded-2xl border border-slate-200 overflow-hidden shadow-sm sticky top-18 h-[calc(100vh-6rem)]">
          {sidebarContent}
        </aside>

        <main className="lg:col-span-8 xl:col-span-9">
          {loadingDetail && !detail ? (
            <div className="rounded-2xl border border-slate-200 bg-white p-12 text-center text-sm text-slate-400">
              加载题目中...
            </div>
          ) : detail ? (
            <QuestionStage
              question={detail}
              savingMastery={savingMastery}
              onMasteryChange={handleMasteryChange}
              onAutoMastery={handleAutoMastery}
              headerActions={
                <div className="flex items-center gap-1.5">
                  <button
                    type="button"
                    onClick={() => goOffset(-1)}
                    className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-600 hover:bg-slate-50"
                  >
                    <ChevronLeft className="h-3.5 w-3.5" />
                    <span>上一题</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => goOffset(1)}
                    className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-600 hover:bg-slate-50"
                  >
                    <span>下一题</span>
                    <ChevronRight className="h-3.5 w-3.5" />
                  </button>
                </div>
              }
            />
          ) : (
            <div className="rounded-2xl border border-slate-200 bg-white p-12 text-center text-sm text-slate-500">
              暂无题目，请切换筛选条件或由管理员在「导入 PDF」中添加题库。
            </div>
          )}
        </main>
      </div>
    </div>
  );
}
