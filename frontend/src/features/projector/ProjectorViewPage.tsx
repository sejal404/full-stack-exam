import { useCallback, useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { gameApi } from '../game/gameApi';
import { useGameSocket } from '../game/useGameSocket';
import { useServerCountdown } from '../game/useServerCountdown';
import { ConnectionStatus } from '../../shared/components/ConnectionStatus';
import type { GameStateSnapshot } from '../../shared/types/models';
import { Users, Clock, Trophy, CheckCircle2, Sparkles } from 'lucide-react';

const TILE_COLORS = [
  'from-blue-600 to-indigo-700',
  'from-emerald-600 to-teal-700',
  'from-amber-500 to-orange-600',
  'from-rose-600 to-pink-700',
  'from-violet-600 to-purple-700',
  'from-cyan-600 to-sky-700',
];

export const ProjectorViewPage = () => {
  const { pin } = useParams<{ pin: string }>();
  const [state, setState] = useState<GameStateSnapshot | null>(null);
  const [error, setError] = useState('');

  const loadState = useCallback(async () => {
    if (!pin) return;
    try {
      const snap = await gameApi.getStateByPin(pin);
      setState(snap);
      setError('');
    } catch (err: any) {
      setError(err.response?.data?.message || 'Game PIN not found');
    }
  }, [pin]);

  useEffect(() => {
    loadState();
  }, [loadState]);

  const { connected } = useGameSocket({
    pin,
    gameId: state?.gameId,
    onState: (snap) => setState(snap),
    onParticipantEvent: () => loadState(),
  });

  const remaining = useServerCountdown(state?.serverTimeMs, state?.phaseDeadlineMs);

  if (error) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-slate-950 text-white">
        <div className="text-center">
          <h1 className="text-3xl font-extrabold">{error}</h1>
          <p className="mt-2 text-slate-400">Check the 6-digit Game PIN and refresh.</p>
        </div>
      </div>
    );
  }

  if (!state) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-slate-950 text-white">
        Loading Projector View...
      </div>
    );
  }

  const joinUrl = `${window.location.origin}/join/${state.pin}`;

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-950 via-indigo-950 to-slate-900 text-white flex flex-col justify-between p-6 sm:p-10">
      {/* Top Projector Header */}
      <header className="flex flex-wrap items-center justify-between gap-4 border-b border-white/10 pb-5">
        <div>
          <p className="text-xs font-bold uppercase tracking-widest text-indigo-300">Projector View · Live Quiz Arena</p>
          <h1 className="text-2xl font-extrabold sm:text-3xl">{state.quizTitle}</h1>
        </div>

        <div className="flex items-center gap-4">
          <div className="rounded-2xl bg-white/10 px-4 py-2 text-center backdrop-blur">
            <span className="block text-[10px] font-bold uppercase tracking-wider text-indigo-200">PIN</span>
            <span className="text-2xl font-black tracking-widest">{state.pin}</span>
          </div>
          <div className="rounded-2xl bg-white/10 px-4 py-2 text-center backdrop-blur">
            <span className="block text-[10px] font-bold uppercase tracking-wider text-indigo-200">Players</span>
            <span className="inline-flex items-center gap-1.5 text-2xl font-black">
              <Users className="h-5 w-5 text-emerald-400" />
              {state.leaderboard.length}
            </span>
          </div>
          <ConnectionStatus connected={connected} />
        </div>
      </header>

      {/* Main Stage */}
      <main className="my-auto py-8">
        {state.phase === 'LOBBY' && (
          <div className="mx-auto grid max-w-5xl items-center gap-10 lg:grid-cols-2">
            <div className="rounded-3xl bg-white p-8 text-center text-slate-900 shadow-2xl">
              <p className="text-xs font-bold uppercase tracking-widest text-indigo-600">Scan QR or Enter PIN</p>
              <div className="mt-2 text-6xl font-black tracking-[0.2em]">{state.pin}</div>
              <img
                src={gameApi.getQrUrl(state.pin)}
                alt="QR Code"
                className="mx-auto mt-6 h-60 w-60 rounded-2xl border border-slate-200 p-2"
              />
              <p className="mt-4 break-all text-sm font-semibold text-slate-600">{joinUrl}</p>
            </div>

            <div>
              <h2 className="text-2xl font-bold flex items-center gap-2">
                <Sparkles className="h-6 w-6 text-amber-400" />
                Joined Classroom ({state.leaderboard.length})
              </h2>
              <div className="mt-5 flex flex-wrap gap-3">
                {state.leaderboard.length === 0 ? (
                  <p className="text-slate-400 text-lg">Waiting for first player to join...</p>
                ) : (
                  state.leaderboard.map((p) => (
                    <div
                      key={p.id}
                      className="inline-flex items-center gap-2 rounded-2xl bg-white/10 px-4 py-2.5 text-lg font-bold backdrop-blur border border-white/10"
                    >
                      <span>{p.avatarEmoji}</span>
                      <span>{p.displayName}</span>
                    </div>
                  ))
                )}
              </div>
            </div>
          </div>
        )}

        {(state.phase === 'QUESTION_ACTIVE' || state.phase === 'QUESTION_REVEAL') && state.currentQuestion && (
          <div className="mx-auto max-w-6xl space-y-8">
            <div className="flex flex-wrap items-center justify-between gap-4">
              <span className="rounded-full bg-indigo-500/30 border border-indigo-400/40 px-4 py-1.5 text-sm font-bold text-indigo-200">
                Question {state.currentQuestionIndex + 1} / {state.totalQuestions} · {state.currentQuestion.type.replace('_', ' ')}
              </span>

              <div className="flex items-center gap-4">
                <div className="rounded-full bg-white/10 px-5 py-2 text-lg font-bold">
                  {state.distribution?.totalAnswered ?? 0} / {state.distribution?.totalParticipants ?? 0} Answered
                </div>
                {state.phase === 'QUESTION_ACTIVE' && (
                  <div className="inline-flex items-center gap-2 rounded-full bg-amber-400 px-6 py-2 text-2xl font-black text-slate-950 shadow-lg">
                    <Clock className="h-6 w-6" /> {remaining}s
                  </div>
                )}
                {state.phase === 'QUESTION_REVEAL' && (
                  <div className="rounded-full bg-emerald-400 px-5 py-2 text-lg font-black text-slate-950">
                    Answer Revealed
                  </div>
                )}
              </div>
            </div>

            <div className="rounded-3xl bg-white/10 p-8 sm:p-10 backdrop-blur border border-white/10 text-center">
              <h2 className="text-3xl font-extrabold leading-tight sm:text-5xl">
                {state.currentQuestion.text}
              </h2>
            </div>

            {state.currentQuestion.type === 'TEXT_ANSWER' ? (
              <div className="rounded-3xl bg-white/10 p-8 text-center border border-white/10">
                {state.phase === 'QUESTION_ACTIVE' ? (
                  <p className="text-2xl font-semibold text-indigo-200">
                    Type your answer on your device before the timer hits zero!
                  </p>
                ) : (
                  <div className="space-y-4">
                    <p className="text-sm uppercase tracking-widest text-emerald-300 font-bold">Accepted Answers</p>
                    <p className="text-4xl font-black text-emerald-400">
                      {state.currentQuestion.acceptedAnswers?.split('|').join('  ·  ')}
                    </p>
                    {state.distribution && state.distribution.recentTextAnswers.length > 0 && (
                      <div className="mt-4 flex flex-wrap justify-center gap-2">
                        {state.distribution.recentTextAnswers.map((t, i) => (
                          <span key={i} className="rounded-xl bg-white/15 px-4 py-2 text-base font-semibold">
                            {t}
                          </span>
                        ))}
                      </div>
                    )}
                  </div>
                )}
              </div>
            ) : (
              <div className="grid gap-4 sm:grid-cols-2">
                {state.currentQuestion.options.map((opt, idx) => {
                  const count = state.distribution?.optionCounts?.[opt.id] || 0;
                  const total = Math.max(1, state.distribution?.totalAnswered || 0);
                  const pct = Math.round((count / total) * 100);
                  const revealed = state.phase === 'QUESTION_REVEAL';
                  const isCorrect = Boolean(opt.isCorrect);

                  return (
                    <div
                      key={opt.id}
                      className={`relative overflow-hidden rounded-2xl p-6 transition-all ${
                        revealed
                          ? isCorrect
                            ? 'bg-emerald-600 ring-4 ring-emerald-300 shadow-2xl'
                            : state.currentQuestion?.type === 'POLL'
                              ? `bg-gradient-to-br ${TILE_COLORS[idx % TILE_COLORS.length]}`
                              : 'bg-slate-800/70 opacity-60'
                          : `bg-gradient-to-br ${TILE_COLORS[idx % TILE_COLORS.length]} shadow-lg`
                      }`}
                    >
                      <div className="flex items-center justify-between gap-4">
                        <div className="flex items-center gap-3 text-xl sm:text-2xl font-extrabold">
                          <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-black/25 text-lg">
                            {String.fromCharCode(65 + idx)}
                          </span>
                          <span>{opt.text}</span>
                        </div>
                        {revealed && (
                          <div className="flex items-center gap-2 text-xl font-black">
                            {isCorrect && <CheckCircle2 className="h-7 w-7 text-white" />}
                            <span>
                              {count} ({pct}%)
                            </span>
                          </div>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>
            )}

            {state.phase === 'QUESTION_REVEAL' && state.currentQuestion.explanation && (
              <div className="rounded-2xl bg-indigo-900/60 border border-indigo-400/30 p-4 text-center text-lg text-indigo-100">
                💡 {state.currentQuestion.explanation}
              </div>
            )}
          </div>
        )}

        {(state.phase === 'LEADERBOARD' || state.phase === 'ENDED') && (
          <div className="mx-auto max-w-4xl">
            <div className="text-center mb-8">
              <Trophy className="mx-auto h-16 w-16 text-amber-400" />
              <h2 className="mt-3 text-4xl font-black">
                {state.phase === 'ENDED' ? 'Final Arena Podium' : 'Live Leaderboard'}
              </h2>
            </div>

            <div className="space-y-3">
              {state.leaderboard.slice(0, 8).map((p) => (
                <div
                  key={p.id}
                  className={`flex items-center justify-between rounded-2xl px-6 py-4 backdrop-blur border ${
                    p.rank === 1
                      ? 'bg-amber-400/20 border-amber-300 text-amber-100'
                      : 'bg-white/10 border-white/10'
                  }`}
                >
                  <div className="flex items-center gap-4 text-xl font-extrabold">
                    <span className="w-10 text-2xl">#{p.rank}</span>
                    <span className="text-3xl">{p.avatarEmoji}</span>
                    <span>{p.displayName}</span>
                  </div>
                  <div className="text-2xl font-black text-amber-300">{p.score} pts</div>
                </div>
              ))}
            </div>
          </div>
        )}
      </main>

      <footer className="text-center text-xs text-slate-400">
        Live Quiz Arena · Server-Synchronized Phases &amp; Deadlines
      </footer>
    </div>
  );
};
