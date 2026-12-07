import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';

export function MarkdownAnswer({ content }: { content: string }) {
  return (
    <div className="markdown-body text-sm sm:text-[15px] text-slate-800 break-words">
      <ReactMarkdown remarkPlugins={[remarkGfm]}>{content}</ReactMarkdown>
    </div>
  );
}
