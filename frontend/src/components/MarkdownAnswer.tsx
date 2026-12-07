import { useMemo } from 'react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import { formatAnswerMarkdown } from '../utils/formatAnswerMarkdown';

export function MarkdownAnswer({ content, formatRaw = false }: { content: string; formatRaw?: boolean }) {
  const rendered = useMemo(
    () => (formatRaw ? formatAnswerMarkdown(content) : content),
    [content, formatRaw]
  );

  return (
    <div className="markdown-body text-sm sm:text-[15px] text-slate-800 break-words">
      <ReactMarkdown remarkPlugins={[remarkGfm]}>{rendered}</ReactMarkdown>
    </div>
  );
}
