import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Navbar } from '../../shared/components/Navbar';
import { useAuthStore } from '../../shared/store/authStore';
import {
  Zap,
  QrCode,
  FileText,
  Monitor,
  Smartphone,
  Download,
  ArrowRight,
  Sparkles,
  CheckCircle2,
} from 'lucide-react';

export const LandingPage = () => {
  const [pin, setPin] = useState('');
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);

  const handleJoin = (e: React.FormEvent) => {
    e.preventDefault();
    const cleaned = pin.trim().toUpperCase();
    if (cleaned) {
      navigate(`/join/${cleaned}`);
    } else {
      navigate('/join');
    }
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <section className="mx-auto max-w-7xl px-4 py-14 sm:py-20">
        <div className="grid items-center gap-12 lg:grid-cols-2">
          <div>
            <div className="inline-flex items-center gap-2 rounded-full bg-indigo-50 px-3.5 py-1.5 text-xs font-semibold text-indigo-700 border border-indigo-100">
              <Sparkles className="h-3.5 w-3.5" />
              Classroom Real-Time Quiz Platform
            </div>
            <h1 className="mt-5 text-4xl font-extrabold tracking-tight text-slate-900 sm:text-5xl">
              Live Quiz Arena
            </h1>
            <p className="mt-4 text-lg text-slate-600 leading-relaxed">
              Host live classroom quizzes with PIN &amp; QR joining, server-driven timed rounds,
              dedicated projector &amp; player views, PDF draft generation, session reconnect, and CSV reports.
            </p>

            <form onSubmit={handleJoin} className="mt-8 flex flex-col gap-3 sm:flex-row">
              <input
                type="text"
                maxLength={8}
                value={pin}
                onChange={(e) => setPin(e.target.value)}
                placeholder="Enter 6-digit Game PIN"
                className="flex-1 rounded-xl border border-slate-300 bg-white px-4 py-3.5 text-base font-semibold tracking-widest text-slate-900 shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
              />
              <button
                type="submit"
                className="inline-flex items-center justify-center gap-2 rounded-xl bg-indigo-600 px-6 py-3.5 text-base font-semibold text-white shadow-sm hover:bg-indigo-700"
              >
                Join Game <ArrowRight className="h-4 w-4" />
              </button>
            </form>

            <div className="mt-6 flex flex-wrap gap-3">
              <Link
                to={user?.role === 'ROLE_HOST' || user?.role === 'ROLE_ADMIN' ? '/host/dashboard' : '/login'}
                className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-5 py-2.5 text-sm font-semibold text-slate-800 hover:bg-slate-100"
              >
                <Zap className="h-4 w-4 text-indigo-600" />
                {user ? 'Open Studio' : 'Host / Admin Login'}
              </Link>
              <Link
                to="/register"
                className="inline-flex items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold text-indigo-700 hover:bg-indigo-50"
              >
                Create Account
              </Link>
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            {[
              {
                icon: FileText,
                title: '4 Question Types + PDF Drafts',
                desc: 'Author MCQ, True/False, Text Answers & Polls. Generate & validate drafts from topics or PDFs.',
              },
              {
                icon: Monitor,
                title: 'Projector & Player Views',
                desc: 'Big-screen classroom projector mode with QR code + mobile-first separate player controls.',
              },
              {
                icon: QrCode,
                title: 'Server Deadlines & Reconnect',
                desc: 'TaskScheduler drives phases & timers; 1 answer per player per round; mid-round reconnect restore.',
              },
              {
                icon: Download,
                title: 'Analytics & CSV Export',
                desc: 'Live leaderboard, per-question accuracy, Admin console, and 1-click CSV report download.',
              },
            ].map((item) => (
              <div
                key={item.title}
                className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
              >
                <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-indigo-50 text-indigo-600">
                  <item.icon className="h-5 w-5" />
                </div>
                <h3 className="mt-3 font-bold text-slate-900">{item.title}</h3>
                <p className="mt-1.5 text-sm text-slate-600">{item.desc}</p>
              </div>
            ))}
          </div>
        </div>

        <div className="mt-14 rounded-2xl border border-indigo-100 bg-indigo-50/60 p-6">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <h2 className="text-base font-bold text-slate-900 flex items-center gap-2">
                <CheckCircle2 className="h-5 w-5 text-indigo-600" />
                Ready-to-Run Demo Accounts (Password: <code className="rounded bg-white px-2 py-0.5 text-indigo-700">demo123</code>)
              </h2>
              <p className="mt-1 text-sm text-slate-600">
                Host: <code>host@quizarena.local</code> · Player: <code>player@quizarena.local</code> · Admin: <code>admin@quizarena.local</code>
              </p>
            </div>
            <Link
              to="/login"
              className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
            >
              <Smartphone className="h-4 w-4" />
              Try 1-Click Demo Login
            </Link>
          </div>
        </div>
      </section>
    </div>
  );
};
