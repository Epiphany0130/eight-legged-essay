import { useEffect, useRef, useState } from 'react';
import { MessageSquare, RotateCcw, Send } from 'lucide-react';
import { api } from '../api/client';
import { useAuth } from '../context/AuthContext';
import type { TutorMessage } from '../types';
import { MarkdownAnswer } from './MarkdownAnswer';

export function AiTutorPanel({ questionId }: { questionId: number }) {
  const { quota, refreshQuota } = useAuth();
  const [messages, setMessages] = useState<TutorMessage[]>([]);
  const [input, setInput] = useState('');
  const [streaming, setStreaming] = useState(false);
  const [streamingText, setStreamingText] = useState('');
  const [error, setError] = useState<string | null>(null);
  const bottomRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    setMessages([]);
    setStreamingText('');
    setError(null);
    api
      .listTutorMessages(questionId)
      .then((list) => setMessages(list))
      .catch(() => setMessages([]));
  }, [questionId]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, streamingText]);

  const sendMessage = async (text: string) => {
    if (streaming) return;
    setError(null);
    setStreaming(true);
    setStreamingText('');

    const trimmed = text.trim();
    if (trimmed) {
      setMessages((prev) => [
        ...prev,
        { id: Date.now(), role: 'USER', content: trimmed, createdAt: new Date().toISOString() },
      ]);
      setInput('');
    }

    let acc = '';
    await api.streamTutorChat(
      questionId,
      trimmed,
      (delta) => {
        acc += delta;
        setStreamingText(acc);
      },
      () => {
        if (acc.trim()) {
          setMessages((prev) => [
            ...prev,
            { id: Date.now() + 1, role: 'ASSISTANT', content: acc.trim(), createdAt: new Date().toISOString() },
          ]);
        }
        setStreamingText('');
        setStreaming(false);
        refreshQuota();
      },
      (errMsg) => {
        setError(errMsg);
        setStreamingText('');
        setStreaming(false);
      }
    );
  };

  const handleReset = async () => {
    await api.resetTutor(questionId);
    setMessages([]);
    setStreamingText('');
    setError(null);
  };

  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-xs text-slate-500">
          AI 导师多轮引导教学（每轮回复消耗 <strong>1 积分</strong>
          {quota ? `，今日剩余 ${quota.remainingToday}/${quota.dailyLimit}` : ''}；直接看解析不消耗积分）。
        </p>
        {messages.length > 0 && (
          <button
            type="button"
            disabled={streaming}
            onClick={handleReset}
            className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1 text-xs text-slate-600 hover:bg-slate-50"
          >
            <RotateCcw className="h-3.5 w-3.5" />
            <span>重开对话</span>
          </button>
        )}
      </div>

      <div className="min-h-[240px] max-h-[420px] overflow-y-auto rounded-xl border border-slate-200 bg-slate-50 p-3.5 space-y-3">
        {messages.length === 0 && !streaming && (
          <div className="flex flex-col items-center justify-center py-10 text-center space-y-3">
            <MessageSquare className="h-8 w-8 text-indigo-400" />
            <p className="text-sm text-slate-600">点击下方按钮，让 AI 导师从零一步步引导你掌握这道题</p>
            <button
              type="button"
              onClick={() => sendMessage('')}
              className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700"
            >
              开始 AI 引导教学
            </button>
          </div>
        )}

        {messages.map((m) => (
          <div key={m.id} className={`flex ${m.role === 'USER' ? 'justify-end' : 'justify-start'}`}>
            <div
              className={`max-w-[85%] rounded-2xl px-3.5 py-2.5 text-sm ${
                m.role === 'USER'
                  ? 'bg-indigo-600 text-white'
                  : 'bg-white border border-slate-200 text-slate-800'
              }`}
            >
              {m.role === 'ASSISTANT' ? <MarkdownAnswer content={m.content} /> : m.content}
            </div>
          </div>
        ))}

        {streaming && (
          <div className="flex justify-start">
            <div className="max-w-[85%] rounded-2xl bg-white border border-slate-200 px-3.5 py-2.5 text-sm text-slate-800">
              {streamingText ? <MarkdownAnswer content={streamingText} /> : <span className="text-slate-400">正在思考...</span>}
            </div>
          </div>
        )}
        <div ref={bottomRef} />
      </div>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700">
          {error}
        </div>
      )}

      <form
        onSubmit={(e) => {
          e.preventDefault();
          if (input.trim()) sendMessage(input);
        }}
        className="flex gap-2"
      >
        <input
          type="text"
          value={input}
          onChange={(e) => setInput(e.target.value)}
          placeholder="回复 AI 导师的问题，或者说出你不理解的地方..."
          className="flex-1 rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-100"
        />
        <button
          type="submit"
          disabled={streaming || !input.trim()}
          className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-50"
        >
          <Send className="h-4 w-4" />
          <span>发送</span>
        </button>
      </form>
    </div>
  );
}
