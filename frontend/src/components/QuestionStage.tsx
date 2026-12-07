import { useEffect, useState } from 'react';
import { Eye, EyeOff, Mic, GraduationCap } from 'lucide-react';
import type { MasteryStatus, QuestionDetail } from '../types';
import { MasteryBar } from './MasteryBar';
import { MarkdownAnswer } from './MarkdownAnswer';
import { VoiceAnswerPanel } from './VoiceAnswerPanel';
import { AiTutorPanel } from './AiTutorPanel';

interface Props {
  question: QuestionDetail;
  savingMastery?: boolean;
  onMasteryChange: (status: MasteryStatus) => void;
  onAutoMastery?: (status: MasteryStatus) => void;
  headerActions?: React.ReactNode;
}

export function QuestionStage({ question, savingMastery, onMasteryChange, onAutoMastery, headerActions }: Props) {
  // Spoiler-free by default: hide answer until user clicks "查看解析"
  const [showAnswer, setShowAnswer] = useState(false);
  const [activeTab, setActiveTab] = useState<'mock' | 'tutor'>('mock');

  useEffect(() => {
    setShowAnswer(false);
  }, [question.id]);

  return (
    <div className="space-y-4">
      <div className="rounded-2xl border border-slate-200 bg-white p-5 sm:p-6 shadow-sm space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <span className="inline-flex items-center rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700">
            {question.categoryName}
          </span>
          {headerActions}
        </div>

        <h1 className="text-lg sm:text-2xl font-bold text-slate-900 leading-snug">
          {question.title}
        </h1>

        <div className="flex flex-wrap items-center justify-between gap-3 pt-2 border-t border-slate-100">
          <MasteryBar
            status={question.masteryStatus}
            saving={savingMastery}
            onChange={onMasteryChange}
          />

          <div className="flex items-center gap-2">
            <span className="text-[11px] text-emerald-700 bg-emerald-50 border border-emerald-200 rounded-full px-2.5 py-0.5">
              直接看解析 · 0 积分
            </span>
            <button
              type="button"
              onClick={() => setShowAnswer((v) => !v)}
              className={`inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-sm font-semibold transition-colors ${
                showAnswer
                  ? 'border border-slate-300 bg-slate-100 text-slate-700 hover:bg-slate-200'
                  : 'bg-emerald-600 text-white hover:bg-emerald-700 shadow-sm'
              }`}
            >
              {showAnswer ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              <span>{showAnswer ? '收起解析' : '查看解析'}</span>
            </button>
          </div>
        </div>

        {showAnswer && (
          <div
            data-testid="reference-answer-panel"
            className="mt-4 rounded-xl border border-slate-200 bg-slate-50/70 p-4 sm:p-6"
          >
            <div className="mb-3 flex items-center justify-between border-b border-slate-200 pb-2">
              <span className="text-xs font-bold uppercase tracking-wider text-indigo-700">
                参考解析
              </span>
              <span className="text-[11px] text-slate-400">已自动优化排版与重点高亮</span>
            </div>
            <MarkdownAnswer content={question.answerMarkdown} formatRaw />
          </div>
        )}
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-4 sm:p-6 shadow-sm">
        <div className="flex gap-2 border-b border-slate-200 pb-3 mb-4">
          <button
            type="button"
            onClick={() => setActiveTab('mock')}
            className={`inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-sm font-medium transition-colors ${
              activeTab === 'mock'
                ? 'bg-indigo-600 text-white'
                : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            <Mic className="h-4 w-4" />
            <span>模拟作答 · AI 点评</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('tutor')}
            className={`inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-sm font-medium transition-colors ${
              activeTab === 'tutor'
                ? 'bg-indigo-600 text-white'
                : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            <GraduationCap className="h-4 w-4" />
            <span>AI 对话引导教学</span>
          </button>
        </div>

        {activeTab === 'mock' ? (
          <VoiceAnswerPanel
            questionId={question.id}
            onAutoMastery={onAutoMastery ?? onMasteryChange}
          />
        ) : (
          <AiTutorPanel questionId={question.id} />
        )}
      </div>
    </div>
  );
}
