import { useEffect, useState } from 'react';
import { adminApi } from './adminApi';
import { reportApi } from '../report/reportApi';
import { Navbar } from '../../shared/components/Navbar';
import toast from 'react-hot-toast';
import { ShieldCheck, Trash2, StopCircle, Download } from 'lucide-react';

export const AdminDashboardPage = () => {
  const [overview, setOverview] = useState<any>(null);
  const [users, setUsers] = useState<any[]>([]);
  const [quizzes, setQuizzes] = useState<any[]>([]);
  const [games, setGames] = useState<any[]>([]);
  const [tab, setTab] = useState<'USERS' | 'QUIZZES' | 'GAMES'>('USERS');

  const loadAll = async () => {
    try {
      const [ov, u, q, g] = await Promise.all([
        adminApi.overview(),
        adminApi.users(),
        adminApi.quizzes(),
        adminApi.games(),
      ]);
      setOverview(ov);
      setUsers(u);
      setQuizzes(q);
      setGames(g);
    } catch {
      toast.error('Failed to load admin console');
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  return (
    <div className="min-h-screen bg-slate-50 pb-14">
      <Navbar />
      <main className="mx-auto max-w-7xl px-4 py-8 space-y-6">
        <div className="flex items-center gap-2.5">
          <ShieldCheck className="h-7 w-7 text-purple-600" />
          <div>
            <h1 className="text-2xl font-extrabold text-slate-900">Admin Console</h1>
            <p className="text-sm text-slate-600">Manage users, roles, quizzes, and live classroom sessions.</p>
          </div>
        </div>

        {overview && (
          <div className="grid gap-4 sm:grid-cols-4">
            {[
              { label: 'Total Users', value: overview.totalUsers },
              { label: 'Quizzes', value: overview.totalQuizzes },
              { label: 'Total Games', value: overview.totalGames },
              { label: 'Active Games', value: overview.activeGames },
            ].map((k) => (
              <div key={k.label} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                <p className="text-xs font-bold uppercase text-slate-500">{k.label}</p>
                <p className="mt-2 text-3xl font-black text-slate-900">{k.value}</p>
              </div>
            ))}
          </div>
        )}

        <div className="flex gap-2">
          {(['USERS', 'QUIZZES', 'GAMES'] as const).map((t) => (
            <button
              key={t}
              onClick={() => setTab(t)}
              className={`rounded-xl px-4 py-2 text-xs font-bold ${
                tab === t ? 'bg-indigo-600 text-white' : 'bg-white border border-slate-200 text-slate-700'
              }`}
            >
              {t}
            </button>
          ))}
        </div>

        <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
          {tab === 'USERS' && (
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-xs font-bold uppercase text-slate-600">
                <tr>
                  <th className="px-5 py-3">Name</th>
                  <th className="px-5 py-3">Email</th>
                  <th className="px-5 py-3">Role</th>
                  <th className="px-5 py-3">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y">
                {users.map((u) => (
                  <tr key={u.id}>
                    <td className="px-5 py-3 font-semibold">{u.displayName}</td>
                    <td className="px-5 py-3 text-slate-600">{u.email}</td>
                    <td className="px-5 py-3">
                      <select
                        value={u.role}
                        onChange={async (e) => {
                          await adminApi.updateRole(u.id, e.target.value);
                          toast.success('Role updated');
                          loadAll();
                        }}
                        className="rounded-lg border border-slate-300 px-2 py-1 text-xs font-semibold"
                      >
                        <option value="ROLE_PLAYER">PLAYER</option>
                        <option value="ROLE_HOST">HOST</option>
                        <option value="ROLE_ADMIN">ADMIN</option>
                      </select>
                    </td>
                    <td className="px-5 py-3">
                      <button
                        onClick={async () => {
                          await adminApi.toggleActive(u.id);
                          loadAll();
                        }}
                        className={`rounded-full px-3 py-1 text-xs font-bold ${
                          u.active ? 'bg-emerald-50 text-emerald-700' : 'bg-rose-50 text-rose-700'
                        }`}
                      >
                        {u.active ? 'Active' : 'Disabled'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          {tab === 'QUIZZES' && (
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-xs font-bold uppercase text-slate-600">
                <tr>
                  <th className="px-5 py-3">Title</th>
                  <th className="px-5 py-3">Host</th>
                  <th className="px-5 py-3">Status</th>
                  <th className="px-5 py-3">Questions</th>
                  <th className="px-5 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y">
                {quizzes.map((q) => (
                  <tr key={q.id}>
                    <td className="px-5 py-3 font-semibold">{q.title}</td>
                    <td className="px-5 py-3 text-slate-600">{q.hostName}</td>
                    <td className="px-5 py-3">{q.status}</td>
                    <td className="px-5 py-3">{q.questionCount}</td>
                    <td className="px-5 py-3 text-right">
                      <button
                        onClick={async () => {
                          await adminApi.deleteQuiz(q.id);
                          toast.success('Quiz removed');
                          loadAll();
                        }}
                        className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-3 py-1 text-xs font-semibold text-rose-600 hover:bg-rose-50"
                      >
                        <Trash2 className="h-3.5 w-3.5" /> Delete
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          {tab === 'GAMES' && (
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-xs font-bold uppercase text-slate-600">
                <tr>
                  <th className="px-5 py-3">Quiz</th>
                  <th className="px-5 py-3">Host</th>
                  <th className="px-5 py-3">PIN</th>
                  <th className="px-5 py-3">Phase</th>
                  <th className="px-5 py-3">Players</th>
                  <th className="px-5 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y">
                {games.map((g) => (
                  <tr key={g.gameId}>
                    <td className="px-5 py-3 font-semibold">{g.quizTitle}</td>
                    <td className="px-5 py-3 text-slate-600">{g.hostName}</td>
                    <td className="px-5 py-3 font-mono font-bold">{g.pin}</td>
                    <td className="px-5 py-3">{g.phase}</td>
                    <td className="px-5 py-3">{g.participantCount}</td>
                    <td className="px-5 py-3 text-right space-x-2">
                      {g.phase !== 'ENDED' && (
                        <button
                          onClick={async () => {
                            await adminApi.forceEndGame(g.gameId);
                            toast.success('Game ended');
                            loadAll();
                          }}
                          className="inline-flex items-center gap-1 rounded-lg bg-rose-600 px-3 py-1 text-xs font-semibold text-white"
                        >
                          <StopCircle className="h-3.5 w-3.5" /> Force End
                        </button>
                      )}
                      <button
                        onClick={() => reportApi.downloadCsv(g.gameId, g.pin)}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-3 py-1 text-xs font-semibold text-slate-700"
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
