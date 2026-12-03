import { httpClient } from '../../shared/api/httpClient';

export const adminApi = {
  overview: async () => (await httpClient.get('/admin/overview')).data,
  users: async () => (await httpClient.get('/admin/users')).data,
  updateRole: async (id: string, role: string) =>
    (await httpClient.patch(`/admin/users/${id}/role`, { role })).data,
  toggleActive: async (id: string) => (await httpClient.patch(`/admin/users/${id}/toggle-active`)).data,
  quizzes: async () => (await httpClient.get('/admin/quizzes')).data,
  deleteQuiz: async (id: string) => {
    await httpClient.delete(`/admin/quizzes/${id}`);
  },
  games: async () => (await httpClient.get('/admin/games')).data,
  forceEndGame: async (id: string) => {
    await httpClient.post(`/admin/games/${id}/force-end`);
  },
};
