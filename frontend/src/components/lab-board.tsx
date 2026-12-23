"use client";

import { useCallback, useEffect, useRef, useState, useSyncExternalStore, type PointerEvent as ReactPointerEvent, type RefObject } from "react";
import type * as Y from "yjs";
import {
  BOARD_HEIGHT,
  BOARD_WIDTH,
  CARD_WIDTH,
  MAX_CARD_TEXT,
  editCard,
  extendStroke,
  moveCard,
  pathOf,
  removeCard,
  removeStroke,
  snapshot,
  startStroke,
  strokeNear,
  type BoardSnapshot,
  type Card,
} from "@/lib/lab-board";
import Formula from "./formula";
import { Icon } from "./icons";
import styles from "./lab.module.css";

export type Tool = "move" | "pen" | "eraser";

export type Zoom = "fit" | number;

export type BoardCursor = { id: string; name: string; tone: number; x: number; y: number };

type Props = {
  doc: Y.Doc;
  editable: boolean;
  tool: Tool;
  ink: string;
  me: string | null;
  zoom: Zoom;
  cursors?: BoardCursor[];
  names?: Record<string, string>;
  label: string;
  onPointer?: (x: number, y: number) => void;
  onLeave?: () => void;
  onScale?: (scale: number) => void;
  centerRef?: RefObject<(() => [number, number]) | null>;
  focusCard?: string | null;
  onFocused?: () => void;
};

const EMPTY: BoardSnapshot = { cards: [], strokes: [] };
const PEN_WIDTH = 4;
const MIN_STEP = 3;
const ERASER_REACH = 12;
const NARROW = 700;
const NARROW_SCALE = 0.55;

function useBoard(doc: Y.Doc): BoardSnapshot {
  const cache = useRef<{ doc: Y.Doc; board: BoardSnapshot } | null>(null);
  const subscribe = useCallback(
    (notify: () => void) => {
      let frame = 0;
      const onUpdate = () => {
        cache.current = null;
        if (!frame) {
          frame = requestAnimationFrame(() => {
            frame = 0;
            notify();
          });
        }
      };
      doc.on("update", onUpdate);
      return () => {
        cancelAnimationFrame(frame);
        doc.off("update", onUpdate);
      };
    },
    [doc],
  );
  return useSyncExternalStore(
    subscribe,
    () => {
      if (cache.current?.doc !== doc) {
        cache.current = { doc, board: snapshot(doc) };
      }
      return cache.current.board;
    },
    () => EMPTY,
  );
}

