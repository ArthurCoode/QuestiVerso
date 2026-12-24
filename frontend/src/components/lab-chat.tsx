"use client";

import Link from "next/link";
import { useEffect, useLayoutEffect, useRef, useState, type KeyboardEvent } from "react";
import { MAX_MESSAGE_TEXT, type ChatMessage, type ChatSnapshot } from "@/lib/lab-chat";
import type { Author } from "@/lib/types";
import { Avatar } from "./avatar";
import { Icon } from "./icons";
import { RichText } from "./rich-text";
import styles from "./lab-chat.module.css";

const NEAR_BOTTOM = 120;

type Actions = {
  onThink: (id: string) => void;
  onReply: (id: string) => void;
  onPin: (id: string | null) => void;
  onRemove: (id: string) => void;
};

type Props = {
  chat: ChatSnapshot;
  people: Record<string, Author>;
  hostId: string;
  me: string | null;
  label: string;
  canAct?: boolean;
  canManage?: boolean;
  typing?: string[];
  answerHref?: (message: ChatMessage) => string;
  empty?: string;
  actions?: Actions;
};

export function nameOf(people: Record<string, Author>, id: string): string {
  return people[id]?.displayName ?? "Alguém";
}

function hourOf(at: number): string {
  return at > 0 ? new Date(at).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" }) : "";
}

export function LabChat({ chat, people, hostId, me, label, canAct = false, canManage = false, typing = [], answerHref, empty, actions }: Props) {
  const listRef = useRef<HTMLDivElement>(null);
  const stuck = useRef(true);
  const byId = new Map(chat.messages.map((message) => [message.id, message]));
  const pinned = chat.pinned ? byId.get(chat.pinned) : undefined;
  const count = chat.messages.length;

  useLayoutEffect(() => {
    const list = listRef.current;
    if (list && stuck.current) {
      list.scrollTop = list.scrollHeight;
    }
  }, [count, typing.length]);

  return (
    <section className={styles.chat} aria-label={label}>
      {pinned && (
        <div className={styles.pinned}>
          <Icon name="pin" />
          <div className={styles.pinnedText}>
            <strong>Fixada · {nameOf(people, pinned.by)}</strong>
            <RichText text={pinned.text} />
          </div>
          {answerHref && pinned.by === me && (
            <Link href={answerHref(pinned)} className={styles.toAnswer}>
              Virar resposta
            </Link>
          )}
          {canManage && actions && (
            <button type="button" className={styles.unpin} onClick={() => actions.onPin(null)} aria-label="Desafixar mensagem">
              <Icon name="close" />
            </button>
          )}
        </div>
      )}

      <div
        ref={listRef}
        className={styles.list}
        onScroll={(event) => {
          const list = event.currentTarget;
          stuck.current = list.scrollHeight - list.scrollTop - list.clientHeight < NEAR_BOTTOM;
        }}
      >
        {count === 0 ? (
          <p className={styles.empty}>{empty ?? "Ninguém escreveu ainda. Comece a conversa."}</p>
        ) : (
          <ol className={styles.messages}>
            {chat.messages.map((message) => {
              const author = people[message.by];
              const name = nameOf(people, message.by);
              const quoted = message.replyTo ? byId.get(message.replyTo) : undefined;
              const mine = message.by === me;
              const thought = me !== null && message.thinkers.includes(me);
              return (
                <li key={message.id} className={styles.message} data-mine={mine ? "" : undefined}>
                  <article aria-label={`Mensagem de ${name}`}>
                    <Avatar name={name} src={author?.avatar} size="small" />
                    <div className={styles.body}>
                      <p className={styles.meta}>
                        {author ? <Link href={`/u/${author.username}`}>{name}</Link> : <span>{name}</span>}
                        {message.by === hostId && <span className={styles.host}>abriu a sala</span>}
                        <time dateTime={message.at > 0 ? new Date(message.at).toISOString() : undefined}>{hourOf(message.at)}</time>
                      </p>
                      {message.replyTo && (
                        <div className={styles.quote}>
                          {quoted ? (
                            <>
                              <span>{nameOf(people, quoted.by)}:{" "}</span>
                              <div className={styles.snippet}>
                                <RichText text={quoted.text} />
                              </div>
                            </>
                          ) : (
                            "Mensagem apagada"
                          )}
                        </div>
                      )}
                      <div className={styles.bubble}>
                        <RichText text={message.text} />
                      </div>
                      <div className={styles.actions}>
                        {canAct && actions && !mine ? (
                          <button
                            type="button"
                            className={styles.think}
                            aria-pressed={thought}
                            aria-label={`Me fez pensar, ${message.thinkers.length}`}
                            onClick={() => actions.onThink(message.id)}
                          >
                            <Icon name="think" />
                            {message.thinkers.length}
                          </button>
                        ) : (
                          message.thinkers.length > 0 && (
                            <span className={styles.think} aria-label={message.thinkers.length === 1 ? "1 pessoa pensou" : `${message.thinkers.length} pessoas pensaram`}>
                              <Icon name="think" />
                              {message.thinkers.length}
                            </span>
                          )
                        )}
                        {canAct && actions && (
                          <>
                            <button type="button" className={styles.action} onClick={() => actions.onReply(message.id)}>
                              Responder
                            </button>
                            {canManage && chat.pinned !== message.id && (
                              <button type="button" className={styles.action} onClick={() => actions.onPin(message.id)}>
                                Fixar
                              </button>
                            )}
                            {mine && answerHref && (
                              <Link href={answerHref(message)} className={styles.action}>
                                Virar resposta
                              </Link>
                            )}
                            {(mine || canManage) && (
                              <button type="button" className={styles.action} onClick={() => actions.onRemove(message.id)}>
                                Apagar
                              </button>
                            )}
                          </>
                        )}
                      </div>
                    </div>
                  </article>
                </li>
              );
            })}
          </ol>
        )}
        {typing.length > 0 && (
          <p className={styles.typing}>
            <span aria-hidden="true" className={styles.dots}>
              <span />
              <span />
              <span />
            </span>
            {typing.length === 1 ? `${typing[0]} está digitando…` : `${typing.length} pessoas estão digitando…`}
          </p>
        )}
      </div>
    </section>
  );
}

