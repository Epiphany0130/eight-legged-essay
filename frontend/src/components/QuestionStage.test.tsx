import { render, screen, fireEvent } from '@testing-library/react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { QuestionStage } from './QuestionStage';
import type { QuestionDetail } from '../types';

vi.mock('../api/client', () => ({
  api: {
    listAttempts: vi.fn().mockResolvedValue([]),
    listTutorMessages: vi.fn().mockResolvedValue([]),
    evaluateAnswer: vi.fn(),
  },
}));

const sampleQuestion: QuestionDetail = {
  id: 101,
  categoryId: 1,
  categoryName: 'Java 并发',
  title: 'synchronized 和 ReentrantLock 有什么区别？',
  answerMarkdown: 'synchronized 是关键字，ReentrantLock 是 API 级别的锁。\n\n![配图](/eightleggedessay/uploads/images/d1/p1.png)',
  masteryStatus: 'UNPRACTICED',
  sortOrder: 1,
};

describe('QuestionStage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('hides reference answer by default and reveals it only after clicking 查看解析', () => {
    const onMasteryChange = vi.fn();
    render(<QuestionStage question={sampleQuestion} onMasteryChange={onMasteryChange} />);

    expect(screen.getByText(sampleQuestion.title)).toBeInTheDocument();
    expect(screen.queryByTestId('reference-answer-panel')).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /查看解析/ }));
    expect(screen.getByTestId('reference-answer-panel')).toBeInTheDocument();
    expect(screen.getByText(/synchronized 是关键字/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /收起解析/ }));
    expect(screen.queryByTestId('reference-answer-panel')).not.toBeInTheDocument();
  });

  it('triggers mastery tag updates and shows voice interview tip', () => {
    const onMasteryChange = vi.fn();
    render(<QuestionStage question={sampleQuestion} onMasteryChange={onMasteryChange} />);

    expect(screen.getByText(/语音识别转文字/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: '已掌握' }));
    expect(onMasteryChange).toHaveBeenCalledWith('MASTERED');
  });
});
