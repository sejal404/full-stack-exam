import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { gameApi } from '../game/gameApi';
import { reportApi } from './reportApi';
import { Navbar } from '../../shared/components/Navbar';
import type { GameSummaryItem } from '../../shared/types/models';
import toast from 'react-hot-toast';
import { Download, BarChart3, Users, Trophy, ArrowLeft, ExternalLink } from 'lucide-react';

export const HostHistoryPage = () => {
  const [games, setGames] = useState<GameSummaryItem[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    gameApi
      .getHostGames()
      .then(setGames)
      .catch(() => toast.error('Failed to load game history'))
      .finally(() => setLoading(false));
  }, []);

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />
      <main className="mx-auto max-w-6xl px-4 py-8">
        <h1 className="text-2xl font-extrabold text-slate-900">Game Sessions &amp; CSV Reports</h1>
        <p className="text-sm text-slate-600">Inspect session analytics or export participant CSV reports.</p>

        <div className="mt-6 overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
          {loading ? (
            <div className="p-8 text-center text-slate-500">Loading sessions...</div>
          ) : games.length === 0 ? (
            <div className="p-10 text-center text-slate-500">No live games hosted yet.</div>
          ) : (
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-xs font-bold uppercase text-slate-600">
                <tr>
                  <th className="px-5 py-3.5">Quiz</th>
                  <th className="px-5 py-3.5">PIN</th>
                  <th className="px-5 py-3.5">Phase</th>
                  <th className="px-5 py-3.5">Players</th>
                  <th className="px-5 py-3.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {games.map((g) => (
                  <tr key={g.gameId} className="hover:bg-slate-50">
                    <td className="px-5 py-3.5 font-semibold text-slate-900">{g.quizTitle}</td>
                    <td className="px-5 py-3.5 font-mono font-bold text-indigo-700">{g.pin}</td>
                    <td className="px-5 py-3.5">
                      <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                        {g.phase}
                      </span>
                    </td>
                    <td className="px-5 py-3.5">{g.participantCount}</td>
                    <td className="px-5 py-3.5 text-right space-x-2">
                      {g.phase !== 'ENDED' && (
                        <Link
                          to={`/host/games/${g.gameId}`}
                          className="inline-flex items-center gap-1 rounded-lg border border-indigo-200 bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-700"
                        >
                          <ExternalLink className="h-3.5 w-3.5" /> Control
                        </Link>
                      )}
                      <Link
                        to={`/host/reports/${g.gameId}`}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                      >
                        <BarChart3 className="h-3.5 w-3.5" /> Analytics
                      </Link>
                      <button
                        onClick={() => reportApi.downloadCsv(g.gameId, g.pin)}
                        className="inline-flex items-center gap-1 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                      >
                        <Download className="h-3.5 w-3.5" /> CSV
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      </main>
    </div>
  );
};

export const AnalyticsReportPage = () => {
  const { gameId } = useParams<{ gameId: string }>();
  const [data, setData] = useState<any>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (!gameId) return;
    reportApi
      .getAnalytics(gameId)
      .then(setData)
      .catch(() => toast.error('Failed to load analytics'))
      .finally(() => setLoading(false));
  }, [gameId]);

  if (loading || !data) {
    return (
      <div className="min-h-screen bg-slate-50">
        <Navbar />
        <div className="p-12 text-center text-slate-600">Loading report...</div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-slate-50 pb-14">
      <Navbar />
      <main className="mx-auto max-w-6xl px-4 py-8 space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <Link to="/host/history" className="rounded-xl border border-slate-200 bg-white p-2 text-slate-600">
              <ArrowLeft className="h-4 w-4" />
            </Link>
            <div>
              <h1 className="text-2xl font-extrabold text-slate-900">{data.quizTitle}</h1>
              <p className="text-xs text-slate-500">
                PIN {data.pin} · Phase: {data.phase}
              </p>
            </div>
          </div>
          <button
            onClick={() => reportApi.downloadCsv(data.gameId, data.pin)}
            className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-bold text-white hover:bg-indigo-700"
          >
            <Download className="h-4 w-4" /> Export CSV Report
          </button>
        </div>

        <div className="grid gap-4 sm:grid-cols-3">
          <div className="rounded-2xl border border-slate-200 bg-white p-5">
            <p className="text-xs font-bold uppercase text-slate-500 flex items-center gap-1.5">
              <Users className="h-4 w-4 text-indigo-600" /> Participants
            </p>
            <p className="mt-2 text-3xl font-black text-slate-900">{data.totalParticipants}</p>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-5">
            <p className="text-xs font-bold uppercase text-slate-500 flex items-center gap-1.5">
              <Trophy className="h-4 w-4 text-amber-500" /> Average Score
            </p>
            <p className="mt-2 text-3xl font-black text-slate-900">{data.averageScore}</p>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-5">
            <p className="text-xs font-bold uppercase text-slate-500">Completion Rate</p>
            <p className="mt-2 text-3xl font-black text-emerald-600">{data.completionRatePercent}%</p>
          </div>
        </div>

        <div className="grid gap-6 lg:grid-cols-2">
          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Leaderboard</h2>
            <div className="mt-4 space-y-2">
              {data.leaderboard.map((p: any) => (
                <div key={p.participantId} className="flex items-center justify-between rounded-xl bg-slate-50 px-4 py-2.5 text-sm">
                  <div className="flex items-center gap-2.5">
                    <span className="font-bold text-slate-400">#{p.rank}</span>
                    <span>{p.avatarEmoji}</span>
                    <span className="font-semibold text-slate-900">{p.displayName}</span>
                  </div>
                  <div className="text-right">
                    <span className="font-extrabold text-indigo-700">{p.score} pts</span>
                    <span className="ml-2 text-xs text-slate-500">({p.accuracyPercent}%)</span>
                  </div>
                </div>
              ))}
            </div>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Question Breakdown</h2>
            <div className="mt-4 space-y-3">
              {data.questionBreakdown.map((q: any) => (
                <div key={q.questionId} className="rounded-xl border border-slate-100 bg-slate-50 p-3.5">
                  <div className="flex items-center justify-between text-xs font-bold text-indigo-600">
                    <span>
                      Q{q.questionNumber} · {q.type}
                    </span>
                    <span>{q.type === 'POLL' ? `${q.responses} votes` : `${q.accuracyPercent}% accuracy`}</span>
                  </div>
                  <p className="mt-1 text-sm font-semibold text-slate-900">{q.text}</p>
                  <p className="mt-1 text-xs text-slate-500">
                    Responses: {q.responses} · Avg time: {q.avgResponseTimeMs} ms
                  </p>
                </div>
              ))}
            </div>
          </div>
        </div>
      </main>
    </div>
  );
};
