"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import * as Y from "yjs";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { chatSnapshot, pinMessage, removeMessage, sendMessage, toggleThink, type ChatMessage, type ChatSnapshot } from "@/lib/lab-chat";
import { loginPath } from "@/lib/params";
import { canModerate, type CurrentUser, type Lab, type ReportSubject } from "@/lib/types";
import { useLabConnection } from "@/lib/use-lab-connection";
import { useLabPeople } from "@/lib/use-lab-people";
import { ActionMenu, type Action } from "./action-menu";
import { ConfirmDialog } from "./confirm-dialog";
import { ChatComposer, LabChat, nameOf } from "./lab-chat";
import { LabHeader } from "./lab-header";
import { PeopleSheet, RevertSheet } from "./lab-moderation";
import { ReportDialog } from "./report-dialog";
import styles from "./lab.module.css";

type Props = { lab: Lab; user: CurrentUser | null; socketBase: string | null };

const TONES = 5;

export function answerHrefOf(lab: Lab) {
  return (message: ChatMessage) => `/quest/${lab.quest.id}?rascunho=${encodeURIComponent(message.text)}`;
}

function useChat(doc: Y.Doc): ChatSnapshot {
  const [chat, setChat] = useState<ChatSnapshot>(() => chatSnapshot(doc));
  useEffect(() => {
    const sync = () => setChat(chatSnapshot(doc));
    doc.on("update", sync);
    sync();
    return () => doc.off("update", sync);
  }, [doc]);
  return chat;
}

export function LiveLab({ lab, user, socketBase }: Props) {
  const router = useRouter();
  const [doc] = useState(() => new Y.Doc());
  const chat = useChat(doc);
  const [replyTo, setReplyTo] = useState<string | null>(null);
  const [focusKey, setFocusKey] = useState(0);
  const [ending, setEnding] = useState(false);
  const [panel, setPanel] = useState<"revert" | "people" | null>(null);
  const [reporting, setReporting] = useState<ReportSubject | null>(null);
  const [said, setSaid] = useState("");
  const onEnded = useCallback(() => router.refresh(), [router]);
  const { state, sendCursor, hideCursor } = useLabConnection(lab.id, socketBase, doc, onEnded);
  const editable = state.status === "live" && state.role === "editor" && user !== null;
  const isHost = user?.id === lab.host.id;
  const canManage = isHost || canModerate(user);
  const removed = state.status === "removed";
  const options: Action[] = [
    ...(canManage && !removed
      ? [
          { label: "Voltar a conversa", icon: "rewind" as const, onSelect: () => setPanel("revert") },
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

  const people = useLabPeople(lab, state.people);

  const typing = Object.keys(state.cursors)
    .filter((id) => id !== user?.id && people[id])
    .map((id) => nameOf(people, id));

  const replying = replyTo ? chat.messages.find((message) => message.id === replyTo) : undefined;

  function done(text: string) {
    setPanel(null);
    setSaid(text);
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

      {chat.legacy ? (
        <p className={styles.status}>Este laboratório começou no quadro antigo, que não existe mais. Abra um laboratório novo para conversar.</p>
      ) : (
        <LabChat
          chat={chat}
          people={people}
          hostId={lab.host.id}
          me={user?.id ?? null}
          label="Conversa do laboratório"
          canAct={editable}
          canManage={editable && canManage}
          typing={typing}
          answerHref={editable ? answerHrefOf(lab) : undefined}
          actions={{
            onThink: (id) => user && toggleThink(doc, id, user.id),
            onReply: (id) => {
              setReplyTo(id);
              setFocusKey((key) => key + 1);
            },
            onPin: (id) => pinMessage(doc, id),
            onRemove: (id) => {
              removeMessage(doc, id);
              if (replyTo === id) {
                setReplyTo(null);
              }
            },
          }}
        />
      )}

      <p role="status" className={styles.status}>
        {status}
      </p>

      {editable && !chat.legacy ? (
        <ChatComposer
          focusKey={focusKey}
          replyingTo={replying ? { name: nameOf(people, replying.by), text: replying.text } : null}
          onCancelReply={() => setReplyTo(null)}
          onSend={(text) => {
            if (user) {
              sendMessage(doc, user.id, text, replying ? replying.id : null);
              setReplyTo(null);
            }
          }}
          onTyping={(now) => (now ? sendCursor(1, 1) : hideCursor())}
        />
      ) : (
        <p className={styles.watching}>
          {removed ? (
            "Você foi removido deste laboratório."
          ) : state.reason === "full" ? (
            "A sala chegou ao limite de pessoas conversando. Você está assistindo."
          ) : user ? (
            state.status === "live" ? "Você está assistindo." : null
          ) : (
            <>
              Você está assistindo. <Link href={loginPath(`/lab/${lab.id}`)}>Entre</Link> para participar da conversa.
            </>
          )}
        </p>
      )}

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
        text="Ninguém mais poderá escrever na conversa. Tudo o que aconteceu vira um replay que qualquer pessoa pode assistir."
        confirmLabel="Encerrar"
        pendingLabel="Encerrando..."
        onConfirm={end}
        onClose={() => setEnding(false)}
      />
    </div>
  );
}

export function tone(id: string): number {
  let hash = 0;
  for (const char of id) {
    hash = (hash * 31 + (char.codePointAt(0) ?? 0)) | 0;
  }
  return Math.abs(hash) % TONES;
}
