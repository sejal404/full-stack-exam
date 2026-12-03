import { Wifi, WifiOff } from 'lucide-react';

export const ConnectionStatus = ({ connected }: { connected: boolean }) => (
  <div
    className={`inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-semibold ${
      connected
        ? 'bg-emerald-100 text-emerald-800 border border-emerald-200'
        : 'bg-amber-100 text-amber-800 border border-amber-200'
    }`}
  >
    {connected ? <Wifi className="h-3.5 w-3.5" /> : <WifiOff className="h-3.5 w-3.5 animate-pulse" />}
    {connected ? 'Live Connected' : 'Reconnecting...'}
  </div>
);
