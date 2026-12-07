import { useEffect, useState } from 'react';
import { CheckCircle2, FileUp, Loader2, Trash2 } from 'lucide-react';
import { api } from '../api/client';
import type { ParsedQuestionItem, PdfDraftResponse } from '../types';
import { MarkdownAnswer } from '../components/MarkdownAnswer';

export function AdminImportPage() {
  const [uploading, setUploading] = useState(false);
  const [draft, setDraft] = useState<PdfDraftResponse | null>(null);
  const [items, setItems] = useState<ParsedQuestionItem[]>([]);
  const [overwrite, setOverwrite] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [resultMsg, setResultMsg] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [previewIdx, setPreviewIdx] = useState<number | null>(null);

  useEffect(() => {
    if (!draft || draft.status !== 'PARSING') return;
    const timer = window.setInterval(async () => {
      try {
        const latest = await api.adminGetDraft(draft.draftId);
        setDraft(latest);
        if (latest.status === 'READY') {
          setItems(latest.items);
        }
      } catch (e: any) {
        setError(e?.message || '查询解析状态失败');
      }
    }, 2000);
    return () => window.clearInterval(timer);
  }, [draft?.draftId, draft?.status]);

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setError(null);
    setResultMsg(null);
    setUploading(true);
    try {
      const res = await api.adminUploadPdf(file);
      setDraft(res);
      setItems([]);
    } catch (err: any) {
      setError(err?.message || '上传失败');
    } finally {
      setUploading(false);
    }
  };

  const updateItem = (idx: number, patch: Partial<ParsedQuestionItem>) => {
    setItems((prev) => prev.map((it, i) => (i === idx ? { ...it, ...patch } : it)));
  };

  const removeItem = (idx: number) => {
    setItems((prev) => prev.filter((_, i) => i !== idx));
  };

  const handleConfirm = async () => {
    if (!draft || items.length === 0) return;
    setConfirming(true);
    setError(null);
    try {
      const res = await api.adminConfirmDraft(draft.draftId, items, overwrite);
      setResultMsg(
        `入库完成：新增 ${res.insertedCount} 题，更新 ${res.updatedCount} 题，跳过 ${res.skippedCount} 题，清理孤儿图片 ${res.cleanedImagesCount} 张。`
      );
      setDraft(null);
      setItems([]);
    } catch (err: any) {
      setError(err?.message || '入库失败');
    } finally {
      setConfirming(false);
    }
  };

  const handleDiscard = async () => {
    if (!draft) return;
    await api.adminDiscardDraft(draft.draftId);
    setDraft(null);
    setItems([]);
    setResultMsg('已丢弃草稿并清理临时图片');
  };

  return (
    <div className="mx-auto max-w-5xl px-3 py-6 sm:px-6 space-y-5">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-4">
        <div>
          <h1 className="text-lg font-bold text-slate-900">管理员 · 上传 PDF 自动解析题库</h1>
          <p className="text-xs sm:text-sm text-slate-500 mt-1">
            支持 Typora 导出的面试题 PDF（最大 100MB），自动提取分类、题目、解析正文与内嵌配图，预览微调后一键入库。
          </p>
        </div>

        <label className="flex flex-col items-center justify-center rounded-2xl border-2 border-dashed border-slate-300 bg-slate-50 p-8 cursor-pointer hover:border-indigo-400 hover:bg-indigo-50/30 transition-colors">
          <FileUp className="h-8 w-8 text-indigo-500 mb-2" />
          <span className="text-sm font-medium text-slate-700">
            {uploading ? '正在上传 PDF...' : '点击选择本地 PDF 文件'}
          </span>
          <span className="text-xs text-slate-400 mt-1">支持图文提取，后台异步解析不卡顿</span>
          <input
            type="file"
            accept=".pdf,application/pdf"
            disabled={uploading || draft?.status === 'PARSING'}
            onChange={handleFileChange}
            className="hidden"
          />
        </label>

        {error && (
          <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
            {error}
          </div>
        )}

        {resultMsg && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800 flex items-center gap-2">
            <CheckCircle2 className="h-4 w-4 shrink-0" />
            <span>{resultMsg}</span>
          </div>
        )}
      </div>

      {draft?.status === 'PARSING' && (
        <div className="rounded-2xl border border-indigo-200 bg-indigo-50 p-6 flex items-center justify-center gap-3 text-indigo-800">
          <Loader2 className="h-5 w-5 animate-spin" />
          <span className="text-sm font-medium">
            正在后台解析《{draft.fileName}》并提取内嵌配图，大文件可能需要 10~40 秒，请稍候...
          </span>
        </div>
      )}

      {draft?.status === 'FAILED' && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 p-5 text-sm text-rose-700">
          解析失败：{draft.errorMessage || '未知错误'}
        </div>
      )}

      {draft?.status === 'READY' && (
        <div className="rounded-2xl border border-slate-200 bg-white p-5 sm:p-6 shadow-sm space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 pb-4">
            <div>
              <h2 className="text-base font-bold text-slate-900">
                解析预览：《{draft.fileName}》
              </h2>
              <p className="text-xs text-slate-500 mt-0.5">
                共识别 {items.length} 道题，提取配图 {draft.totalImages} 张（可直接编辑或删除误切条目）
              </p>
            </div>
            <div className="flex flex-wrap items-center gap-2.5">
              <label className="inline-flex items-center gap-1.5 text-xs text-slate-600">
                <input
                  type="checkbox"
                  checked={overwrite}
                  onChange={(e) => setOverwrite(e.target.checked)}
                />
                <span>同名题覆盖更新</span>
              </label>
              <button
                type="button"
                onClick={handleDiscard}
                className="rounded-xl border border-slate-300 px-3.5 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                丢弃草稿
              </button>
              <button
                type="button"
                disabled={confirming || items.length === 0}
                onClick={handleConfirm}
                className="rounded-xl bg-indigo-600 px-4 py-2 text-xs sm:text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
              >
                {confirming ? '正在入库...' : `确认入库 (${items.length} 题)`}
              </button>
            </div>
          </div>

          <div className="space-y-3 max-h-[65vh] overflow-y-auto pr-1">
            {items.map((item, idx) => (
              <div key={idx} className="rounded-xl border border-slate-200 p-3.5 space-y-2">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="text-xs font-semibold text-slate-400">#{idx + 1}</span>
                  <input
                    type="text"
                    value={item.categoryName}
                    onChange={(e) => updateItem(idx, { categoryName: e.target.value })}
                    className="rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-medium text-indigo-700 w-36"
                    placeholder="分类"
                  />
                  <input
                    type="text"
                    value={item.title}
                    onChange={(e) => updateItem(idx, { title: e.target.value })}
                    className="flex-1 min-w-[200px] rounded-lg border border-slate-200 px-2.5 py-1 text-xs sm:text-sm font-semibold text-slate-900"
                    placeholder="题目标题"
                  />
                  <button
                    type="button"
                    onClick={() => setPreviewIdx(previewIdx === idx ? null : idx)}
                    className="rounded-lg border border-slate-200 px-2 py-1 text-xs text-slate-600 hover:bg-slate-50"
                  >
                    {previewIdx === idx ? '编辑文本' : '预览图文'}
                  </button>
                  <button
                    type="button"
                    onClick={() => removeItem(idx)}
                    className="rounded-lg p-1.5 text-rose-500 hover:bg-rose-50"
                    title="删除此题"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>

                {previewIdx === idx ? (
                  <div className="rounded-lg bg-slate-50 p-3 border border-slate-200">
                    <MarkdownAnswer content={item.answerMarkdown} formatRaw />
                  </div>
                ) : (
                  <textarea
                    rows={3}
                    value={item.answerMarkdown}
                    onChange={(e) => updateItem(idx, { answerMarkdown: e.target.value })}
                    className="w-full rounded-lg border border-slate-200 bg-slate-50 p-2 text-xs font-mono text-slate-700 focus:bg-white focus:outline-none"
                  />
                )}
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
