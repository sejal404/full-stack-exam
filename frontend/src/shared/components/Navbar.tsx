import { Link, useNavigate } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';
import { Zap, LogOut, LayoutDashboard, ShieldCheck, History, Play } from 'lucide-react';

export const Navbar = () => {
  const { user, clearAuth } = useAuthStore();
  const navigate = useNavigate();

  const handleLogout = () => {
    clearAuth();
    navigate('/login');
  };

  return (
    <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur">
      <div className="mx-auto flex max-w-7xl items-center justify-between px-4 py-3">
        <Link to="/" className="flex items-center gap-2 font-bold text-slate-900">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-indigo-600 text-white shadow-sm">
            <Zap className="h-5 w-5" />
          </div>
          <span className="text-lg tracking-tight">Live Quiz Arena</span>
        </Link>

        <nav className="flex items-center gap-2 sm:gap-4">
          <Link
            to="/join"
            className="inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-100"
          >
            <Play className="h-4 w-4 text-indigo-600" />
            Join PIN
          </Link>

          {(user?.role === 'ROLE_HOST' || user?.role === 'ROLE_ADMIN') && (
            <>
              <Link
                to="/host/dashboard"
                className="inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-100"
              >
                <LayoutDashboard className="h-4 w-4 text-indigo-600" />
                Host Studio
              </Link>
              <Link
                to="/host/history"
                className="inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-100"
              >
                <History className="h-4 w-4 text-indigo-600" />
                Reports
              </Link>
            </>
          )}

          {user?.role === 'ROLE_ADMIN' && (
            <Link
              to="/admin/dashboard"
              className="inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium text-purple-700 hover:bg-purple-50"
            >
              <ShieldCheck className="h-4 w-4" />
              Admin
            </Link>
          )}

          {user ? (
            <div className="flex items-center gap-3 border-l border-slate-200 pl-3">
              <div className="hidden text-right sm:block">
                <p className="text-xs font-semibold text-slate-900">{user.displayName}</p>
                <p className="text-[11px] uppercase tracking-wider text-slate-500">
                  {user.role.replace('ROLE_', '')}
                </p>
              </div>
              <button
                onClick={handleLogout}
                title="Logout"
                className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-100"
              >
                <LogOut className="h-3.5 w-3.5" />
                <span className="hidden sm:inline">Logout</span>
              </button>
            </div>
          ) : (
            <Link
              to="/login"
              className="rounded-lg bg-indigo-600 px-4 py-1.5 text-sm font-semibold text-white hover:bg-indigo-700"
            >
              Sign In
            </Link>
          )}
        </nav>
      </div>
    </header>
  );
};