export function LabBoard({ doc, editable, tool, ink, me, zoom, cursors = [], names = {}, label, onPointer, onLeave, onScale, centerRef, focusCard, onFocused }: Props) {
  const board = useBoard(doc);
  const viewportRef = useRef<HTMLDivElement>(null);
  const layerRef = useRef<HTMLDivElement>(null);
  const [fit, setFit] = useState(0.5);
  const drawing = useRef<{ id: string; last: [number, number]; queue: number[]; frame: number } | null>(null);
  const scale = zoom === "fit" ? fit : zoom;

  useEffect(() => {
    const viewport = viewportRef.current;
    if (!viewport) {
      return;
    }
    let centered = false;
    const observer = new ResizeObserver(() => {
      const width = viewport.clientWidth;
      const height = viewport.clientHeight;
      const next = width < NARROW ? NARROW_SCALE : Math.max(0.2, Math.min(width / BOARD_WIDTH, height > 0 ? height / BOARD_HEIGHT : 1, 1.2));
      setFit(next);
      if (!centered && width > 0) {
        centered = true;
        requestAnimationFrame(() => {
          viewport.scrollLeft = Math.max(0, (BOARD_WIDTH * next - width) / 2);
          viewport.scrollTop = Math.max(0, (BOARD_HEIGHT * next - height) / 2);
        });
      }
    });
    observer.observe(viewport);
    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    onScale?.(scale);
    if (centerRef) {
      centerRef.current = () => {
        const viewport = viewportRef.current;
        if (!viewport) {
          return [BOARD_WIDTH / 2, BOARD_HEIGHT / 2];
        }
        const width = Math.min(viewport.clientWidth, BOARD_WIDTH * scale);
        const height = Math.min(viewport.clientHeight, BOARD_HEIGHT * scale);
        return [(viewport.scrollLeft + width / 2) / scale, (viewport.scrollTop + height / 2) / scale];
      };
    }
  }, [scale, onScale, centerRef]);

  function toBoard(event: { clientX: number; clientY: number }): [number, number] {
    const rect = layerRef.current?.getBoundingClientRect();
    if (!rect) {
      return [0, 0];
    }
    return [(event.clientX - rect.left) / scale, (event.clientY - rect.top) / scale];
  }

  function erase(x: number, y: number) {
    const target = strokeNear(snapshot(doc).strokes, x, y, ERASER_REACH);
    if (target) {
      removeStroke(doc, target.id);
    }
  }

  function onPointerDown(event: ReactPointerEvent<HTMLDivElement>) {
    if (!editable || !me || tool === "move" || event.button !== 0 || event.target !== event.currentTarget) {
      return;
    }
    event.currentTarget.setPointerCapture(event.pointerId);
    const [x, y] = toBoard(event);
    if (tool === "eraser") {
      erase(x, y);
      return;
    }
    drawing.current = { id: startStroke(doc, ink, PEN_WIDTH, me, x, y), last: [x, y], queue: [], frame: 0 };
  }

  function onPointerMove(event: ReactPointerEvent<HTMLDivElement>) {
    const [x, y] = toBoard(event);
    onPointer?.(x, y);
    if (tool === "eraser" && event.buttons === 1 && editable) {
      erase(x, y);
      return;
    }
    const stroke = drawing.current;
    if (!stroke) {
      return;
    }
    const [lastX, lastY] = stroke.last;
    if (Math.hypot(x - lastX, y - lastY) < MIN_STEP) {
      return;
    }
    stroke.last = [x, y];
    stroke.queue.push(Math.round(x), Math.round(y));
    stroke.frame ||= requestAnimationFrame(() => {
      stroke.frame = 0;
      const points = stroke.queue.splice(0);
      extendStroke(doc, stroke.id, points);
    });
  }

  function onPointerUp() {
    const stroke = drawing.current;
    if (stroke) {
      cancelAnimationFrame(stroke.frame);
      extendStroke(doc, stroke.id, stroke.queue.splice(0));
      drawing.current = null;
    }
  }

  return (
    <div ref={viewportRef} className={styles.viewport} data-tool={editable ? tool : "move"} role="region" aria-label={label}>
      <div className={styles.surface} style={{ width: BOARD_WIDTH * scale, height: BOARD_HEIGHT * scale }}>
        <div
          ref={layerRef}
          className={styles.layer}
          style={{ width: BOARD_WIDTH, height: BOARD_HEIGHT, transform: `scale(${scale})` }}
          onPointerDown={onPointerDown}
          onPointerMove={onPointerMove}
          onPointerUp={onPointerUp}
          onPointerCancel={onPointerUp}
          onPointerLeave={() => onLeave?.()}
        >
          <svg className={styles.ink} viewBox={`0 0 ${BOARD_WIDTH} ${BOARD_HEIGHT}`} aria-hidden="true">
            {board.strokes.map((stroke) => (
              <path key={stroke.id} d={pathOf(stroke.points)} stroke={stroke.color} strokeWidth={stroke.width} />
            ))}
          </svg>
          {board.cards.map((card) => (
            <BoardCard
              key={card.id}
              card={card}
              doc={doc}
              editable={editable && tool === "move"}
              author={names[card.by]}
              scale={scale}
              focus={focusCard === card.id}
              onFocused={onFocused}
            />
          ))}
          {cursors.map((cursor) => (
            <span
              key={cursor.id}
              className={styles.cursor}
              data-tone={cursor.tone}
              style={{ transform: `translate(${cursor.x}px, ${cursor.y}px) scale(${1 / scale})` }}
              aria-hidden="true"
            >
              <svg viewBox="0 0 16 16" width="16" height="16">
                <path d="M1 1l5.5 13 2-5.5 5.5-2z" />
              </svg>
              <span>{cursor.name}</span>
            </span>
          ))}
        </div>
      </div>
    </div>
  );
}

