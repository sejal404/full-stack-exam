import { httpClient } from '../../shared/api/httpClient';
import type {
  DraftGenerationResponse,
  QuestionItem,
  QuestionType,
  Quiz,
  User,
  ValidationResult,
} from '../../shared/types/models';

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  user: User;
}

export interface QuizPayload {
  title: string;
  description?: string;
  category?: string;
  questions: QuestionItem[];
}

export const authoringApi = {
  login: async (email: string, password: string): Promise<AuthResponse> => {
    const { data } = await httpClient.post('/auth/login', { email, password });
    return data;
  },
  register: async (payload: {
    email: string;
    password: string;
    displayName: string;
    role: 'HOST' | 'PLAYER';
  }): Promise<AuthResponse> => {
    const { data } = await httpClient.post('/auth/register', payload);
    return data;
  },
  listQuizzes: async (): Promise<Quiz[]> => {
    const { data } = await httpClient.get('/quizzes?size=50');
    return data.content || [];
  },
  getQuiz: async (id: string): Promise<Quiz> => {
    const { data } = await httpClient.get(`/quizzes/${id}`);
    return data;
  },
  createQuiz: async (payload: QuizPayload): Promise<Quiz> => {
    const { data } = await httpClient.post('/quizzes', payload);
    return data;
  },
  updateQuiz: async (id: string, payload: QuizPayload): Promise<Quiz> => {
    const { data } = await httpClient.put(`/quizzes/${id}`, payload);
    return data;
  },
  deleteQuiz: async (id: string): Promise<void> => {
    await httpClient.delete(`/quizzes/${id}`);
  },
  validatePayload: async (payload: QuizPayload): Promise<ValidationResult> => {
    const { data } = await httpClient.post('/quizzes/validate', payload);
    return data;
  },
  validateQuiz: async (id: string): Promise<ValidationResult> => {
    const { data } = await httpClient.post(`/quizzes/${id}/validate`);
    return data;
  },
  publishQuiz: async (id: string): Promise<Quiz> => {
    const { data } = await httpClient.patch(`/quizzes/${id}/publish`);
    return data;
  },
  generateDraftsFromTopic: async (
    topic: string,
    count: number,
    types: QuestionType[]
  ): Promise<DraftGenerationResponse> => {
    const { data } = await httpClient.post('/quizzes/drafts/topic', { topic, count, types });
    return data;
  },
  generateDraftsFromPdf: async (
    file: File,
    count: number,
    types: QuestionType[]
  ): Promise<DraftGenerationResponse> => {
    const form = new FormData();
    form.append('file', file);
    form.append('count', String(count));
    types.forEach((t) => form.append('types', t));
    const { data } = await httpClient.post('/quizzes/drafts/pdf', form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    return data;
  },
};
