export type MasteryStatus = 'UNPRACTICED' | 'UNKNOWN' | 'VAGUE' | 'MASTERED';

export interface AiQuotaStatus {
  dailyLimit: number;
  usedToday: number;
  bonusCredits: number;
  remainingToday: number;
  costPerEvaluation: number;
  costPerTutorMessage: number;
  globalDailyLimit: number;
  globalRemainingToday: number;
}

export interface AdminUserView {
  id: number;
  username: string;
  role: 'USER' | 'ADMIN';
  enabled: boolean;
  dailyLimit: number;
  usedToday: number;
  bonusCredits: number;
  remainingToday: number;
  createdAt: string;
}

export interface UserInfo {
  id: number;
  username: string;
  role: 'USER' | 'ADMIN';
}

export interface CategoryStats {
  id: number;
  name: string;
  sortOrder: number;
  totalCount: number;
  masteredCount: number;
  vagueCount: number;
  unknownCount: number;
  unpracticedCount: number;
}

export interface QuestionSummary {
  id: number;
  categoryId: number;
  categoryName: string;
  title: string;
  masteryStatus: MasteryStatus;
  sortOrder: number;
}

export interface QuestionDetail {
  id: number;
  categoryId: number;
  categoryName: string;
  title: string;
  answerMarkdown: string;
  sourceFile?: string;
  masteryStatus: MasteryStatus;
  sortOrder: number;
}

export interface EvaluationFeedback {
  score: number;
  summary: string;
  correctedAnswer?: string;
  suggestedMastery?: MasteryStatus;
  coveredPoints: string[];
  missingPoints: string[];
  suggestions: string[];
}

export interface AttemptResponse {
  id: number;
  questionId: number;
  userAnswer: string;
  inputMode: 'VOICE' | 'TEXT';
  score: number;
  updatedMasteryStatus?: MasteryStatus;
  feedback: EvaluationFeedback;
  createdAt: string;
}

export interface TutorMessage {
  id: number;
  role: 'USER' | 'ASSISTANT';
  content: string;
  createdAt: string;
}

export interface ParsedQuestionItem {
  categoryName: string;
  title: string;
  answerMarkdown: string;
}

export interface PdfDraftResponse {
  draftId: string;
  fileName: string;
  status: 'PARSING' | 'READY' | 'FAILED' | 'CONFIRMED' | 'DISCARDED';
  errorMessage?: string;
  items: ParsedQuestionItem[];
  totalQuestions: number;
  totalImages: number;
}

export const MASTERY_META: Record<
  MasteryStatus,
  { label: string; badge: string; dot: string; activeBtn: string }
> = {
  UNPRACTICED: {
    label: '未刷',
    badge: 'bg-slate-100 text-slate-600 border-slate-200',
    dot: 'bg-slate-300',
    activeBtn: 'bg-slate-700 text-white border-slate-700',
  },
  UNKNOWN: {
    label: '不会',
    badge: 'bg-rose-50 text-rose-700 border-rose-200',
    dot: 'bg-rose-500',
    activeBtn: 'bg-rose-600 text-white border-rose-600',
  },
  VAGUE: {
    label: '模糊',
    badge: 'bg-amber-50 text-amber-700 border-amber-200',
    dot: 'bg-amber-500',
    activeBtn: 'bg-amber-500 text-white border-amber-500',
  },
  MASTERED: {
    label: '已掌握',
    badge: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    dot: 'bg-emerald-500',
    activeBtn: 'bg-emerald-600 text-white border-emerald-600',
  },
};
