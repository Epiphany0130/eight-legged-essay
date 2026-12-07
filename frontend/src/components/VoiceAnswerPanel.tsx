import { useEffect, useRef, useState } from 'react';
import { Mic, MicOff, Send, Sparkles, History } from 'lucide-react';
import { api } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { MASTERY_META, type AttemptResponse, type MasteryStatus } from '../types';

interface SpeechRecognitionLike {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  onresult: ((ev: any) => void) | null;
  onerror: ((ev: any) => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
}

function getSpeechRecognitionCtor(): (new () => SpeechRecognitionLike) | null {
  const w = window as any;
  return w.SpeechRecognition || w.webkitSpeechRecognition || null;
}

interface Props {
  questionId: number;
  onAutoMastery?: (status: MasteryStatus) => void;
}

export function VoiceAnswerPanel({ questionId, onAutoMastery }: Props) {
  const { quota, refreshQuota } = useAuth();
  const [answer, setAnswer] = useState('');
  const [interim, setInterim] = useState('');
  const [usedVoice, setUsedVoice] = useState(false);
  const [listening, setListening] = useState(false);
  const [speechSupported] = useState(() => Boolean(getSpeechRecognitionCtor()));
  const [speechError, setSpeechError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [latest, setLatest] = useState<AttemptResponse | null>(null);
  const [attempts, setAttempts] = useState<AttemptResponse[]>([]);
  const [showHistory, setShowHistory] = useState(false);

  const recognitionRef = useRef<SpeechRecognitionLike | null>(null);

  useEffect(() => {
    setAnswer('');
    setInterim('');
    setUsedVoice(false);
    setLatest(null);
    setError(null);
    setSpeechError(null);
    setShowHistory(false);
    stopListening();
    api
      .listAttempts(questionId)
      .then((list) => {
        setAttempts(list);
        if (list.length > 0) {
          setLatest(list[0]);
        }
      })
      .catch(() => setAttempts([]));
    return () => stopListening();
  }, [questionId]);

  const stopListening = () => {
    if (recognitionRef.current) {
      try {
        recognitionRef.current.stop();
      } catch {
        // ignore
      }
      recognitionRef.current = null;
    }
    setListening(false);
    setInterim('');
  };

  const toggleListening = () => {
    if (listening) {
      stopListening();
      return;
    }
    const Ctor = getSpeechRecognitionCtor();
    if (!Ctor) {
      setSpeechError('当前浏览器不支持原生语音识别，请直接打字作答（建议使用新版 Chrome / Edge）。');
      return;
    }
    setSpeechError(null);
    const rec = new Ctor();
    rec.lang = 'zh-CN';
    rec.continuous = true;
    rec.interimResults = true;
    rec.onresult = (event: any) => {
      let finalChunk = '';
      let interimChunk = '';
      for (let i = event.resultIndex; i < event.results.length; i++) {
        const transcript = event.results[i][0]?.transcript || '';
        if (event.results[i].isFinal) {
          finalChunk += transcript;
        } else {
          interimChunk += transcript;
        }
      }
      if (finalChunk) {
        setAnswer((prev) => (prev ? `${prev}${finalChunk}` : finalChunk));
        setUsedVoice(true);
      }
      setInterim(interimChunk);
    };
    rec.onerror = (e: any) => {
      const code = e?.error || 'unknown';
      if (code === 'not-allowed') {
        setSpeechError('未获得麦克风权限，请允许浏览器访问麦克风，或直接打字回答。');
      } else {
        setSpeechError(`语音识别中断 (${code})，可继续重试或直接打字补充。`);
      }
      setListening(false);
    };
    rec.onend = () => {
      setListening(false);
      setInterim('');
    };
    recognitionRef.current = rec;
    try {
      rec.start();
      setListening(true);
    } catch {
      setSpeechError('启动语音识别失败，请直接打字作答。');
      setListening(false);
    }
  };

  const handleSubmit = async () => {
    const text = `${answer}${interim}`.trim();
    if (!text) {
      setError('请先口述或输入你的回答再提交分析');
      return;
    }
    stopListening();
    setSubmitting(true);
    setError(null);
    try {
      const res = await api.evaluateAnswer(questionId, text, usedVoice ? 'VOICE' : 'TEXT');
      setLatest(res);
      setAttempts((prev) => [res, ...prev]);
      if (res.updatedMasteryStatus && onAutoMastery) {
        onAutoMastery(res.updatedMasteryStatus);
      }
      refreshQuota();
    } catch (e: any) {
      setError(e?.message || 'AI 点评失败，但你仍可直接点击「查看解析」核对答案');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-4">
      <div className="rounded-xl border border-indigo-100 bg-indigo-50/70 px-3.5 py-2.5 text-xs sm:text-sm text-indigo-800 space-y-1">
        <div>
          建议优先使用<strong>语音识别转文字</strong>口述回答，更能模拟真实面试开口表达的感觉；不方便开口时也可以直接打字。
        </div>
        <div className="text-xs text-indigo-700/90">
          积分说明：每次提交 AI 分析消耗 <strong>1 积分</strong>
          {quota ? `（今日剩余 ${quota.remainingToday}/${quota.dailyLimit} 积分）` : ''}；
          <strong>直接点击上方「查看解析」学习不会消耗任何积分</strong>。
        </div>
      </div>

      <div className="flex flex-col sm:flex-row gap-2.5">
        <button
          type="button"
          onClick={toggleListening}
          className={`flex items-center justify-center gap-2 rounded-xl px-4 py-3 text-sm font-semibold transition-all sm:w-auto w-full ${
            listening
              ? 'bg-rose-600 text-white shadow-md animate-pulse'
              : 'bg-indigo-600 text-white hover:bg-indigo-700 shadow-sm'
          }`}
        >
          {listening ? <MicOff className="h-4 w-4" /> : <Mic className="h-4 w-4" />}
          <span>{listening ? '停止语音录入' : '开始语音回答'}</span>
        </button>

        {!speechSupported && (
          <p className="text-xs text-amber-700 self-center">
            当前浏览器暂不支持语音识别，可直接在下方文本框打字作答。
          </p>
        )}
      </div>

      {speechError && (
        <div className="rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-800">
          {speechError}
        </div>
      )}

      <div>
        <textarea
          rows={5}
          value={interim ? `${answer}${interim}` : answer}
          onChange={(e) => {
            setInterim('');
            setAnswer(e.target.value);
          }}
          placeholder="点击上方「开始语音回答」边说边转文字，或直接在这里输入你的面试回答..."
          className="w-full rounded-xl border border-slate-300 bg-white p-3.5 text-sm leading-relaxed text-slate-800 focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-100"
        />
        <div className="mt-2.5 flex flex-wrap items-center justify-between gap-2">
          <button
            type="button"
            onClick={() => setShowHistory((v) => !v)}
            className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-600 hover:text-indigo-600"
          >
            <History className="h-3.5 w-3.5" />
            <span>历史作答记录 ({attempts.length})</span>
          </button>

          <button
            type="button"
            disabled={submitting}
            onClick={handleSubmit}
            className="inline-flex items-center gap-1.5 rounded-xl bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
          >
            <Send className="h-4 w-4" />
            <span>{submitting ? 'AI 正在分析回答...' : '提交给 AI 分析（-1 积分）'}</span>
          </button>
        </div>
      </div>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-sm text-rose-700">
          {error}
        </div>
      )}

      {latest && <EvaluationCard attempt={latest} showAnswer />}

      {showHistory && attempts.length > 1 && (
        <div className="space-y-3 border-t border-slate-200 pt-4">
          <h4 className="text-xs font-semibold uppercase tracking-wider text-slate-500">更早的作答记录</h4>
          {attempts.slice(1).map((a) => (
            <EvaluationCard key={a.id} attempt={a} showAnswer />
          ))}
        </div>
      )}
    </div>
  );
}

function EvaluationCard({ attempt, showAnswer }: { attempt: AttemptResponse; showAnswer?: boolean }) {
  const { feedback } = attempt;
  const masteryMeta = attempt.updatedMasteryStatus ? MASTERY_META[attempt.updatedMasteryStatus] : null;
  return (
    <div className="rounded-xl border border-slate-200 bg-slate-50 p-4 space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap items-center gap-2">
          <Sparkles className="h-4 w-4 text-indigo-600" />
          <span className="font-semibold text-slate-900 text-sm">AI 面试官点评</span>
          <span className="rounded-full bg-indigo-100 px-2.5 py-0.5 text-xs font-bold text-indigo-700">
            {attempt.score} 分
          </span>
          {masteryMeta && (
            <span className={`rounded-full border px-2.5 py-0.5 text-xs font-medium ${masteryMeta.badge}`}>
              自动标记：{masteryMeta.label}
            </span>
          )}
          <span className="text-xs text-slate-400">
            {attempt.inputMode === 'VOICE' ? '语音作答' : '文字作答'}
          </span>
        </div>
      </div>

      {showAnswer && (
        <p className="rounded-lg bg-white p-2.5 text-xs text-slate-600 border border-slate-200">
          你的回答：{attempt.userAnswer}
        </p>
      )}

      {feedback.correctedAnswer && (
        <div className="rounded-lg border border-sky-200 bg-sky-50 px-3 py-2 text-xs text-sky-900">
          <span className="font-semibold">AI 语音智能纠错理解：</span>
          {feedback.correctedAnswer}
        </div>
      )}

      <p className="text-sm text-slate-800 leading-relaxed">{feedback.summary}</p>

      <div className="grid gap-3 sm:grid-cols-3 text-xs">
        {feedback.coveredPoints.length > 0 && (
          <div className="rounded-lg bg-emerald-50 border border-emerald-200 p-3">
            <div className="font-semibold text-emerald-800 mb-1">已答对要点</div>
            <ul className="list-disc pl-4 space-y-1 text-emerald-900">
              {feedback.coveredPoints.map((p, i) => (
                <li key={i}>{p}</li>
              ))}
            </ul>
          </div>
        )}
        {feedback.missingPoints.length > 0 && (
          <div className="rounded-lg bg-rose-50 border border-rose-200 p-3">
            <div className="font-semibold text-rose-800 mb-1">遗漏 / 需纠正</div>
            <ul className="list-disc pl-4 space-y-1 text-rose-900">
              {feedback.missingPoints.map((p, i) => (
                <li key={i}>{p}</li>
              ))}
            </ul>
          </div>
        )}
        {feedback.suggestions.length > 0 && (
          <div className="rounded-lg bg-indigo-50 border border-indigo-200 p-3">
            <div className="font-semibold text-indigo-800 mb-1">表达调整建议</div>
            <ul className="list-disc pl-4 space-y-1 text-indigo-900">
              {feedback.suggestions.map((p, i) => (
                <li key={i}>{p}</li>
              ))}
            </ul>
          </div>
        )}
      </div>
    </div>
  );
}
