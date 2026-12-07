/**
 * Formats raw PDF-extracted or plain-text technical Q&A answers into clean,
 * scannable Markdown with proper paragraphs, lists, bold lead-in terms,
 * subheadings, and fenced code blocks.
 */
const CODE_LINE_RE =
  /^\s*(public|private|protected|class|interface|enum|import|package|return|if\s*\(|else\b|for\s*\(|while\s*\(|try\s*\{|catch\s*\(|finally\s*\{|switch\s*\(|new\s+\w+|@\w+|\/\/|\/\*|\*\/|\{|\}|SELECT\b|INSERT\b|UPDATE\b|DELETE\b|CREATE\b|ALTER\b|DROP\b|EXPLAIN\b|SHOW\b|BEGIN\b|COMMIT\b|ROLLBACK\b|SET\s+\w+|GET\s+\w+|HSET\b|ZADD\b|LPUSH\b)/i;

const BULLET_RE = /^\s*[•·▪◦●○◆◇▶➤\-*]\s+(.+)$/;
const NUMBERED_RE = /^\s*(?:(\d+)[.、)）]|[(（](\d+)[)）])\s*(.+)$/;
const CN_SECTION_RE = /^\s*[一二三四五六七八九十]+[、.．]\s*(.+)$/;
const LEAD_COLON_RE = /^([^：:。\n]{2,18})[：:]\s*(.+)$/;
const SENTENCE_END_RE = /[。！？!?：:；;.”"’'）)\]]$/;

export function formatAnswerMarkdown(raw: string): string {
  if (!raw || !raw.trim()) return '';

  // If the answer already contains intentional Markdown structure (headings or fenced code blocks),
  // preserve it while still normalizing excessive blank lines.
  const hasRichMarkdown = /(^|\n)#{1,4}\s+|```/.test(raw);
  if (hasRichMarkdown) {
    return raw.replace(/\n{3,}/g, '\n\n').trim();
  }

  const rawLines = raw.replace(/\r\n/g, '\n').split('\n');
  const blocks: string[] = [];
  let paragraphBuf = '';
  let codeBuf: string[] = [];

  const flushCode = () => {
    if (codeBuf.length > 0) {
      blocks.push('```\n' + codeBuf.join('\n') + '\n```');
      codeBuf = [];
    }
  };

  const flushParagraph = () => {
    if (!paragraphBuf.trim()) {
      paragraphBuf = '';
      return;
    }
    const text = paragraphBuf.trim();
    paragraphBuf = '';
    blocks.push(highlightLeadTerm(text));
  };

  for (let i = 0; i < rawLines.length; i++) {
    const line = rawLines[i].trim();

    if (!line) {
      flushCode();
      flushParagraph();
      continue;
    }

    // Embedded image markdown line
    if (/^!\[[^\]]*]\([^)]+\)$/.test(line)) {
      flushCode();
      flushParagraph();
      blocks.push(line);
      continue;
    }

    // Code block detection
    if (CODE_LINE_RE.test(line) || (codeBuf.length > 0 && /[;{}()=<>]/.test(line) && !/[\u4e00-\u9fa5]{6,}/.test(line))) {
      flushParagraph();
      codeBuf.push(rawLines[i].replace(/\s+$/, ''));
      continue;
    } else {
      flushCode();
    }

    // Chinese major section headings like "一、核心原理"
    const cnSec = line.match(CN_SECTION_RE);
    if (cnSec && line.length <= 36) {
      flushParagraph();
      blocks.push(`### ${line}`);
      continue;
    }

    // Bullet list item
    const bullet = line.match(BULLET_RE);
    if (bullet) {
      flushParagraph();
      blocks.push(`- ${highlightLeadTerm(bullet[1].trim())}`);
      continue;
    }

    // Numbered list item
    const numbered = line.match(NUMBERED_RE);
    if (numbered) {
      flushParagraph();
      const num = numbered[1] || numbered[2];
      const body = numbered[3].trim();
      blocks.push(`${num}. ${highlightLeadTerm(body)}`);
      continue;
    }

    // Short standalone subheading (e.g., "底层实现", "优缺点对比", "总结")
    const nextLine = i + 1 < rawLines.length ? rawLines[i + 1].trim() : '';
    const isShortHeading =
      line.length >= 2 &&
      line.length <= 24 &&
      !SENTENCE_END_RE.test(line) &&
      !line.includes('，') &&
      !line.includes(',') &&
      !paragraphBuf &&
      nextLine.length > 0;
    if (isShortHeading && (line.endsWith('原理') || line.endsWith('区别') || line.endsWith('特点') || line.endsWith('对比') || line.endsWith('总结') || line.endsWith('场景') || line.endsWith('流程') || line.endsWith('优点') || line.endsWith('缺点') || line.endsWith('机制') || line.endsWith('方式'))) {
      blocks.push(`### ${line}`);
      continue;
    }

    // Paragraph merging for PDF mid-sentence line wraps
    if (!paragraphBuf) {
      paragraphBuf = line;
    } else if (SENTENCE_END_RE.test(paragraphBuf) || LEAD_COLON_RE.test(line)) {
      flushParagraph();
      paragraphBuf = line;
    } else {
      // Join smoothly: add space only between ASCII word chars
      const needSpace = /[A-Za-z0-9]$/.test(paragraphBuf) && /^[A-Za-z0-9]/.test(line);
      paragraphBuf += (needSpace ? ' ' : '') + line;
    }
  }

  flushCode();
  flushParagraph();

  // Group adjacent list items with single newline, separate different blocks with blank line
  const out: string[] = [];
  for (let i = 0; i < blocks.length; i++) {
    const cur = blocks[i];
    const prev = i > 0 ? blocks[i - 1] : '';
    const curIsList = /^(- |\d+\. )/.test(cur);
    const prevIsList = /^(- |\d+\. )/.test(prev);
    if (i > 0) {
      out.push(curIsList && prevIsList ? '\n' : '\n\n');
    }
    out.push(cur);
  }
  return out.join('');
}

function highlightLeadTerm(text: string): string {
  if (text.startsWith('**')) return text;
  const m = text.match(LEAD_COLON_RE);
  if (!m) return text;
  const lead = m[1].trim();
  const rest = m[2].trim();
  // Avoid bolding URLs like http://
  if (/^https?$/i.test(lead)) return text;
  return `**${lead}**：${rest}`;
}
