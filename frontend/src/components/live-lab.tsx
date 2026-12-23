"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import * as Y from "yjs";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { BOARD_HEIGHT, BOARD_WIDTH, CARD_WIDTH, INKS, LOCAL, addCard, cardsOf, strokesOf, type CardKind } from "@/lib/lab-board";
import { loginPath } from "@/lib/params";
import { canModerate, type CurrentUser, type Lab, type ReportSubject } from "@/lib/types";
import { useLabConnection } from "@/lib/use-lab-connection";
import { ActionMenu, type Action } from "./action-menu";
import { ConfirmDialog } from "./confirm-dialog";
import { LabBoard, type BoardCursor, type Tool, type Zoom } from "./lab-board";
import { LabHeader } from "./lab-header";
import { PeopleSheet, RevertSheet } from "./lab-moderation";
import { ReportDialog } from "./report-dialog";
import { Icon, type IconName } from "./icons";
import styles from "./lab.module.css";

const CURSOR_EVERY = 50;
const ZOOMS = [0.35, 0.5, 0.75, 1, 1.25];

type Props = { lab: Lab; user: CurrentUser | null; socketBase: string | null };

export function LiveLab({ lab, user, socketBase }: Props) {
  const router = useRouter();
  const [doc] = useState(() => new Y.Doc());
  const [history] = useState(
    () => new Y.UndoManager([cardsOf(doc), strokesOf(doc)], { trackedOrigins: new Set([LOCAL]), captureTimeout: 400 }),
  );
  const [stacks, setStacks] = useState({ undo: false, redo: false });
  const [tool, setTool] = useState<Tool>("move");
  const [focusCard, setFocusCard] = useState<string | null>(null);
  const clearFocusCard = useCallback(() => setFocusCard(null), []);
  const [ink, setInk] = useState<string>(INKS[1]);
  const [zoom, setZoom] = useState<Zoom>("fit");
  const [scale, setScale] = useState(1);
  const [ending, setEnding] = useState(false);
  const [panel, setPanel] = useState<"revert" | "people" | null>(null);
  const [reporting, setReporting] = useState<ReportSubject | null>(null);
  const [said, setSaid] = useState("");
  const placed = useRef(0);
  const center = useRef<(() => [number, number]) | null>(null);
  const lastCursor = useRef(0);
  const onEnded = useCallback(() => router.refresh(), [router]);
  const { state, sendCursor, hideCursor } = useLabConnection(lab.id, socketBase, doc, onEnded);
  const editable = state.status === "live" && state.role === "editor" && user !== null;
  const isHost = user?.id === lab.host.id;
  const canManage = isHost || canModerate(user);
  const removed = state.status === "removed";
  const options: Action[] = [
    ...(canManage && !removed
      ? [
          { label: "Voltar o quadro", icon: "rewind" as const, onSelect: () => setPanel("revert") },
          { label: "Remover pessoas", icon: "block" as const, onSelect: () => setPanel("people") },
        ]
      : []),
    ...(user && !isHost
      ? [
          {
            label: "Denunciar laboratório",
            icon: "flag" as const,
            danger: true,
            onSelect: () => setReporting({ type: "lab", id: lab.id, label: lab.title ?? lab.quest.title }),
          },
        ]
      : []),
  ];

  function done(text: string) {
    setPanel(null);
    setSaid(text);
  }

  useEffect(() => {
    const sync = () => setStacks({ undo: history.canUndo(), redo: history.canRedo() });
    history.on("stack-item-added", sync);
    history.on("stack-item-popped", sync);
    history.on("stack-cleared", sync);
    return () => {
      history.off("stack-item-added", sync);
      history.off("stack-item-popped", sync);
      history.off("stack-cleared", sync);
    };
  }, [history]);

  useEffect(() => {
    if (!editable) {
      return;
    }
    function onKey(event: KeyboardEvent) {
      const target = event.target as HTMLElement | null;
      if (target?.closest("input, textarea") || !(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== "z") {
        return;
      }
      event.preventDefault();
      if (event.shiftKey) {
        history.redo();
      } else {
        history.undo();
      }
    }
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [editable, history]);

  const names = useMemo(() => {
    const known: Record<string, string> = {};
    [...lab.people, ...state.people].forEach((person) => (known[person.id] = person.displayName));
    return known;
  }, [lab.people, state.people]);

  const cursors: BoardCursor[] = Object.entries(state.cursors).flatMap(([id, point]) => {
    const name = names[id];
    return id !== user?.id && name ? [{ id, name, tone: tone(id), ...point }] : [];
  });

  function place(kind: CardKind) {
    if (!user) {
      return;
    }
    const step = (placed.current++ % 6) * 24;
    const [centerX, centerY] = center.current?.() ?? [BOARD_WIDTH / 2, BOARD_HEIGHT / 2];
    const x = centerX - CARD_WIDTH / 2 + (Math.random() - 0.5) * 160 + step;
    const y = centerY - 110 + (Math.random() - 0.5) * 120 + step;
    setFocusCard(addCard(doc, kind, x, y, user.id, kind === "formula" ? "a^2 + b^2 = c^2" : ""));
    setTool("move");
  }

  function pointer(x: number, y: number) {
    const now = performance.now();
    if (editable && now - lastCursor.current >= CURSOR_EVERY) {
      lastCursor.current = now;
      sendCursor(x, y);
    }
  }

  function zoomBy(direction: 1 | -1) {
    const current = zoom === "fit" ? scale : zoom;
    const next = direction > 0 ? ZOOMS.find((value) => value > current + 0.01) : [...ZOOMS].reverse().find((value) => value < current - 0.01);
    setZoom(next ?? current);
  }

  async function end(): Promise<string | null> {
    try {
      await apiSend("POST", `/api/labs/${lab.id}/end`);
      setEnding(false);
      router.refresh();
      return null;
    } catch (error) {
      return error instanceof ApiError ? error.message : "Não foi possível encerrar o laboratório.";
    }
  }

  const status =
    state.status === "connecting"
      ? "Conectando ao laboratório..."
      : state.status === "reconnecting"
        ? "Conexão perdida. Tentando de novo..."
        : state.status === "ended"
          ? "O laboratório foi encerrado. Abrindo o replay..."
          : removed
            ? "Quem abriu o laboratório removeu você. Você não pode mais entrar nesta sala."
            : state.notice || said;

  return (
    <div className={styles.lab}>
      <LabHeader lab={lab} state="live">
        <ul className={styles.presence} aria-label="Quem está no laboratório">
          {state.people.slice(0, 5).map((person) => (
            <li key={person.id} data-tone={tone(person.id)} title={person.displayName}>
              {person.displayName.charAt(0).toUpperCase()}
              <span className="visually-hidden">{person.displayName}</span>
            </li>
          ))}
          {state.people.length > 5 && <li className={styles.more}>+{state.people.length - 5}</li>}
        </ul>
        {state.viewers > 0 && <p className={styles.viewers}>{state.viewers === 1 ? "1 assistindo" : `${state.viewers} assistindo`}</p>}
        {canManage && !removed && (
          <button type="button" className={styles.end} onClick={() => setEnding(true)}>
            Encerrar
          </button>
        )}
        {options.length > 0 && <ActionMenu label="Opções do laboratório" actions={options} />}
      </LabHeader>

      {editable ? (
        <div className={styles.toolbar} role="toolbar" aria-label="Ferramentas do quadro">
          <div className={styles.group}>
            <ToolButton icon="move" label="Mover" active={tool === "move"} onClick={() => setTool("move")} />
            <ToolButton icon="pen" label="Caneta" active={tool === "pen"} onClick={() => setTool("pen")} />
            <ToolButton icon="eraser" label="Borracha" active={tool === "eraser"} onClick={() => setTool("eraser")} />
          </div>
          {tool === "pen" && (
            <div className={styles.group} aria-label="Cor da caneta" role="group">
              {INKS.map((color, index) => (
                <button
                  key={color}
                  type="button"
                  className={styles.swatch}
                  style={{ color }}
                  aria-label={`Tinta ${index + 1}`}
                  aria-pressed={ink === color}
                  onClick={() => setInk(color)}
                />
              ))}
            </div>
          )}
          <div className={styles.group}>
            <ToolButton icon="text" label="Nova nota" onClick={() => place("text")} />
            <ToolButton icon="formula" label="Nova fórmula" onClick={() => place("formula")} />
          </div>
          <div className={styles.group}>
            <ToolButton icon="undo" label="Desfazer" disabled={!stacks.undo} onClick={() => history.undo()} />
            <ToolButton icon="redo" label="Refazer" disabled={!stacks.redo} onClick={() => history.redo()} />
          </div>
          <ZoomControls onZoom={zoomBy} onFit={() => setZoom("fit")} />
        </div>
      ) : (
        <div className={styles.toolbar}>
          <p className={styles.watching}>
            {removed ? (
              "Você foi removido deste laboratório."
            ) : state.reason === "full" ? (
              "A sala chegou ao limite de pessoas editando. Você está assistindo."
            ) : user ? (
              "Você está assistindo."
            ) : (
              <>
                Você está assistindo. <Link href={loginPath(`/lab/${lab.id}`)}>Entre</Link> para escrever e desenhar no quadro.
              </>
            )}
          </p>
          <ZoomControls onZoom={zoomBy} onFit={() => setZoom("fit")} />
        </div>
      )}

      <LabBoard
        doc={doc}
        editable={editable}
        tool={tool}
        ink={ink}
        me={user?.id ?? null}
        zoom={zoom}
        cursors={cursors}
        names={names}
        label="Quadro do laboratório"
        onPointer={pointer}
        onLeave={editable ? hideCursor : undefined}
        onScale={setScale}
        centerRef={center}
        focusCard={focusCard}
        onFocused={clearFocusCard}
      />

      <p role="status" className={styles.status}>
        {status}
      </p>

      {canManage && user && (
        <>
          <RevertSheet lab={lab} open={panel === "revert"} onClose={() => setPanel(null)} onDone={done} />
          <PeopleSheet lab={lab} people={state.people} me={user.id} open={panel === "people"} onClose={() => setPanel(null)} onDone={done} />
        </>
      )}

      <ReportDialog subject={reporting} onClose={() => setReporting(null)} />

      <ConfirmDialog
        open={ending}
        title="Encerrar o laboratório?"
        text="Ninguém mais poderá editar o quadro. Tudo o que aconteceu vira um replay que qualquer pessoa pode assistir."
        confirmLabel="Encerrar"
        pendingLabel="Encerrando..."
        onConfirm={end}
        onClose={() => setEnding(false)}
      />
    </div>
  );
}

function ToolButton({ icon, label, active, disabled, onClick }: { icon: IconName; label: string; active?: boolean; disabled?: boolean; onClick: () => void }) {
  return (
    <button
      type="button"
      className={styles.tool}
      aria-label={label}
      title={label}
      aria-pressed={active === undefined ? undefined : active}
      disabled={disabled}
      onClick={onClick}
    >
      <Icon name={icon} />
    </button>
  );
}

export function ZoomControls({ onZoom, onFit }: { onZoom: (direction: 1 | -1) => void; onFit: () => void }) {
  return (
    <div className={styles.group}>
      <ToolButton icon="minus" label="Diminuir zoom" onClick={() => onZoom(-1)} />
      <ToolButton icon="fit" label="Ajustar à tela" onClick={onFit} />
      <ToolButton icon="plus" label="Aumentar zoom" onClick={() => onZoom(1)} />
    </div>
  );
}

export function tone(id: string): number {
  let hash = 0;
  for (const char of id) {
    hash = (hash * 31 + (char.codePointAt(0) ?? 0)) | 0;
  }
  return Math.abs(hash) % INKS.length;
}
