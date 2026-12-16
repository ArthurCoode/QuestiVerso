"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import * as Y from "yjs";
import { CURSOR_GONE, UPDATE, cursorMessage, message, parseFrame } from "./lab-protocol";
import type { Author } from "./types";

const REMOTE = Symbol("remote");
const FLUSH_DELAY = 60;
const MAX_MESSAGE = 60_000;
const MAX_RETRY_DELAY = 10_000;

export type LabStatus = "connecting" | "live" | "reconnecting" | "ended" | "failed" | "removed";

export type LabConnection = {
  status: LabStatus;
  role: "editor" | "viewer" | null;
  reason: "visitor" | "full" | null;
  people: Author[];
  viewers: number;
  cursors: Record<string, { x: number; y: number }>;
  notice: string;
};

const INITIAL: LabConnection = {
  status: "connecting",
  role: null,
  reason: null,
  people: [],
  viewers: 0,
  cursors: {},
  notice: "",
};

type ServerText =
  | { type: "ready"; role: "editor" | "viewer"; reason: "visitor" | "full" | null }
  | { type: "presence"; people: Author[]; viewers: number }
  | { type: "ended" }
  | { type: "removed" }
  | { type: "error"; message: string; code?: string };

export function socketAddress(base: string | null, labId: string): string {
  const origin = base ?? `${location.protocol === "https:" ? "wss" : "ws"}://${location.hostname}:8080`;
  return `${origin.replace(/\/$/, "")}/api/labs/${labId}/socket`;
}

export function useLabConnection(labId: string, socketBase: string | null, doc: Y.Doc, onEnded: () => void) {
  const [state, setState] = useState<LabConnection>(INITIAL);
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
    let flushTimer: ReturnType<typeof setTimeout> | undefined;
    let editor = false;
    let full = false;
    let serverUpdates: Uint8Array[] = [];
    let pending: Uint8Array[] = [];

    function send(bytes: Uint8Array<ArrayBuffer>) {
      if (socket?.readyState === WebSocket.OPEN) {
        socket.send(bytes);
      }
    }

    function flush() {
      flushTimer = undefined;
      const updates = pending;
      pending = [];
      if (!editor || full || updates.length === 0 || socket?.readyState !== WebSocket.OPEN) {
        return;
      }
      const merged = Y.mergeUpdates(updates);
      const batches = merged.byteLength <= MAX_MESSAGE ? [merged] : updates.filter((update) => update.byteLength <= MAX_MESSAGE);
      batches.forEach((update) => send(message(UPDATE, update)));
    }

    function onLocalUpdate(update: Uint8Array, origin: unknown) {
      if (origin === REMOTE) {
        return;
      }
      pending.push(update);
      flushTimer ??= setTimeout(flush, FLUSH_DELAY);
    }

    function catchUp() {
      const known = serverUpdates.length > 0 ? Y.encodeStateVectorFromUpdate(Y.mergeUpdates(serverUpdates)) : undefined;
      const missing = Y.encodeStateAsUpdate(doc, known);
      if (missing.byteLength > 2) {
        pending.push(missing);
        flush();
      }
    }

    function onText(raw: string) {
      let data: ServerText;
      try {
        data = JSON.parse(raw);
      } catch {
        return;
      }
      if (data.type === "ready") {
        retries = 0;
        editor = data.role === "editor";
        setState((current) => ({ ...current, status: "live", role: data.role, reason: data.reason, notice: "" }));
        if (editor) {
          catchUp();
        }
      } else if (data.type === "presence") {
        setState((current) => ({ ...current, people: data.people, viewers: data.viewers }));
      } else if (data.type === "ended") {
        stopped = true;
        setState((current) => ({ ...current, status: "ended", cursors: {} }));
        endedRef.current();
      } else if (data.type === "removed") {
        stopped = true;
        editor = false;
        setState((current) => ({ ...current, status: "removed", role: null, cursors: {}, people: [], viewers: 0 }));
      } else if (data.type === "error") {
        if (data.code === "full") {
          full = true;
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
        Y.transact(
          doc,
          () => {
            frame.records.forEach((record) => {
              serverUpdates.push(record.payload);
              Y.applyUpdate(doc, record.payload, REMOTE);
            });
          },
          REMOTE,
        );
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
      serverUpdates = [];
      editor = false;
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

    doc.on("update", onLocalUpdate);
    connect();
    return () => {
      stopped = true;
      doc.off("update", onLocalUpdate);
      clearTimeout(retryTimer);
      clearTimeout(flushTimer);
      socket?.close();
    };
  }, [doc, labId, socketBase]);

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

  return { state, sendCursor, hideCursor };
}
