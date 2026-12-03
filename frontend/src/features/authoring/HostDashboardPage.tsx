import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { authoringApi } from './authoringApi';
import { gameApi } from '../game/gameApi';
import { Navbar } from '../../shared/components/Navbar';
import type { Quiz } from '../../shared/types/models';
import toast from 'react-hot-toast';
import { Plus, Play, Edit3, Trash2, CheckCircle2, AlertTriangle, Sparkles } from 'lucide-react';

export const HostDashboardPage = () => {
  const [quizzes, setQuizzes] = useState<Quiz[]>([]);
  const [loading, setLoading] = useState(true);
  const [launchingId, setLaunchingId] = useState<string | null>(null);
  const navigate = useNavigate();

  const loadQuizzes = async () => {
    setLoading(true);
    try {
      const list = await authoringApi.listQuizzes();
      setQuizzes(list);
    } catch (err: any) {
      toast.error(err.response?.data?.message || 'Failed to load quizzes');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadQuizzes();
  }, []);

  const handleLaunchGame = async (quizId: string) => {
    setLaunchingId(quizId);
    try {
      const game = await gameApi.createGame(quizId, true);
      toast.success(`Live Arena created! PIN: ${game.pin}`);
      navigate(`/host/games/${game.gameId}`);
    } catch (err: any) {
      toast.error(err.response?.data?.message || 'Cannot launch game (validate quiz first)');
    } finally {
      setLaunchingId(null);
    }
  };

  const handleDelete = async (quizId: string) => {
    try {
      await authoringApi.deleteQuiz(quizId);
      toast.success('Quiz deleted');
      setQuizzes((prev) => prev.filter((q) => q.id !== quizId));
    } catch (err: any) {
      toast.error(err.response?.data?.message || 'Delete failed');
    }
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />
      <main className="mx-auto max-w-7xl px-4 py-8">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h1 className="text-2xl font-extrabold text-slate-900">Host Quiz Studio</h1>
            <p className="text-sm text-slate-600">
              Author MCQ, True/False, Text Answers &amp; Polls, generate drafts from PDFs, and launch live games.
            </p>
          </div>
          <Link
            to="/host/quizzes/new"
            className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
          >
            <Plus className="h-4 w-4" />
            New Quiz
          </Link>
        </div>

        {loading ? (
          <div className="mt-10 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {[1, 2, 3].map((i) => (
              <div key={i} className="h-44 animate-pulse rounded-2xl bg-slate-200" />
            ))}
          </div>
        ) : quizzes.length === 0 ? (
          <div className="mt-12 rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center">
            <Sparkles className="mx-auto h-10 w-10 text-indigo-500" />
            <h3 className="mt-3 text-lg font-bold text-slate-900">No quizzes yet</h3>
            <p className="mt-1 text-sm text-slate-600">
              Create your first quiz manually or generate draft questions from a topic or PDF.
            </p>
            <Link
              to="/host/quizzes/new"
              className="mt-5 inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
            >
              <Plus className="h-4 w-4" /> Create Quiz
            </Link>
          </div>
        ) : (
          <div className="mt-8 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {quizzes.map((quiz) => {
              const types = Array.from(new Set((quiz.questions || []).map((q) => q.type)));
              return (
                <div
                  key={quiz.id}
                  className="flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:shadow-md"
                >
                  <div>
                    <div className="flex items-start justify-between gap-2">
                      <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                        {quiz.category || 'General'}
                      </span>
                      {quiz.validated ? (
                        <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700">
                          <CheckCircle2 className="h-3.5 w-3.5" /> {quiz.status}
                        </span>
                      ) : (
                        <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-2.5 py-0.5 text-xs font-semibold text-amber-700">
                          <AlertTriangle className="h-3.5 w-3.5" /> Needs Validation
                        </span>
                      )}
                    </div>

                    <h2 className="mt-3 text-lg font-bold text-slate-900">{quiz.title}</h2>
                    {quiz.description && (
                      <p className="mt-1 line-clamp-2 text-sm text-slate-600">{quiz.description}</p>
                    )}

                    <div className="mt-3 flex flex-wrap gap-1.5">
                      <span className="rounded-md bg-indigo-50 px-2 py-0.5 text-xs font-semibold text-indigo-700">
                        {quiz.questions?.length || 0} Questions
                      </span>
                      {types.map((t) => (
                        <span
                          key={t}
                          className="rounded-md bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-600"
                        >
                          {t.replace('_', '/')}
                        </span>
                      ))}
                    </div>
                  </div>

                  <div className="mt-5 flex items-center gap-2 border-t border-slate-100 pt-4">
                    <button
                      onClick={() => handleLaunchGame(quiz.id)}
                      disabled={launchingId === quiz.id}
                      className="flex-1 inline-flex items-center justify-center gap-1.5 rounded-xl bg-indigo-600 px-3 py-2 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
                    >
                      <Play className="h-3.5 w-3.5" />
                      {launchingId === quiz.id ? 'Starting...' : 'Host Live'}
                    </button>
                    <Link
                      to={`/host/quizzes/${quiz.id}/edit`}
                      className="inline-flex items-center justify-center rounded-xl border border-slate-200 p-2 text-slate-700 hover:bg-slate-100"
                      title="Edit Quiz"
                    >
                      <Edit3 className="h-4 w-4" />
                    </Link>
                    <button
                      onClick={() => handleDelete(quiz.id)}
                      className="inline-flex items-center justify-center rounded-xl border border-slate-200 p-2 text-rose-600 hover:bg-rose-50"
                      title="Delete Quiz"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </main>
    </div>
  );
};
