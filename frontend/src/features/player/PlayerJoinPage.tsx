import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { gameApi } from '../game/gameApi';
import { Navbar } from '../../shared/components/Navbar';
import toast from 'react-hot-toast';
import { ArrowRight, RefreshCw } from 'lucide-react';

const AVATARS = ['🎓', '🚀', '🦊', '🦉', '⚡', '🎯', '🧠', '🌟'];

export interface SavedPlayerSession {
  gameId: string;
  pin: string;
  participantId: string;
  reconnectToken: string;
  guestToken: string;
  displayName: string;
  avatarEmoji: string;
}

export const getSavedPlayerSession = (pin: string): SavedPlayerSession | null => {
  try {
    const raw = localStorage.getItem(`quiz-arena-player-${pin.trim().toUpperCase()}`);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
};

export const savePlayerSession = (session: SavedPlayerSession) => {
  localStorage.setItem(`quiz-arena-player-${session.pin.toUpperCase()}`, JSON.stringify(session));
};

export const PlayerJoinPage = () => {
  const { pin: paramPin } = useParams<{ pin?: string }>();
  const navigate = useNavigate();

  const [pin, setPin] = useState(paramPin?.toUpperCase() || '');
  const [displayName, setDisplayName] = useState('');
  const [avatarEmoji, setAvatarEmoji] = useState('🎓');
  const [loading, setLoading] = useState(false);
  const [savedSession, setSavedSession] = useState<SavedPlayerSession | null>(null);

  useEffect(() => {
    if (pin.trim().length >= 4) {
      setSavedSession(getSavedPlayerSession(pin));
    } else {
      setSavedSession(null);
    }
  }, [pin]);

  const handleJoin = async (e: React.FormEvent) => {
    e.preventDefault();
    const normalizedPin = pin.trim().toUpperCase();
    if (!normalizedPin || !displayName.trim()) {
      toast.error('Enter both Game PIN and your nickname');
      return;
    }

    setLoading(true);
    try {
      const res = await gameApi.joinByPin(normalizedPin, {
        displayName: displayName.trim(),
        avatarEmoji,
      });
      savePlayerSession({
        gameId: res.gameId,
        pin: res.pin,
        participantId: res.participantId,
        reconnectToken: res.reconnectToken,
        guestToken: res.guestToken,
        displayName: res.displayName,
        avatarEmoji: res.avatarEmoji,
      });
      toast.success(`Joined ${res.state.quizTitle}!`);
      navigate(`/play/${res.pin}`);
    } catch (err: any) {
      toast.error(err.response?.data?.message || 'Could not join game');
    } finally {
      setLoading(false);
    }
  };

  const handleResume = async () => {
    if (!savedSession) return;
    setLoading(true);
    try {
      await gameApi.reconnect(savedSession.pin, {
        participantId: savedSession.participantId,
        reconnectToken: savedSession.reconnectToken,
      });
      toast.success(`Session restored as ${savedSession.displayName}!`);
      navigate(`/play/${savedSession.pin}`);
    } catch (err: any) {
      toast.error(err.response?.data?.message || 'Previous session expired; join fresh');
      localStorage.removeItem(`quiz-arena-player-${savedSession.pin}`);
      setSavedSession(null);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />
      <main className="mx-auto max-w-md px-4 py-10">
        <div className="rounded-3xl border border-slate-200 bg-white p-7 shadow-sm">
          <p className="text-xs font-bold uppercase tracking-widest text-indigo-600">Player Arena</p>
          <h1 className="mt-1 text-2xl font-extrabold text-slate-900">Join Live Quiz</h1>
          <p className="mt-1 text-sm text-slate-600">Enter the 6-digit PIN from the classroom screen.</p>

          {savedSession && (
            <div className="mt-5 rounded-2xl border border-emerald-200 bg-emerald-50 p-4">
              <p className="text-xs font-bold text-emerald-800">Saved session found for PIN {savedSession.pin}</p>
              <p className="mt-0.5 text-sm text-emerald-900">
                {savedSession.avatarEmoji} <strong>{savedSession.displayName}</strong>
              </p>
              <button
                type="button"
                disabled={loading}
                onClick={handleResume}
                className="mt-3 inline-flex w-full items-center justify-center gap-2 rounded-xl bg-emerald-600 py-2.5 text-xs font-bold text-white hover:bg-emerald-700"
              >
                <RefreshCw className="h-3.5 w-3.5" /> Resume Saved Session
              </button>
            </div>
          )}

          <form onSubmit={handleJoin} className="mt-6 space-y-4">
            <div>
              <label className="block text-sm font-medium text-slate-700">Game PIN</label>
              <input
                type="text"
                maxLength={8}
                required
                value={pin}
                onChange={(e) => setPin(e.target.value.toUpperCase())}
                placeholder="482910"
                className="mt-1 w-full rounded-xl border border-slate-300 px-4 py-3 text-center text-2xl font-black tracking-[0.2em] text-slate-900 focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <div>
              <label className="block text-sm font-medium text-slate-700">Your Nickname</label>
              <input
                type="text"
                maxLength={40}
                required
                value={displayName}
                onChange={(e) => setDisplayName(e.target.value)}
                placeholder="e.g. Alex"
                className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <div>
              <label className="block text-sm font-medium text-slate-700">Pick Avatar</label>
              <div className="mt-2 grid grid-cols-8 gap-1.5">
                {AVATARS.map((emoji) => (
                  <button
                    key={emoji}
                    type="button"
                    onClick={() => setAvatarEmoji(emoji)}
                    className={`rounded-xl py-2 text-xl transition ${
                      avatarEmoji === emoji
                        ? 'bg-indigo-100 ring-2 ring-indigo-600'
                        : 'bg-slate-100 hover:bg-slate-200'
                    }`}
                  >
                    {emoji}
                  </button>
                ))}
              </div>
            </div>

            <button
              type="submit"
              disabled={loading}
              className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 py-3 text-sm font-bold text-white hover:bg-indigo-700 disabled:opacity-50"
            >
              {loading ? 'Joining...' : 'Enter Arena'} <ArrowRight className="h-4 w-4" />
            </button>
          </form>
        </div>
      </main>
    </div>
  );
};
