"use client";

import Link from "next/link";
import { useEffect, useRef, useState, type FormEvent } from "react";
import { apiGet, apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { forgetLinks, loadLinks, useLinks } from "@/lib/links-store";
import { loginPath } from "@/lib/params";
import { jump } from "@/lib/trail";
import { RELATIONS, type Page, type QuestLink, type QuestRef, type QuestSummary, type Relation } from "@/lib/types";
import { RELATION_NAMES } from "@/lib/vocabulary";
import sheet from "./answers-sheet.module.css";
import button from "./button.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";
import { Icon } from "./icons";
import styles from "./wormhole.module.css";

const SEARCH_DELAY = 250;
const MIN_SEARCH = 2;
const MAX_RESULTS = 6;

type Props = { quest: QuestSummary | null; userId: string | null; onClose: () => void };

export function WormholeSheet({ quest, userId, onClose }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [shown, setShown] = useState(quest);
  if (quest && quest !== shown) {
    setShown(quest);
  }
  const open = quest !== null;

  useEffect(() => {
    const dialog = dialogRef.current;
    if (open && dialog && !dialog.open) {
      dialog.showModal();
    } else if (!open && dialog?.open) {
      dialog.close();
    }
  }, [open]);

  return (
    <dialog
      ref={dialogRef}
      className={sheet.sheet}
      aria-labelledby="buracos-titulo"
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
      onClick={(event) => {
        if (event.target === event.currentTarget) {
          onClose();
        }
      }}
    >
      {shown && (
        <div className={sheet.inner}>
          <header className={sheet.header}>
            <div>
              <h2 id="buracos-titulo">Buracos de minhoca</h2>
              <p>{shown.title}</p>
            </div>
            <button type="button" className={sheet.close} onClick={onClose} aria-label="Fechar buracos de minhoca">
              <Icon name="close" />
            </button>
          </header>
          <WormholeBody key={shown.id} quest={shown} userId={userId} active={open} />
        </div>
      )}
    </dialog>
  );
}

function WormholeBody({ quest, userId, active }: { quest: QuestSummary; userId: string | null; active: boolean }) {
  const state = useLinks(quest.id, active);
  const [status, setStatus] = useState("");
  const from = { id: quest.id, title: quest.title };

  async function remove(link: QuestLink, outgoing: boolean) {
    const [origin, target] = outgoing ? [quest.id, link.quest.id] : [link.quest.id, quest.id];
    try {
      await apiSend("DELETE", `/api/quests/${origin}/links/${target}`);
      setStatus("Ligação removida.");
    } catch (error) {
      setStatus(error instanceof ApiError ? error.message : "Não foi possível remover a ligação.");
    }
    forgetLinks([link.quest.id]);
    await loadLinks(quest.id, true);
  }

  const linked = new Set(
    state?.status === "ready" ? [...state.links.outgoing, ...state.links.incoming].map((link) => link.quest.id) : [],
  );

  return (
    <div className={`${sheet.body} ${styles.stack}`}>
      {userId ? (
        <Creator
          quest={quest}
          linked={linked}
          onCreated={async (target) => {
            setStatus("Buraco de minhoca aberto.");
            forgetLinks([target.id]);
            await loadLinks(quest.id, true);
          }}
        />
      ) : (
        <Link href={loginPath(`/quest/${quest.id}`)} className={`${button.button} ${button.primary}`}>
          Entrar para abrir um buraco de minhoca
        </Link>
      )}

      <p role="status" className={sheet.status}>
        {status}
      </p>

      {state?.status === "error" && <p role="alert">{state.message}</p>}
      {state?.status === "loading" && <p aria-busy="true">Carregando...</p>}
      {state?.status === "ready" && (
        <>
          <LinkSection title="Para onde leva" links={state.links.outgoing} outgoing from={from} onRemove={remove} />
          <LinkSection title="De onde vem" links={state.links.incoming} outgoing={false} from={from} onRemove={remove} />
          {state.nearby.length > 0 && (
            <section className={styles.section} aria-label="A dois saltos">
              <h3>A dois saltos</h3>
              <ul className={styles.doors}>
                {state.nearby.map((node) => (
                  <li key={node.id}>
                    <Link href={`/quest/${node.id}`} className={styles.door} onClick={() => jump(from, node)}>
                      <span>{node.title}</span>
                      <Icon name="right" />
                    </Link>
                  </li>
                ))}
              </ul>
            </section>
          )}
        </>
      )}
    </div>
  );
}

type SectionProps = {
  title: string;
  links: QuestLink[];
  outgoing: boolean;
  from: { id: string; title: string };
  onRemove: (link: QuestLink, outgoing: boolean) => void;
};

function LinkSection({ title, links, outgoing, from, onRemove }: SectionProps) {
  return (
    <section className={styles.section} aria-label={title}>
      <h3>{title}</h3>
      {links.length === 0 ? (
        <p className={styles.empty}>{outgoing ? "Nenhuma ligação saindo daqui." : "Nenhuma ligação chegando aqui."}</p>
      ) : (
        <ul className={styles.doors}>
          {links.map((link) => (
            <li key={link.quest.id} className={styles.row}>
              <Link href={`/quest/${link.quest.id}`} className={styles.door} onClick={() => jump(from, link.quest)}>
                <small>{outgoing ? RELATION_NAMES[link.relation].name : RELATION_NAMES[link.relation].incoming}</small>
                <span>{link.quest.title}</span>
                <Icon name="right" />
              </Link>
              {link.removable && (
                <button
                  type="button"
                  className={styles.remove}
                  aria-label={`Remover a ligação com ${link.quest.title}`}
                  onClick={() => onRemove(link, outgoing)}
                >
                  <Icon name="trash" />
                </button>
              )}
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

type CreatorProps = { quest: QuestSummary; linked: Set<string>; onCreated: (target: QuestRef) => Promise<void> };

function Creator({ quest, linked, onCreated }: CreatorProps) {
  const [term, setTerm] = useState("");
  const [results, setResults] = useState<QuestRef[] | null>(null);
  const [chosen, setChosen] = useState<QuestRef | null>(null);
  const [relation, setRelation] = useState<Relation>("leads_to");
  const [pending, setPending] = useState(false);
  const [message, setMessage] = useState("");

  useEffect(() => {
    const query = term.trim();
    if (query.length < MIN_SEARCH) {
      return;
    }
    let active = true;
    const timer = window.setTimeout(() => {
      apiGet<Page<QuestSummary>>(`/api/quests?q=${encodeURIComponent(query)}`).then(
        (page) => active && setResults(page.items),
        () => active && setResults([]),
      );
    }, SEARCH_DELAY);
    return () => {
      active = false;
      window.clearTimeout(timer);
    };
  }, [term]);

  const options = (term.trim().length < MIN_SEARCH ? [] : (results ?? []))
    .filter((item) => item.id !== quest.id && !linked.has(item.id))
    .slice(0, MAX_RESULTS);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!chosen) {
      setMessage("Escolha a quest de destino.");
      return;
    }
    setPending(true);
    setMessage("");
    try {
      await apiSend("POST", `/api/quests/${quest.id}/links`, { to: chosen.id, relation });
      const target = chosen;
      setChosen(null);
      setTerm("");
      setResults(null);
      await onCreated(target);
    } catch (error) {
      setMessage(error instanceof ApiError ? error.message : "Não foi possível abrir o buraco de minhoca.");
    } finally {
      setPending(false);
    }
  }

  return (
    <form className={styles.create} onSubmit={submit} noValidate aria-label="Abrir buraco de minhoca">
      <Field label="Buscar uma quest" hint="Digite parte do título da pergunta.">
        {(control) => (
          <input
            {...control}
            type="search"
            value={term}
            maxLength={100}
            autoComplete="off"
            onChange={(event) => {
              setTerm(event.target.value);
              setChosen(null);
              setMessage("");
            }}
          />
        )}
      </Field>

      {term.trim().length >= MIN_SEARCH && results !== null && (
        <ul className={styles.results} aria-label="Quests encontradas">
          {options.length === 0 ? (
            <li className={styles.hint}>Nenhuma quest encontrada para ligar.</li>
          ) : (
            options.map((item) => (
              <li key={item.id}>
                <button
                  type="button"
                  className={styles.result}
                  aria-pressed={chosen?.id === item.id}
                  onClick={() => {
                    setChosen({ id: item.id, title: item.title, type: item.type });
                    setMessage("");
                  }}
                >
                  {item.title}
                </button>
              </li>
            ))
          )}
        </ul>
      )}

      <fieldset className={styles.relations}>
        <legend>Tipo da ligação</legend>
        {RELATIONS.map((option) => (
          <label key={option} className={styles.relation} title={RELATION_NAMES[option].hint}>
            <input type="radio" name="relation" checked={relation === option} onChange={() => setRelation(option)} />
            {RELATION_NAMES[option].name}
          </label>
        ))}
      </fieldset>
      <p className={styles.hint}>{RELATION_NAMES[relation].hint}.</p>

      <FormMessage>{message}</FormMessage>
      <div className={form.actions}>
        <button type="submit" className={`${button.button} ${button.primary}`} disabled={pending}>
          {pending ? "Abrindo..." : "Abrir buraco de minhoca"}
        </button>
      </div>
    </form>
  );
}
