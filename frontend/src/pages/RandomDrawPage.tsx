import { useEffect, useState } from 'react';
import { Shuffle } from 'lucide-react';
import { api } from '../api/client';
import type { CategoryStats, MasteryStatus, QuestionDetail } from '../types';
import { QuestionStage } from '../components/QuestionStage';

export function RandomDrawPage() {
  const [categories, setCategories] = useState<CategoryStats[]>([]);
  const [selectedCat, setSelectedCat] = useState<number | null>(null);
  const [masteryScope, setMasteryScope] = useState<string>('ALL');
  const [question, setQuestion] = useState<QuestionDetail | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [savingMastery, setSavingMastery] = useState(false);

  useEffect(() => {
    api.listCategories().then(setCategories).catch(() => {});
  }, []);

  const drawRandom = async () => {
    setLoading(true);
    setError(null);
    try {
      const next = await api.drawNext({
        categoryId: selectedCat,
        masteryStatus: masteryScope,
        mode: 'RANDOM',
        currentQuestionId: question?.id ?? null,
      });
      setQuestion(next);
    } catch (e: any) {
      setError(e?.message || '当前范围内没有可抽取的题目');
      setQuestion(null);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    drawRandom();
  }, []);

  const handleMasteryChange = async (status: MasteryStatus) => {
    if (!question) return;
    setSavingMastery(true);
    try {
      const updated = await api.updateMastery(question.id, status);
      setQuestion(updated);
    } finally {
      setSavingMastery(false);
    }
  };

  return (
    <div className="mx-auto max-w-4xl px-3 py-5 sm:px-6 space-y-5">
      <div className="rounded-2xl border border-slate-200 bg-white p-4 sm:p-5 shadow-sm flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap items-center gap-2.5 flex-1">
          <select
            value={selectedCat ?? ''}
            onChange={(e) => setSelectedCat(e.target.value ? Number(e.target.value) : null)}
            className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-xs sm:text-sm text-slate-700 focus:border-indigo-500 focus:outline-none"
          >
            <option value="">全部分类</option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name} ({c.totalCount})
              </option>
            ))}
          </select>

          <select
            value={masteryScope}
            onChange={(e) => setMasteryScope(e.target.value)}
            className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-xs sm:text-sm text-slate-700 focus:border-indigo-500 focus:outline-none"
          >
            <option value="ALL">全部掌握度</option>
            <option value="UNKNOWN,VAGUE">专攻薄弱（不会 + 模糊）</option>
            <option value="UNPRACTICED">仅抽未刷题</option>
            <option value="UNKNOWN">仅抽不会的题</option>
            <option value="VAGUE">仅抽模糊的题</option>
          </select>
        </div>

        <button
          type="button"
          disabled={loading}
          onClick={drawRandom}
          className="inline-flex items-center justify-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 shadow-sm disabled:opacity-50 w-full sm:w-auto"
        >
          <Shuffle className="h-4 w-4" />
          <span>{loading ? '抽题中...' : question ? '随机换一题' : '随机抽一题'}</span>
        </button>
      </div>

      {error && (
        <div className="rounded-2xl border border-amber-200 bg-amber-50 p-6 text-center text-sm text-amber-800">
          {error}
        </div>
      )}

      {question && (
        <QuestionStage
          question={question}
          savingMastery={savingMastery}
          onMasteryChange={handleMasteryChange}
          onAutoMastery={(status) => setQuestion((prev) => (prev ? { ...prev, masteryStatus: status } : prev))}
        />
      )}
    </div>
  );
}
