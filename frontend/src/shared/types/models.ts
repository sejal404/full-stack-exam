export type UserRole = 'ROLE_HOST' | 'ROLE_PLAYER' | 'ROLE_ADMIN';

export interface User {
  id: string;
  email: string;
  displayName: string;
  role: UserRole;
}

export type QuestionType = 'MCQ' | 'TRUE_FALSE' | 'TEXT_ANSWER' | 'POLL';

export interface OptionItem {
  id?: string;
  text: string;
  isCorrect: boolean;
  orderIndex?: number;
}

export interface QuestionItem {
  id?: string;
  type: QuestionType;
  text: string;
  acceptedAnswers?: string;
  explanation?: string;
  timeLimitSeconds: number;
  points: number;
  speedBonusEnabled: boolean;
  orderIndex?: number;
  options: OptionItem[];
}

export interface Quiz {
  id: string;
  title: string;
  description?: string;
  category?: string;
  status: 'DRAFT' | 'VALIDATED' | 'PUBLISHED';
  validated: boolean;
  hostId?: string;
  hostName?: string;
  questions: QuestionItem[];
  createdAt?: string;
  updatedAt?: string;
}

export interface ValidationIssue {
  questionIndex: number;
  field: string;
  message: string;
}

export interface ValidationResult {
  valid: boolean;
  totalQuestions: number;
  errors: ValidationIssue[];
  warnings: ValidationIssue[];
}

export interface DraftGenerationResponse {
  source: string;
  extractedSummary: string;
  drafts: QuestionItem[];
  validation: ValidationResult;
}

export type GamePhase = 'LOBBY' | 'QUESTION_ACTIVE' | 'QUESTION_REVEAL' | 'LEADERBOARD' | 'ENDED';

export interface OptionView {
  id: string;
  text: string;
  orderIndex: number;
  isCorrect?: boolean | null;
}

export interface QuestionView {
  id: string;
  type: QuestionType;
  text: string;
  timeLimitSeconds: number;
  points: number;
  questionIndex: number;
  totalQuestions: number;
  options: OptionView[];
  acceptedAnswers?: string | null;
  explanation?: string | null;
}

export interface ParticipantView {
  id: string;
  displayName: string;
  avatarEmoji: string;
  score: number;
  streak: number;
  rank: number;
  connected: boolean;
  answeredCurrent: boolean;
}

export interface MyAnswerView {
  questionId: string;
  optionId?: string | null;
  textAnswer?: string | null;
  isCorrect?: boolean | null;
  pointsEarned: number;
  responseTimeMs: number;
}

export interface AnswerDistributionView {
  totalAnswered: number;
  totalParticipants: number;
  optionCounts: Record<string, number>;
  recentTextAnswers: string[];
}

export interface GameStateSnapshot {
  gameId: string;
  pin: string;
  quizId: string;
  quizTitle: string;
  phase: GamePhase;
  currentQuestionIndex: number;
  totalQuestions: number;
  serverTimeMs: number;
  phaseStartedAtMs?: number | null;
  phaseDeadlineMs?: number | null;
  autoAdvance: boolean;
  currentQuestion?: QuestionView | null;
  distribution?: AnswerDistributionView | null;
  leaderboard: ParticipantView[];
  myAnswer?: MyAnswerView | null;
  startedAt?: string | null;
  endedAt?: string | null;
}

export interface JoinGameResponse {
  gameId: string;
  pin: string;
  participantId: string;
  reconnectToken: string;
  guestToken: string;
  displayName: string;
  avatarEmoji: string;
  restored: boolean;
  state: GameStateSnapshot;
}

export interface GameSummaryItem {
  gameId: string;
  pin: string;
  quizId: string;
  quizTitle: string;
  phase: GamePhase;
  participantCount: number;
  totalQuestions: number;
  createdAt: string;
  startedAt?: string;
  endedAt?: string;
}

export interface AnswerAck {
  accepted: boolean;
  message: string;
  questionId: string;
  optionId?: string | null;
  textAnswer?: string | null;
  responseTimeMs: number;
}
