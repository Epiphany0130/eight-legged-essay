import type {
  AdminUserView,
  AiQuotaStatus,
  AttemptResponse,
  CategoryStats,
  MasteryStatus,
  ParsedQuestionItem,
  PdfDraftResponse,
  QuestionDetail,
  QuestionSummary,
  TutorMessage,
  UserInfo,
} from '../types';

const API_BASE = '/eightleggedessay/api';
const TOKEN_KEY = 'bagu_jwt_token';

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token: string | null) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_KEY);
  }
}

interface ApiEnvelope<T> {
  code: number;
  message: string;
  data: T;
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const token = getToken();
  const headers = new Headers(init.headers);
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  if (!(init.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const res = await fetch(`${API_BASE}${path}`, { ...init, headers });
  const text = await res.text();
  let json: ApiEnvelope<T> | null = null;
  try {
    json = text ? JSON.parse(text) : null;
  } catch {
    json = null;
  }

  if (!res.ok || (json && json.code !== 0)) {
    if (res.status === 401) {
      setToken(null);
    }
    throw new Error(json?.message || `请求失败 (${res.status})`);
  }
  return json ? json.data : (undefined as T);
}

export const api = {
  register(username: string, password: string, inviteCode: string) {
    return request<{ token: string; user: UserInfo }>('/auth/register', {
      method: 'POST',
      body: JSON.stringify({ username, password, inviteCode }),
    });
  },
  login(username: string, password: string) {
    return request<{ token: string; user: UserInfo }>('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ username, password }),
    });
  },
  me() {
    return request<UserInfo>('/auth/me');
  },
  getAiQuota() {
    return request<AiQuotaStatus>('/ai/quota');
  },
  listCategories() {
    return request<CategoryStats[]>('/categories');
  },
  listQuestions(params: { categoryId?: number | null; masteryStatus?: string; keyword?: string }) {
    const qs = new URLSearchParams();
    if (params.categoryId) qs.set('categoryId', String(params.categoryId));
    if (params.masteryStatus && params.masteryStatus !== 'ALL') qs.set('masteryStatus', params.masteryStatus);
    if (params.keyword?.trim()) qs.set('keyword', params.keyword.trim());
    const q = qs.toString();
    return request<{ items: QuestionSummary[]; total: number }>(`/questions${q ? `?${q}` : ''}`);
  },
  drawNext(params: {
    categoryId?: number | null;
    masteryStatus?: string;
    mode: 'SEQUENTIAL' | 'RANDOM';
    currentQuestionId?: number | null;
  }) {
    const qs = new URLSearchParams({ mode: params.mode });
    if (params.categoryId) qs.set('categoryId', String(params.categoryId));
    if (params.masteryStatus && params.masteryStatus !== 'ALL') qs.set('masteryStatus', params.masteryStatus);
    if (params.currentQuestionId) qs.set('currentQuestionId', String(params.currentQuestionId));
    return request<QuestionDetail>(`/questions/next?${qs.toString()}`);
  },
  getQuestion(id: number) {
    return request<QuestionDetail>(`/questions/${id}`);
  },
  updateMastery(id: number, masteryStatus: MasteryStatus) {
    return request<QuestionDetail>(`/questions/${id}/mastery`, {
      method: 'PUT',
      body: JSON.stringify({ masteryStatus }),
    });
  },
  evaluateAnswer(id: number, answer: string, inputMode: 'VOICE' | 'TEXT') {
    return request<AttemptResponse>(`/questions/${id}/evaluate`, {
      method: 'POST',
      body: JSON.stringify({ answer, inputMode }),
    });
  },
  listAttempts(id: number) {
    return request<AttemptResponse[]>(`/questions/${id}/attempts`);
  },
  listTutorMessages(id: number) {
    return request<TutorMessage[]>(`/questions/${id}/tutor/messages`);
  },
  resetTutor(id: number) {
    return request<void>(`/questions/${id}/tutor/messages`, { method: 'DELETE' });
  },
  async streamTutorChat(
    id: number,
    message: string,
    onDelta: (delta: string) => void,
    onDone: () => void,
    onError: (msg: string) => void
  ) {
    const token = getToken();
    const res = await fetch(`${API_BASE}/questions/${id}/tutor/chat`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: JSON.stringify({ message }),
    });

    if (!res.ok) {
      let errMsg = `AI 引导暂不可用 (${res.status})`;
      try {
        const j = await res.json();
        if (j?.message) errMsg = j.message;
      } catch {
        // ignore
      }
      onError(errMsg);
      return;
    }

    const reader = res.body?.getReader();
    if (!reader) {
      onError('浏览器不支持流式读取');
      return;
    }
    const decoder = new TextDecoder('utf-8');
    let buffer = '';
    let currentEvent = '';

    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      const lines = buffer.split(/\r?\n/);
      buffer = lines.pop() ?? '';
      for (const line of lines) {
        if (line.startsWith('event:')) {
          currentEvent = line.slice(6).trim();
        } else if (line.startsWith('data:')) {
          const raw = line.slice(5).trim();
          if (!raw) continue;
          try {
            const payload = JSON.parse(raw);
            if (currentEvent === 'delta' && payload.content) {
              onDelta(payload.content);
            } else if (currentEvent === 'error') {
              onError(payload.message || '对话中断');
            }
          } catch {
            // ignore non-json
          }
        }
      }
    }
    onDone();
  },

  // Admin APIs
  adminUploadPdf(file: File) {
    const form = new FormData();
    form.append('file', file);
    return request<PdfDraftResponse>('/admin/pdfs/parse', {
      method: 'POST',
      body: form,
    });
  },
  adminGetDraft(draftId: string) {
    return request<PdfDraftResponse>(`/admin/pdfs/${draftId}`);
  },
  adminConfirmDraft(draftId: string, items: ParsedQuestionItem[], overwriteDuplicates: boolean) {
    return request<{ insertedCount: number; updatedCount: number; skippedCount: number; cleanedImagesCount: number }>(
      `/admin/pdfs/${draftId}/confirm`,
      {
        method: 'POST',
        body: JSON.stringify({ items, overwriteDuplicates }),
      }
    );
  },
  adminDiscardDraft(draftId: string) {
    return request<void>(`/admin/pdfs/${draftId}`, { method: 'DELETE' });
  },
  adminCreateCategory(name: string, sortOrder = 0) {
    return request<{ id: number; name: string }>('/admin/categories', {
      method: 'POST',
      body: JSON.stringify({ name, sortOrder }),
    });
  },
  adminCreateQuestion(payload: { categoryId: number; title: string; answerMarkdown: string }) {
    return request<{ id: number }>('/admin/questions', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  adminUpdateQuestion(id: number, payload: { categoryId: number; title: string; answerMarkdown: string }) {
    return request<{ id: number }>(`/admin/questions/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },
  adminDeleteQuestion(id: number) {
    return request<void>(`/admin/questions/${id}`, { method: 'DELETE' });
  },
  adminListUsers() {
    return request<AdminUserView[]>('/admin/users');
  },
  adminTopUpCredits(id: number, delta: number) {
    return request<AdminUserView>(`/admin/users/${id}/credits`, {
      method: 'POST',
      body: JSON.stringify({ delta }),
    });
  },
  adminUpdateUserStatus(id: number, enabled: boolean) {
    return request<AdminUserView>(`/admin/users/${id}/status`, {
      method: 'PUT',
      body: JSON.stringify({ enabled }),
    });
  },
  adminDeleteUser(id: number) {
    return request<void>(`/admin/users/${id}`, { method: 'DELETE' });
  },
};
