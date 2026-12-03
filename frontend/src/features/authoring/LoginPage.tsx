import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { authoringApi } from './authoringApi';
import { useAuthStore } from '../../shared/store/authStore';
import { Navbar } from '../../shared/components/Navbar';
import toast from 'react-hot-toast';
import { LogIn, Sparkles } from 'lucide-react';

export const LoginPage = () => {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const setAuth = useAuthStore((s) => s.setAuth);
  const navigate = useNavigate();

  const routeByRole = (role: string) => {
    if (role === 'ROLE_ADMIN') navigate('/admin/dashboard');
    else if (role === 'ROLE_HOST') navigate('/host/dashboard');
    else navigate('/join');
  };

  const handleLogin = async (loginEmail: string, loginPassword: string) => {
    setLoading(true);
    try {
      const res = await authoringApi.login(loginEmail, loginPassword);
      setAuth(res.user, res.accessToken);
      toast.success(`Signed in as ${res.user.displayName}`);
      routeByRole(res.user.role);
    } catch (err: any) {
      toast.error(err.response?.data?.message || 'Invalid email or password');
    } finally {
      setLoading(false);
    }
  };

  const onSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    handleLogin(email, password);
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />
      <div className="mx-auto max-w-md px-4 py-12">
        <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
          <div className="flex items-center gap-2 text-indigo-600 font-bold text-sm">
            <LogIn className="h-4 w-4" />
            SIGN IN
          </div>
          <h1 className="mt-2 text-2xl font-extrabold text-slate-900">Welcome to Live Quiz Arena</h1>
          <p className="mt-1 text-sm text-slate-600">Sign in as Host, Player, or Admin.</p>

          <form onSubmit={onSubmit} className="mt-6 space-y-4">
            <div>
              <label className="block text-sm font-medium text-slate-700">Email</label>
              <input
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="you@example.com"
                className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-100"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-slate-700">Password</label>
              <input
                type="password"
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••"
                className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-100"
              />
            </div>
            <button
              type="submit"
              disabled={loading}
              className="w-full rounded-xl bg-indigo-600 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
            >
              {loading ? 'Signing in...' : 'Sign In'}
            </button>
          </form>

          <div className="mt-6 border-t border-slate-200 pt-5">
            <p className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wider text-slate-500">
              <Sparkles className="h-3.5 w-3.5 text-indigo-500" />
              1-Click Demo Access
            </p>
            <div className="mt-3 grid grid-cols-3 gap-2">
              <button
                type="button"
                disabled={loading}
                onClick={() => handleLogin('host@quizarena.local', 'demo123')}
                className="rounded-lg border border-indigo-200 bg-indigo-50 px-2 py-2 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
              >
                Demo Host
              </button>
              <button
                type="button"
                disabled={loading}
                onClick={() => handleLogin('player@quizarena.local', 'demo123')}
                className="rounded-lg border border-emerald-200 bg-emerald-50 px-2 py-2 text-xs font-semibold text-emerald-700 hover:bg-emerald-100"
              >
                Demo Player
              </button>
              <button
                type="button"
                disabled={loading}
                onClick={() => handleLogin('admin@quizarena.local', 'demo123')}
                className="rounded-lg border border-purple-200 bg-purple-50 px-2 py-2 text-xs font-semibold text-purple-700 hover:bg-purple-100"
              >
                Demo Admin
              </button>
            </div>
          </div>

          <p className="mt-6 text-center text-sm text-slate-600">
            New here?{' '}
            <Link to="/register" className="font-semibold text-indigo-600 hover:underline">
              Create an account
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
};