function useCardText(doc: Y.Doc, card: Card): [string, (value: string) => void] {
  const [draft, setDraft] = useState(card.text);
  const [seen, setSeen] = useState(card.text);
  if (card.text !== seen) {
    setSeen(card.text);
    setDraft(card.text);
  }
  function change(value: string) {
    const next = value.slice(0, MAX_CARD_TEXT);
    setDraft(next);
    editCard(doc, card.id, next);
  }
  return [draft, change];
}

type CardProps = { card: Card; doc: Y.Doc; editable: boolean; author?: string; scale: number; focus: boolean; onFocused?: () => void };

function BoardCard({ card, doc, editable, author, scale, focus, onFocused }: CardProps) {
  const drag = useRef<{ x: number; y: number; left: number; top: number } | null>(null);
  const fieldRef = useRef<HTMLInputElement & HTMLTextAreaElement>(null);

  useEffect(() => {
    const field = fieldRef.current;
    if (!focus || !editable || !field) {
      return;
    }
    field.focus({ preventScroll: false });
    field.select();
    onFocused?.();
  }, [focus, editable, onFocused]);
  const [text, setText] = useCardText(doc, card);
  const kind = card.kind === "formula" ? "Fórmula" : "Nota";

  function onDragStart(event: ReactPointerEvent<HTMLElement>) {
    if (!editable || event.button !== 0) {
      return;
    }
    event.currentTarget.setPointerCapture(event.pointerId);
    drag.current = { x: event.clientX, y: event.clientY, left: card.x, top: card.y };
  }

  function onDragMove(event: ReactPointerEvent<HTMLElement>) {
    const start = drag.current;
    if (start) {
      moveCard(doc, card.id, start.left + (event.clientX - start.x) / scale, start.top + (event.clientY - start.y) / scale);
    }
  }

  return (
    <article
      className={styles.card}
      data-kind={card.kind}
      style={{ left: card.x, top: card.y, width: CARD_WIDTH }}
      aria-label={`${kind}${author ? ` de ${author}` : ""}`}
    >
      <header
        className={styles.cardHead}
        data-draggable={editable ? "" : undefined}
        onPointerDown={onDragStart}
        onPointerMove={onDragMove}
        onPointerUp={() => (drag.current = null)}
        onPointerCancel={() => (drag.current = null)}
      >
        <span>
          {kind}
          {author && <small> · {author}</small>}
        </span>
        {editable && (
          <button type="button" aria-label={`Apagar ${kind.toLowerCase()}`} onClick={() => removeCard(doc, card.id)}>
            <Icon name="close" />
          </button>
        )}
      </header>
      {card.kind === "formula" ? (
        <div className={styles.formula}>
          {text.trim() ? <Formula value={text} display /> : <span className={styles.placeholder}>Fórmula vazia</span>}
          {editable && (
            <input
              ref={fieldRef}
              value={text}
              maxLength={MAX_CARD_TEXT}
              onChange={(event) => setText(event.target.value)}
              aria-label="Fórmula em LaTeX"
              placeholder="E = mc^2"
              spellCheck={false}
            />
          )}
        </div>
      ) : editable ? (
        <textarea
          ref={fieldRef}
          className={styles.note}
          value={text}
          maxLength={MAX_CARD_TEXT}
          rows={4}
          onChange={(event) => setText(event.target.value)}
          aria-label="Texto da nota"
          placeholder="Escreva uma ideia..."
        />
      ) : (
        <p className={styles.note}>{card.text || <span className={styles.placeholder}>Nota vazia</span>}</p>
      )}
    </article>
  );
}
