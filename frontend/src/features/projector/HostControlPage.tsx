import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { gameApi } from '../game/gameApi';
import { useGameSocket } from '../game/useGameSocket';
import { useServerCountdown } from '../game/useServerCountdown';
import { useAuthStore } from '../../shared/store/authStore';
import { ConnectionStatus } from '../../shared/components/ConnectionStatus';
import { Navbar } from '../../shared/components/Navbar';
import type { GameStateSnapshot } from '../../shared/types/models';
import toast from 'react-hot-toast';
import {
  Play,
  Eye,
  SkipForward,
  Square,
  Monitor,
  Copy,
  Users,
  Clock,
  CheckCircle2,
  FileSpreadsheet,
  ArrowLeft,
} from 'lucide-react';

export const HostControlPage = () => {
  const { gameId } = useParams<{ gameId: string }>();
  const navigate = useNavigate();
  const accessToken = useAuthStore((s) => s.accessToken);

  const [state, setState] = useState<GameStateSnapshot | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);

  const loadState = useCallback(async () => {
    if (!gameId) return;
    try {
      const snap = await gameApi.getStateById(gameId);
      setState(snap);
    } catch (err: any) {
      toast.error(err.response?.data?.message || 'Failed to load game');
      navigate('/host/dashboard');
    } finally {
      setLoading(false);
    }
  }, [gameId, navigate]);

  useEffect(() => {
    loadState();
  }, [loadState]);

  const { connected } = useGameSocket({
    gameId,
    token: accessToken,
    onState: (snap) => setState(snap),
    onParticipantEvent: (evt) => {
      if (evt.type === 'JOINED') {
        toast.success(`${evt.avatarEmoji || '🎓'} ${evt.displayName} joined!`);
      } else if (evt.type === 'RECONNECTED') {
        toast(`${evt.displayName} reconnected`, { icon: '🔄' });
      }
      loadState();
    },
  });

  const remaining = useServerCountdown(state?.serverTimeMs, state?.phaseDeadlineMs);

  const runAction = async (fn: () => Promise<GameStateSnapshot>) => {
    setBusy(true);
    try {
      const next = await fn();
      setState(next);
    } catch (err: any) {
      toast.error(err.response?.data?.message || 'Action failed');
    } finally {
      setBusy(false);
    }
  };

  const copyJoinLink = () => {
    if (!state) return;
    const url = `${window.location.origin}/join/${state.pin}`;
    navigator.clipboard.writeText(url);
    toast.success('Join link copied!');
  };

  if (loading || !state) {
    return (
      <div className="min-h-screen bg-slate-50">
        <Navbar />
        <div className="p-12 text-center text-slate-600">Loading live arena...</div>
      </div>
    );
  }

  const joinUrl = `${window.location.origin}/join/${state.pin}`;

  return (
    <div className="min-h-screen bg-slate-50 pb-14">
      <Navbar />
      <main className="mx-auto max-w-7xl px-4 py-6">
        <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="flex items-center gap-3">
            <button
              onClick={() => navigate('/host/dashboard')}
              className="rounded-xl border border-slate-200 p-2 text-slate-600 hover:bg-slate-100"
            >
              <ArrowLeft className="h-4 w-4" />
            </button>
            <div>
              <div className="flex items-center gap-2">
                <h1 className="text-xl font-extrabold text-slate-900">{state.quizTitle}</h1>
                <span className="rounded-full bg-indigo-100 px-2.5 py-0.5 text-xs font-bold text-indigo-700">
                  {state.phase}
                </span>
              </div>
              <p className="text-xs text-slate-500">
                Game PIN: <strong className="tracking-widest text-slate-900">{state.pin}</strong> ·{' '}
                {state.leaderboard.length} player(s)
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <ConnectionStatus connected={connected} />
            <a
              href={`/projector/${state.pin}`}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1.5 rounded-xl bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800"
            >
              <Monitor className="h-4 w-4" /> Open Projector View
            </a>
            <button
              onClick={copyJoinLink}
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
            >
              <Copy className="h-3.5 w-3.5" /> Copy Join Link
            </button>
          </div>
        </div>

        <div className="mt-6 grid gap-6 lg:grid-cols-3">
          {/* Left 2 cols: Controls + Active Question */}
          <div className="space-y-6 lg:col-span-2">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex flex-wrap items-center gap-2">
                  {state.phase === 'LOBBY' && (
                    <button
                      disabled={busy}
                      onClick={() => runAction(() => gameApi.startGame(state.gameId))}
                      className="inline-flex items-center gap-2 rounded-xl bg-emerald-600 px-5 py-2.5 text-sm font-bold text-white hover:bg-emerald-700 disabled:opacity-50"
                    >
                      <Play className="h-4 w-4" /> Start Quiz
                    </button>
                  )}
                  {state.phase === 'QUESTION_ACTIVE' && (
                    <button
                      disabled={busy}
                      onClick={() => runAction(() => gameApi.revealNow(state.gameId))}
                      className="inline-flex items-center gap-2 rounded-xl bg-amber-500 px-5 py-2.5 text-sm font-bold text-white hover:bg-amber-600 disabled:opacity-50"
                    >
                      <Eye className="h-4 w-4" /> Reveal Answer Now
                    </button>
                  )}
                  {(state.phase === 'QUESTION_REVEAL' || state.phase === 'LEADERBOARD') && (
                    <button
                      disabled={busy}
                      onClick={() => runAction(() => gameApi.nextStep(state.gameId))}
                      className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-bold text-white hover:bg-indigo-700 disabled:opacity-50"
                    >
                      <SkipForward className="h-4 w-4" />
                      {state.currentQuestionIndex + 1 >= state.totalQuestions && state.phase === 'QUESTION_REVEAL'
                        ? 'Show Final Results'
                        : 'Next'}
                    </button>
                  )}
                  {state.phase !== 'ENDED' && (
                    <button
                      disabled={busy}
                      onClick={() => runAction(() => gameApi.endGame(state.gameId))}
                      className="inline-flex items-center gap-1.5 rounded-xl border border-rose-200 bg-rose-50 px-4 py-2.5 text-sm font-semibold text-rose-700 hover:bg-rose-100"
                    >
                      <Square className="h-4 w-4" /> End Game
                    </button>
                  )}
                  {state.phase === 'ENDED' && (
                    <Link
                      to={`/host/reports/${state.gameId}`}
                      className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-bold text-white hover:bg-indigo-700"
                    >
                      <FileSpreadsheet className="h-4 w-4" /> View Report &amp; Export CSV
                    </Link>
                  )}
                </div>

                <label className="flex items-center gap-2 text-xs font-semibold text-slate-700 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={state.autoAdvance}
                    onChange={(e) => runAction(() => gameApi.setAutoAdvance(state.gameId, e.target.checked))}
                    className="h-4 w-4 rounded accent-indigo-600"
                  />
                  Auto-Advance Phases
                </label>
              </div>
            </div>

            {state.phase === 'LOBBY' ? (
              <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center shadow-sm">
                <p className="text-xs font-bold uppercase tracking-widest text-indigo-600">
                  Students Join at {joinUrl}
                </p>
                <div className="mt-3 text-6xl font-black tracking-[0.2em] text-slate-900">{state.pin}</div>
                <img
                  src={gameApi.getQrUrl(state.pin)}
                  alt="Join QR Code"
                  className="mx-auto mt-6 h-52 w-52 rounded-2xl border border-slate-200 p-2 shadow-sm"
                />
                <p className="mt-4 text-sm text-slate-600">
                  Waiting for players to join... Click <strong>Start Quiz</strong> when ready.
                </p>
              </div>
            ) : state.currentQuestion ? (
              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="rounded-lg bg-indigo-50 px-3 py-1 text-xs font-bold text-indigo-700">
                    Question {state.currentQuestionIndex + 1} of {state.totalQuestions} · {state.currentQuestion.type}
                  </span>
                  <div className="flex items-center gap-4 text-sm font-bold">
                    <span className="inline-flex items-center gap-1.5 text-slate-700">
                      <Users className="h-4 w-4 text-indigo-600" />
                      {state.distribution?.totalAnswered ?? 0} / {state.distribution?.totalParticipants ?? 0} answered
                    </span>
                    {state.phaseDeadlineMs && (
                      <span className="inline-flex items-center gap-1.5 rounded-full bg-slate-900 px-3 py-1 text-white">
                        <Clock className="h-4 w-4 text-amber-400" /> {remaining}s
                      </span>
                    )}
                  </div>
                </div>

                <h2 className="mt-4 text-xl font-bold text-slate-900">{state.currentQuestion.text}</h2>

                {state.currentQuestion.type === 'TEXT_ANSWER' ? (
                  <div className="mt-5 space-y-2">
                    <div className="rounded-xl bg-emerald-50 p-3 text-xs font-semibold text-emerald-800">
                      Accepted Answers: <code>{state.currentQuestion.acceptedAnswers || 'Hidden until reveal'}</code>
                    </div>
                    {state.distribution && state.distribution.recentTextAnswers.length > 0 && (
                      <div className="flex flex-wrap gap-2 pt-2">
                        {state.distribution.recentTextAnswers.map((ans, idx) => (
                          <span key={idx} className="rounded-lg bg-slate-100 px-3 py-1 text-xs font-medium text-slate-800">
                            {ans}
                          </span>
                        ))}
                      </div>
                    )}
                  </div>
                ) : (
                  <div className="mt-5 space-y-2.5">
                    {state.currentQuestion.options.map((opt) => {
                      const count = state.distribution?.optionCounts?.[opt.id] || 0;
                      const total = Math.max(1, state.distribution?.totalAnswered || 0);
                      const pct = Math.round((count / total) * 100);
                      return (
                        <div
                          key={opt.id}
                          className={`rounded-xl border p-3 ${
                            opt.isCorrect ? 'border-emerald-400 bg-emerald-50' : 'border-slate-200 bg-slate-50'
                          }`}
                        >
                          <div className="flex items-center justify-between text-sm font-semibold">
                            <span>{opt.text}</span>
                            <span>
                              {count} ({pct}%)
                            </span>
                          </div>
                          <div className="mt-2 h-2 w-full overflow-hidden rounded-full bg-slate-200">
                            <div
                              className={`h-full transition-all ${opt.isCorrect ? 'bg-emerald-500' : 'bg-indigo-500'}`}
                              style={{ width: `${pct}%` }}
                            />
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            ) : null}
          </div>

          {/* Right col: Live Players & Leaderboard */}
          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h3 className="flex items-center justify-between text-sm font-bold text-slate-900">
              <span>Live Players &amp; Standings</span>
              <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs">{state.leaderboard.length}</span>
            </h3>
            <div className="mt-4 space-y-2.5 max-h-[540px] overflow-y-auto">
              {state.leaderboard.length === 0 ? (
                <p className="py-8 text-center text-xs text-slate-500">No players joined yet.</p>
              ) : (
                state.leaderboard.map((p) => (
                  <div
                    key={p.id}
                    className="flex items-center justify-between rounded-xl border border-slate-100 bg-slate-50 px-3 py-2.5"
                  >
                    <div className="flex items-center gap-2.5">
                      <span className="w-5 text-xs font-bold text-slate-400">#{p.rank}</span>
                      <span className="text-lg">{p.avatarEmoji}</span>
                      <div>
                        <p className="text-sm font-semibold text-slate-900">{p.displayName}</p>
                        <p className="text-[11px] text-slate-500">
                          {p.streak > 1 ? `🔥 ${p.streak}x streak` : p.connected ? 'Online' : 'Offline'}
                        </p>
                      </div>
                    </div>
                    <div className="flex items-center gap-2">
                      {state.phase === 'QUESTION_ACTIVE' && p.answeredCurrent && (
                        <span title="Answered">
                          <CheckCircle2 className="h-4 w-4 text-emerald-600" />
                        </span>
                      )}
                      <span className="text-sm font-extrabold text-indigo-700">{p.score}</span>
                    </div>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>
      </main>
    </div>
  );
};
