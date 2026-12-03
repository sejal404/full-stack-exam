import { httpClient } from '../../shared/api/httpClient';
import type {
  AnswerAck,
  GameStateSnapshot,
  GameSummaryItem,
  JoinGameResponse,
} from '../../shared/types/models';

export const gameApi = {
  createGame: async (quizId: string, autoAdvance = true): Promise<GameStateSnapshot> => {
    const { data } = await httpClient.post('/games', { quizId, autoAdvance });
    return data;
  },
  getHostGames: async (): Promise<GameSummaryItem[]> => {
    const { data } = await httpClient.get('/games');
    return data;
  },
  getStateById: async (gameId: string, participantId?: string): Promise<GameStateSnapshot> => {
    const { data } = await httpClient.get(`/games/${gameId}/state`, {
      params: participantId ? { participantId } : undefined,
    });
    return data;
  },
  getStateByPin: async (pin: string, participantId?: string): Promise<GameStateSnapshot> => {
    const { data } = await httpClient.get(`/games/pin/${pin}/state`, {
      params: participantId ? { participantId } : undefined,
    });
    return data;
  },
  joinByPin: async (
    pin: string,
    payload: { displayName: string; avatarEmoji?: string; reconnectToken?: string }
  ): Promise<JoinGameResponse> => {
    const { data } = await httpClient.post(`/games/${pin}/join`, payload);
    return data;
  },
  reconnect: async (
    pin: string,
    payload: { participantId?: string; reconnectToken?: string }
  ): Promise<GameStateSnapshot> => {
    const { data } = await httpClient.post(`/games/${pin}/reconnect`, payload);
    return data;
  },
  startGame: async (gameId: string): Promise<GameStateSnapshot> => {
    const { data } = await httpClient.post(`/games/${gameId}/start`);
    return data;
  },
  revealNow: async (gameId: string): Promise<GameStateSnapshot> => {
    const { data } = await httpClient.post(`/games/${gameId}/reveal`);
    return data;
  },
  nextStep: async (gameId: string): Promise<GameStateSnapshot> => {
    const { data } = await httpClient.post(`/games/${gameId}/next`);
    return data;
  },
  endGame: async (gameId: string): Promise<GameStateSnapshot> => {
    const { data } = await httpClient.post(`/games/${gameId}/end`);
    return data;
  },
  setAutoAdvance: async (gameId: string, autoAdvance: boolean): Promise<GameStateSnapshot> => {
    const { data } = await httpClient.patch(`/games/${gameId}/auto-advance`, { autoAdvance });
    return data;
  },
  submitAnswerRest: async (
    gameId: string,
    payload: { participantId: string; questionId: string; optionId?: string; textAnswer?: string }
  ): Promise<AnswerAck> => {
    const { data } = await httpClient.post(`/games/${gameId}/answer`, payload);
    return data;
  },
  getQrUrl: (pin: string) => `/api/games/${pin}/qr`,
};
