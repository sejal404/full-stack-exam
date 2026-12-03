import { useEffect, useState } from 'react';

export const useServerCountdown = (serverTimeMs?: number, phaseDeadlineMs?: number | null) => {
  const [remainingSeconds, setRemainingSeconds] = useState(0);

  useEffect(() => {
    if (!phaseDeadlineMs || !serverTimeMs) {
      setRemainingSeconds(0);
      return;
    }

    const clockOffsetMs = serverTimeMs - Date.now();

    const update = () => {
      const approxServerNow = Date.now() + clockOffsetMs;
      const msLeft = Math.max(0, phaseDeadlineMs - approxServerNow);
      setRemainingSeconds(Math.ceil(msLeft / 1000));
    };

    update();
    const timer = setInterval(update, 200);
    return () => clearInterval(timer);
  }, [serverTimeMs, phaseDeadlineMs]);

  return remainingSeconds;
};
