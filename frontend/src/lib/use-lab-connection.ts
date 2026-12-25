"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { encodeCommand, type ChatCommand } from "./lab-chat";
import { CURSOR_GONE, UPDATE, cursorMessage, message, parseFrame, type LabRecord } from "./lab-protocol";
import type { Author } from "./types";

const MAX_RETRY_DELAY = 10_000;

export type LabStatus = "connecting" | "live" | "reconnecting" | "ended" | "failed" | "removed" | "paused";

export type LabConnection = {
  status: LabStatus;
  role: "editor" | "viewer" | null;
  reason: "visitor" | "full" | "email" | "legacy" | null;
  blocked: string | null;
  manage: boolean;
  people: Author[];
  viewers: number;
  cursors: Record<string, { x: number; y: number }>;
  notice: string;
};

const INITIAL: LabConnection = {
  status: "connecting",
  role: null,
  reason: null,
  blocked: null,
  manage: false,
  people: [],
  viewers: 0,
  cursors: {},
  notice: "",
};

type ServerText =
  | { type: "ready"; role: "editor" | "viewer"; reason: LabConnection["reason"]; blocked?: string | null; manage?: boolean }
  | { type: "presence"; people: Author[]; viewers: number }
  | { type: "ended" }
  | { type: "removed" }
  | { type: "error"; message: string; code?: string };

export function socketAddress(base: string | null, labId: string): string {
  const origin = base ?? `${location.protocol === "https:" ? "wss" : "ws"}://${location.hostname}:8080`;
  return `${origin.replace(/\/$/, "")}/api/labs/${labId}/socket`;
}

export function useLabConnection(labId: string, socketBase: string | null, onEnded: () => void) {
  const [state, setState] = useState<LabConnection>(INITIAL);
  const [records, setRecords] = useState<LabRecord[]>([]);
  const socketRef = useRef<WebSocket | null>(null);
  const endedRef = useRef(onEnded);

  useEffect(() => {
    endedRef.current = onEnded;
  }, [onEnded]);

  useEffect(() => {
    let socket: WebSocket | null = null;
    let stopped = false;
    let retries = 0;
    let retryTimer: ReturnType<typeof setTimeout> | undefined;

    function onText(raw: string) {
      let data: ServerText;
      try {
        data = JSON.parse(raw);
      } catch {
        return;
      }
      if (data.type === "ready") {
        retries = 0;
        setState((current) => ({
          ...current,
          status: "live",
          role: data.role,
          reason: data.reason,
          blocked: data.blocked ?? null,
          manage: data.manage === true,
          notice: "",
        }));
      } else if (data.type === "presence") {
        setState((current) => ({ ...current, people: data.people, viewers: data.viewers }));
      } else if (data.type === "ended") {
        stopped = true;
        setState((current) => ({ ...current, status: "ended", cursors: {} }));
        endedRef.current();
      } else if (data.type === "removed") {
        stopped = true;
        setState((current) => ({ ...current, status: "removed", role: null, cursors: {}, people: [], viewers: 0 }));
      } else if (data.type === "error") {
        if (data.code === "paused") {
          stopped = true;
          setState((current) => ({ ...current, status: "paused", role: null, notice: data.message }));
          return;
        }
        if (data.message === "Laboratório não encontrado") {
          stopped = true;
          setState((current) => ({ ...current, status: "failed", notice: data.message }));
          return;
        }
        setState((current) => ({ ...current, notice: data.message }));
      }
    }

    function onBinary(bytes: Uint8Array) {
      const frame = parseFrame(bytes);
      if (frame.kind === "records") {
        setRecords((current) => {
          const last = current[current.length - 1]?.seq ?? 0;
          const fresh = frame.records.filter((record) => record.seq > last);
          return fresh.length > 0 ? [...current, ...fresh] : current;
        });
      } else if (frame.kind === "cursor") {
        setState((current) => ({ ...current, cursors: { ...current.cursors, [frame.id]: { x: frame.x, y: frame.y } } }));
      } else if (frame.kind === "cursor-gone") {
        setState((current) => {
          const cursors = { ...current.cursors };
          delete cursors[frame.id];
          return { ...current, cursors };
        });
      }
    }

    function connect() {
      setRecords([]);
      socket = new WebSocket(socketAddress(socketBase, labId));
      socket.binaryType = "arraybuffer";
      socketRef.current = socket;
      socket.onmessage = (event) => {
        if (typeof event.data === "string") {
          onText(event.data);
        } else {
          onBinary(new Uint8Array(event.data as ArrayBuffer));
        }
      };
      socket.onclose = () => {
        socketRef.current = null;
        if (stopped) {
          return;
        }
        setState((current) => ({ ...current, status: "reconnecting", cursors: {} }));
        const delay = Math.min(1000 * 2 ** retries, MAX_RETRY_DELAY);
        retries++;
        retryTimer = setTimeout(connect, delay);
      };
    }

    connect();
    return () => {
      stopped = true;
      clearTimeout(retryTimer);
      socket?.close();
    };
  }, [labId, socketBase]);

  const send = useCallback((command: ChatCommand) => {
    const socket = socketRef.current;
    if (socket?.readyState === WebSocket.OPEN) {
      socket.send(message(UPDATE, encodeCommand(command)));
    }
  }, []);

  const sendCursor = useCallback((x: number, y: number) => {
    const socket = socketRef.current;
    if (socket?.readyState === WebSocket.OPEN) {
      socket.send(cursorMessage(x, y));
    }
  }, []);

  const hideCursor = useCallback(() => {
    const socket = socketRef.current;
    if (socket?.readyState === WebSocket.OPEN) {
      socket.send(new Uint8Array([CURSOR_GONE]));
    }
  }, []);

  return { state, records, send, sendCursor, hideCursor };
}
