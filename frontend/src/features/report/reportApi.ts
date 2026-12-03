import { httpClient } from '../../shared/api/httpClient';

export const reportApi = {
  getAnalytics: async (gameId: string) => {
    const { data } = await httpClient.get(`/games/${gameId}/analytics`);
    return data;
  },
  downloadCsv: async (gameId: string, pin?: string) => {
    const response = await httpClient.get(`/games/${gameId}/report.csv`, {
      responseType: 'blob',
    });
    const url = window.URL.createObjectURL(new Blob([response.data], { type: 'text/csv;charset=utf-8;' }));
    const link = document.createElement('a');
    link.href = url;
    link.setAttribute('download', `quiz-arena-${pin || gameId}-report.csv`);
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.URL.revokeObjectURL(url);
  },
};
