import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { gameApi } from '../game/gameApi';
import { useGameSocket } from '../game/useGameSocket';
import { useServerCountdown } from '../game/useServerCountdown';
import { ConnectionStatus } from '../../shared/components/ConnectionStatus';
import { getSavedPlayerSession, type SavedPlayerSession } from './PlayerJoinPage';
import type { AnswerAck, GameStateSnapshot } from '../../shared/types/models';
import confetti from 'canvas-confetti';
import toast from 'react-hot-toast';
import {
  Clock,
  Lock,
  CheckCircle2,
  XCircle,
  Trophy,
  Flame,
  RefreshCw,
  Send,
  BarChart2,
} from 'lucide-react';

const BTN_COLORS = [
  'bg-blue-600 hover:bg-blue-700',
  'bg-emerald-600 hover:bg-emerald-700',
  'bg-amber-500 hover:bg-amber-600',
  'bg-rose-600 hover:bg-rose-700',
  'bg-violet-600 hover:bg-violet-700',
  'bg-cyan-600 hover:bg-cyan-700',
];

export const PlayerArenaPage = () => {
  const { pin } = useParams<{ pin: string }>();
  const navigate = useNavigate();

  const [session] = useState<SavedPlayerSession | null>(() => (pin ? getSavedPlayerSession(pin) : null));
  const [state, setState] = useState<GameStateSnapshot | null>(null);
  const [textInput, setTextInput] = useState('');
  const [localLockedQuestionId, setLocalLockedQuestionId] = useState<string | null>(null);
  const [localTextSubmitted, setLocalTextSubmitted] = useState<string | null>(null);
  const [restoring, setRestoring] = useState(true);

  const restoreState = useCallback(async () => {
    if (!pin || !session) {
      navigate(pin ? `/join/${pin}` : '/join', { replace: true });
      return;
    }
    try {
      const snap = await gameApi.reconnect(pin, {
        participantId: session.participantId,
        reconnectToken: session.reconnectToken,
      });
      setState(snap);
      if (snap.myAnswer && snap.currentQuestion?.id === snap.myAnswer.questionId) {
        setLocalLockedQuestionId(snap.myAnswer.questionId);
        setLocalTextSubmitted(snap.myAnswer.textAnswer || null);
      }
    } catch {
      toast.error('Session expired or game not found');
      navigate(`/join/${pin}`, { replace: true });
    } finally {
      setRestoring(false);
    }
  }, [pin, session, navigate]);

  useEffect(() => {
    restoreState();
  }, [restoreState]);

  const handleStateUpdate = useCallback(
    async (incoming: GameStateSnapshot) => {
      // Fetch personalized snapshot when phase changes so myAnswer & feedback stay accurate
      if (session && (incoming.phase === 'QUESTION_REVEAL' || incoming.phase === 'ENDED')) {
        try {
          const personal = await gameApi.getStateById(incoming.gameId, session.participantId);
          setState(personal);
          if (personal.phase === 'QUESTION_REVEAL' && personal.myAnswer?.isCorrect) {
            confetti({ particleCount: 70, spread: 60, origin: { y: 0.7 } });
          }
          return;
        } catch {
          // fallback to broadcast
        }
      }
      setState((prev) => {
        if (prev?.currentQuestion?.id !== incoming.currentQuestion?.id) {
          setLocalLockedQuestionId(null);
          setLocalTextSubmitted(null);
          setTextInput('');
        }
        return incoming;
      });
    },
    [session]
  );

  const handleAck = useCallback((ack: AnswerAck) => {
    if (ack.accepted) {
      setLocalLockedQuestionId(ack.questionId);
      setLocalTextSubmitted(ack.textAnswer || null);
      toast.success(ack.message);
    } else {
      toast.error(ack.message);
    }
  }, []);

  const { connected, sendAnswer } = useGameSocket({
    gameId: session?.gameId,
    pin,
    participantId: session?.participantId,
    token: session?.guestToken,
    onState: handleStateUpdate,
    onAck: handleAck,
  });

  // Re-sync authoritative state whenever WebSocket reconnects
  useEffect(() => {
    if (connected && state) {
      gameApi.getStateById(state.gameId, session?.participantId).then(setState).catch(() => {});
    }
  }, [connected]);

  const remaining = useServerCountdown(state?.serverTimeMs, state?.phaseDeadlineMs);

  const submitChoice = async (optionId: string) => {
    if (!state?.currentQuestion || !session) return;
    if (localLockedQuestionId === state.currentQuestion.id) return;

    setLocalLockedQuestionId(state.currentQuestion.id);

    const sentViaWs = sendAnswer(state.gameId, {
      participantId: session.participantId,
      questionId: state.currentQuestion.id,
      optionId,
    });
    if (!sentViaWs) {
      const ack = await gameApi.submitAnswerRest(state.gameId, {
        participantId: session.participantId,
        questionId: state.currentQuestion.id,
        optionId,
      });
      handleAck(ack);
    }
  };

  const submitText = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!state?.currentQuestion || !session || !textInput.trim()) return;
    if (localLockedQuestionId === state.currentQuestion.id) return;

    const clean = textInput.trim();
    setLocalLockedQuestionId(state.currentQuestion.id);
    setLocalTextSubmitted(clean);

    const sentViaWs = sendAnswer(state.gameId, {
      participantId: session.participantId,
      questionId: state.currentQuestion.id,
      textAnswer: clean,
    });
    if (!sentViaWs) {
      const ack = await gameApi.submitAnswerRest(state.gameId, {
        participantId: session.participantId,
        questionId: state.currentQuestion.id,
        textAnswer: clean,
      });
      handleAck(ack);
    }
  };

  if (restoring || !state || !session) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-slate-900 text-white">
        Restoring your live session...
      </div>
    );
  }

  const me = state.leaderboard.find((p) => p.id === session.participantId);
  const activeQ = state.currentQuestion;
  const isLocked = Boolean(
    activeQ && (localLockedQuestionId === activeQ.id || state.myAnswer?.questionId === activeQ.id)
  );

  return (
    <div className="min-h-screen bg-slate-100 flex flex-col">
      {/* Compact Player Header */}
      <header className="bg-white border-b border-slate-200 px-4 py-3 flex items-center justify-between">
        <div className="flex items-center gap-2.5">
          <span className="text-2xl">{session.avatarEmoji}</span>
          <div>
            <p className="text-sm font-extrabold text-slate-900">{session.displayName}</p>
            <p className="text-[11px] text-slate-500">
              PIN <strong>{state.pin}</strong> · Score <strong>{me?.score ?? 0}</strong> · Rank{' '}
              <strong>#{me?.rank ?? '-'}</strong>
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={restoreState}
            title="Sync / Restore Session"
            className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-100"
          >
            <RefreshCw className="h-4 w-4" />
          </button>
          <ConnectionStatus connected={connected} />
        </div>
      </header>

      <main className="mx-auto flex w-full max-w-2xl flex-1 flex-col justify-center p-4">
        {state.phase === 'LOBBY' && (
          <div className="rounded-3xl bg-white p-8 text-center shadow-sm border border-slate-200">
            <div className="text-5xl">{session.avatarEmoji}</div>
            <h1 className="mt-4 text-2xl font-extrabold text-slate-900">You&apos;re in, {session.displayName}!</h1>
            <p className="mt-2 text-sm text-slate-600">
              Quiz: <strong>{state.quizTitle}</strong>
            </p>
            <div className="mt-6 inline-flex items-center gap-2 rounded-full bg-indigo-50 px-4 py-2 text-xs font-bold text-indigo-700">
              Waiting for Host to start ({state.leaderboard.length} joined)
            </div>
          </div>
        )}

        {state.phase === 'QUESTION_ACTIVE' && activeQ && (
          <div className="space-y-5">
            <div className="flex items-center justify-between rounded-2xl bg-white px-4 py-3 shadow-sm border border-slate-200">
              <span className="text-xs font-bold uppercase tracking-wider text-indigo-600">
                Q{state.currentQuestionIndex + 1} / {state.totalQuestions} · {activeQ.type.replace('_', ' ')}
              </span>
              <span className="inline-flex items-center gap-1.5 rounded-full bg-slate-900 px-3.5 py-1 text-sm font-black text-white">
                <Clock className="h-4 w-4 text-amber-400" /> {remaining}s
              </span>
            </div>

            <div className="rounded-2xl bg-white p-6 shadow-sm border border-slate-200">
              <h2 className="text-xl font-extrabold text-slate-900">{activeQ.text}</h2>
            </div>

            {isLocked ? (
              <div className="rounded-3xl bg-indigo-600 p-8 text-center text-white shadow-lg">
                <Lock className="mx-auto h-10 w-10 text-indigo-200" />
                <h3 className="mt-3 text-xl font-extrabold">Answer Locked!</h3>
                <p className="mt-1 text-sm text-indigo-100">
                  One answer per player per question. Waiting for timer or host reveal...
                </p>
                {localTextSubmitted && (
                  <p className="mt-3 inline-block rounded-xl bg-white/15 px-4 py-1.5 text-sm font-semibold">
                    Submitted: {localTextSubmitted}
                  </p>
                )}
              </div>
            ) : activeQ.type === 'TEXT_ANSWER' ? (
              <form onSubmit={submitText} className="rounded-2xl bg-white p-5 shadow-sm border border-slate-200 space-y-3">
                <label className="block text-xs font-bold uppercase tracking-wider text-slate-500">
                  Type Your Answer
                </label>
                <input
                  type="text"
                  required
                  autoFocus
                  value={textInput}
                  onChange={(e) => setTextInput(e.target.value)}
                  placeholder="Enter your short answer..."
                  className="w-full rounded-xl border border-slate-300 px-4 py-3 text-base font-semibold focus:border-indigo-500 focus:outline-none"
                />
                <button
                  type="submit"
                  className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 py-3 text-sm font-bold text-white hover:bg-indigo-700"
                >
                  <Send className="h-4 w-4" /> Submit Answer
                </button>
              </form>
            ) : (
              <div className="grid gap-3 sm:grid-cols-2">
                {activeQ.options.map((opt, idx) => (
                  <button
                    key={opt.id}
                    type="button"
                    onClick={() => submitChoice(opt.id)}
                    className={`rounded-2xl p-5 text-left text-white shadow-md transition active:scale-95 ${
                      BTN_COLORS[idx % BTN_COLORS.length]
                    }`}
                  >
                    <span className="inline-flex h-7 w-7 items-center justify-center rounded-lg bg-black/20 text-xs font-black mr-2">
                      {String.fromCharCode(65 + idx)}
                    </span>
                    <span className="text-base font-bold">{opt.text}</span>
                  </button>
                ))}
              </div>
            )}
          </div>
        )}

        {state.phase === 'QUESTION_REVEAL' && activeQ && (
          <div className="rounded-3xl bg-white p-8 text-center shadow-sm border border-slate-200 space-y-4">
            {activeQ.type === 'POLL' ? (
              <>
                <BarChart2 className="mx-auto h-12 w-12 text-indigo-600" />
                <h2 className="text-2xl font-extrabold text-slate-900">Poll Results In!</h2>
                <p className="text-sm text-slate-600">
                  {state.myAnswer ? 'Your vote was counted.' : 'You did not vote in this poll.'}
                </p>
              </>
            ) : state.myAnswer?.isCorrect ? (
              <>
                <CheckCircle2 className="mx-auto h-14 w-14 text-emerald-500" />
                <h2 className="text-2xl font-extrabold text-emerald-700">Correct!</h2>
                <p className="text-lg font-bold text-slate-900">+{state.myAnswer.pointsEarned} pts</p>
                {me && me.streak >= 2 && (
                  <span className="inline-flex items-center gap-1 rounded-full bg-amber-100 px-3 py-1 text-xs font-bold text-amber-800">
                    <Flame className="h-3.5 w-3.5" /> {me.streak}x Streak!
                  </span>
                )}
              </>
            ) : (
              <>
                <XCircle className="mx-auto h-14 w-14 text-rose-500" />
                <h2 className="text-2xl font-extrabold text-rose-700">
                  {state.myAnswer ? 'Not Quite!' : "Time's Up!"}
                </h2>
                {activeQ.type === 'TEXT_ANSWER' ? (
                  <p className="text-sm text-slate-700">
                    Accepted: <strong>{activeQ.acceptedAnswers?.split('|').join(' / ')}</strong>
                  </p>
                ) : (
                  <p className="text-sm text-slate-700">
                    Correct:{' '}
                    <strong>{activeQ.options.find((o) => o.isCorrect)?.text || 'See projector'}</strong>
                  </p>
                )}
              </>
            )}

            {activeQ.explanation && (
              <div className="rounded-xl bg-slate-50 p-3 text-xs text-slate-600">{activeQ.explanation}</div>
            )}
            <p className="text-xs font-semibold text-slate-500">
              Current Score: <strong>{me?.score ?? 0}</strong> · Rank <strong>#{me?.rank ?? '-'}</strong>
            </p>
          </div>
        )}

        {(state.phase === 'LEADERBOARD' || state.phase === 'ENDED') && (
          <div className="rounded-3xl bg-white p-7 shadow-sm border border-slate-200 space-y-5">
            <div className="text-center">
              <Trophy className="mx-auto h-12 w-12 text-amber-500" />
              <h2 className="mt-2 text-2xl font-extrabold text-slate-900">
                {state.phase === 'ENDED' ? 'Final Results' : 'Standings'}
              </h2>
              <p className="text-sm text-slate-600">
                Your Rank: <strong>#{me?.rank ?? '-'}</strong> · Score: <strong>{me?.score ?? 0} pts</strong>
              </p>
            </div>

            <div className="space-y-2">
              {state.leaderboard.slice(0, 5).map((p) => (
                <div
                  key={p.id}
                  className={`flex items-center justify-between rounded-xl px-4 py-2.5 ${
                    p.id === session.participantId
                      ? 'bg-indigo-50 border border-indigo-200 font-bold'
                      : 'bg-slate-50'
                  }`}
                >
                  <div className="flex items-center gap-2.5 text-sm">
                    <span className="w-6 text-slate-500">#{p.rank}</span>
                    <span>{p.avatarEmoji}</span>
                    <span>{p.displayName}</span>
                  </div>
                  <span className="text-sm font-extrabold text-indigo-700">{p.score}</span>
                </div>
              ))}
            </div>

            {state.phase === 'ENDED' && (
              <Link
                to="/join"
                className="block w-full rounded-xl bg-indigo-600 py-3 text-center text-sm font-bold text-white hover:bg-indigo-700"
              >
                Join Another Quiz
              </Link>
            )}
          </div>
        )}
      </main>
    </div>
  );
};
