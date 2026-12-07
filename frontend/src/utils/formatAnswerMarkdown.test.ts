import { describe, it, expect } from 'vitest';
import { formatAnswerMarkdown } from './formatAnswerMarkdown';

describe('formatAnswerMarkdown', () => {
  it('merges wrapped PDF lines, bolds lead-in terms, and formats numbered lists and images', () => {
    const raw = [
      'HashMap 底层在 JDK 1.8 中采用数组加链表加红黑树',
      '的结构来存储键值对。',
      '1. 数组扩容：当元素数量超过阈值时扩容为原来的 2 倍。',
      '2. 树化条件：链表长度大于 8 且数组长度大于等于 64。',
      '![配图](/eightleggedessay/uploads/images/d1/p1.jpg)',
    ].join('\n');

    const md = formatAnswerMarkdown(raw);
    expect(md).toContain('HashMap 底层在 JDK 1.8 中采用数组加链表加红黑树的结构来存储键值对。');
    expect(md).toContain('1. **数组扩容**：当元素数量超过阈值时扩容为原来的 2 倍。');
    expect(md).toContain('2. **树化条件**：链表长度大于 8 且数组长度大于等于 64。');
    expect(md).toContain('![配图](/eightleggedessay/uploads/images/d1/p1.jpg)');
  });
});
