import { useEffect, useRef, useState } from 'react';
import SockJS from 'sockjs-client';
import { Client } from '@stomp/stompjs';
import type { AnswerAck, GameStateSnapshot } from '../../shared/types/models';

interface UseGameSocketOptions {
  gameId?: string;
  pin?: string;
  participantId?: string;
  token?: string | null;
  onState: (snapshot: GameStateSnapshot) => void;
  onAck?: (ack: AnswerAck) => void;
  onParticipantEvent?: (event: any) => void;
}

export const useGameSocket = ({
  gameId,
  pin,
  participantId,
  token,
  onState,
  onAck,
  onParticipantEvent,
}: UseGameSocketOptions) => {
  const clientRef = useRef<Client | null>(null);
  const [connected, setConnected] = useState(false);

  const onStateRef = useRef(onState);
  const onAckRef = useRef(onAck);
  const onParticipantRef = useRef(onParticipantEvent);

  useEffect(() => {
    onStateRef.current = onState;
    onAckRef.current = onAck;
    onParticipantRef.current = onParticipantEvent;
  }, [onState, onAck, onParticipantEvent]);

  useEffect(() => {
    if (!gameId && !pin) return;

    const baseWsUrl = import.meta.env.VITE_WS_URL || window.location.origin;
    const wsUrl = token ? `${baseWsUrl}/ws?token=${encodeURIComponent(token)}` : `${baseWsUrl}/ws`;

    const client = new Client({
      webSocketFactory: () => new SockJS(wsUrl) as any,
      reconnectDelay: 2000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        setConnected(true);
        const stateTopic = gameId ? `/topic/games/${gameId}/state` : `/topic/games/pin/${pin}/state`;
        client.subscribe(stateTopic, (msg) => {
          onStateRef.current(JSON.parse(msg.body));
        });

        const partTopic = gameId
          ? `/topic/games/${gameId}/participants`
          : `/topic/games/pin/${pin}/participants`;
        client.subscribe(partTopic, (msg) => {
          onParticipantRef.current?.(JSON.parse(msg.body));
        });

        if (gameId && participantId) {
          client.subscribe(`/topic/games/${gameId}/participant/${participantId}`, (msg) => {
            onAckRef.current?.(JSON.parse(msg.body));
          });
        }
      },
      onDisconnect: () => setConnected(false),
      onWebSocketClose: () => setConnected(false),
      onStompError: () => setConnected(false),
      debug: () => {},
    });

    client.activate();
    clientRef.current = client;

    return () => {
      setConnected(false);
      client.deactivate();
    };
  }, [gameId, pin, participantId, token]);

  const sendAnswer = (
    targetGameId: string,
    payload: { participantId: string; questionId: string; optionId?: string; textAnswer?: string }
  ): boolean => {
    if (!clientRef.current?.connected) return false;
    clientRef.current.publish({
      destination: `/app/games/${targetGameId}/answer`,
      body: JSON.stringify(payload),
    });
    return true;
  };

  return { connected, sendAnswer };
};