type ComposerProps = {
  replyingTo: { name: string; text: string } | null;
  onCancelReply: () => void;
  onSend: (text: string) => void;
  onTyping: (typing: boolean) => void;
  focusKey: number;
};

const TYPING_FOR = 3000;

export function ChatComposer({ replyingTo, onCancelReply, onSend, onTyping, focusKey }: ComposerProps) {
  const [text, setText] = useState("");
  const fieldRef = useRef<HTMLTextAreaElement>(null);
  const typingTimer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);
  const typingNow = useRef(false);

  useEffect(() => {
    if (focusKey > 0) {
      fieldRef.current?.focus();
    }
  }, [focusKey]);

  useEffect(
    () => () => {
      clearTimeout(typingTimer.current);
    },
    [],
  );

  function stopTyping() {
    clearTimeout(typingTimer.current);
    if (typingNow.current) {
      typingNow.current = false;
      onTyping(false);
    }
  }

  function change(value: string) {
    setText(value);
    if (!value.trim()) {
      stopTyping();
      return;
    }
    if (!typingNow.current) {
      typingNow.current = true;
      onTyping(true);
    }
    clearTimeout(typingTimer.current);
    typingTimer.current = setTimeout(stopTyping, TYPING_FOR);
  }

  function send() {
    if (!text.trim()) {
      return;
    }
    onSend(text);
    setText("");
    stopTyping();
    fieldRef.current?.focus();
  }

  function keyDown(event: KeyboardEvent<HTMLTextAreaElement>) {
    if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault();
      send();
    } else if (event.key === "Escape" && replyingTo) {
      onCancelReply();
    }
  }

  function addFormula() {
    const field = fieldRef.current;
    const start = field?.selectionStart ?? text.length;
    const end = field?.selectionEnd ?? text.length;
    const before = text.slice(0, start);
    const spacer = before && !before.endsWith(" ") ? " " : "";
    const selected = text.slice(start, end);
    const next = `${before}${spacer}$${selected}$${text.slice(end)}`;
    change(next.slice(0, MAX_MESSAGE_TEXT));
    const caret = before.length + spacer.length + 1 + selected.length;
    requestAnimationFrame(() => {
      fieldRef.current?.focus();
      fieldRef.current?.setSelectionRange(caret, caret);
    });
  }

  return (
    <form
      className={styles.composer}
      onSubmit={(event) => {
        event.preventDefault();
        send();
      }}
    >
      {replyingTo && (
        <div className={styles.replying}>
          <div>
            <span>
              Respondendo a <strong>{replyingTo.name}</strong>:
            </span>
            <div className={styles.snippet}>
              <RichText text={replyingTo.text} />
            </div>
          </div>
          <button type="button" onClick={onCancelReply} aria-label="Cancelar resposta">
            <Icon name="close" />
          </button>
        </div>
      )}
      <div className={styles.row}>
        <button type="button" className={styles.formula} onClick={addFormula} aria-label="Inserir fórmula" title="Fórmula: escreva entre cifrões, como $E = mc^2$">
          ∑
        </button>
        <label className="visually-hidden" htmlFor="mensagem-do-laboratorio">
          Mensagem
        </label>
        <textarea
          id="mensagem-do-laboratorio"
          ref={fieldRef}
          className={styles.field}
          value={text}
          rows={1}
          maxLength={MAX_MESSAGE_TEXT}
          placeholder="Escreva uma ideia…"
          enterKeyHint="send"
          onChange={(event) => change(event.target.value)}
          onKeyDown={keyDown}
          onBlur={stopTyping}
        />
        <button type="submit" className={styles.send} aria-label="Enviar" disabled={!text.trim()}>
          <Icon name="send" />
        </button>
      </div>
    </form>
  );
}
