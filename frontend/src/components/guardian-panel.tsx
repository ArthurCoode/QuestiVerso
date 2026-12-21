"use client";

import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { MAX_DAILY_MINUTES, MIN_DAILY_MINUTES, controlsProblem, hourLabel, type Controls, type GuardianPerson } from "@/lib/guardian";
import { Avatar } from "./avatar";
import button from "./button.module.css";
import { ConfirmDialog } from "./confirm-dialog";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";
import styles from "./guardian.module.css";
import toggles from "./notifications.module.css";
import privacy from "./privacy-settings.module.css";

const HOURS = Array.from({ length: 24 }, (_, hour) => hour);

function base(username: string): string {
  return `/api/guardian/minors/${encodeURIComponent(username)}`;
}

function messageOf(error: unknown): string {
  return error instanceof ApiError ? error.message : "Não foi possível salvar agora.";
}

export function GuardianControls({ username, initial }: { username: string; initial: Controls }) {
  const router = useRouter();
  const [limited, setLimited] = useState(initial.dailyMinutes !== null);
  const [minutes, setMinutes] = useState(String(initial.dailyMinutes ?? 120));
  const [resting, setResting] = useState(initial.restFrom !== null);
  const [restFrom, setRestFrom] = useState(initial.restFrom ?? 22);
  const [restUntil, setRestUntil] = useState(initial.restUntil ?? 7);
  const [approve, setApprove] = useState(initial.approveFollowers);
  const [errors, setErrors] = useState<Partial<Record<keyof Controls, string>>>({});
  const [status, setStatus] = useState("");
  const [pending, setPending] = useState(false);

  async function save(event: FormEvent) {
    event.preventDefault();
    const controls: Controls = {
      dailyMinutes: limited ? Number(minutes) : null,
      restFrom: resting ? restFrom : null,
      restUntil: resting ? restUntil : null,
      approveFollowers: approve,
    };
    const problems = controlsProblem(controls);
    setErrors(problems);
    setStatus("");
    if (Object.keys(problems).length > 0) {
      return;
    }
    setPending(true);
    try {
      await apiSend("PUT", `${base(username)}/controls`, controls);
      setStatus("Limites salvos.");
      router.refresh();
    } catch (error) {
      if (error instanceof ApiError) {
        setErrors(error.fields as Partial<Record<keyof Controls, string>>);
      }
      setStatus(messageOf(error));
    } finally {
      setPending(false);
    }
  }

  return (
    <form className={styles.controls} onSubmit={save} noValidate>
      <label className={toggles.toggle}>
        <span>Limite de tempo por dia</span>
        <input type="checkbox" role="switch" checked={limited} onChange={(event) => setLimited(event.currentTarget.checked)} />
      </label>
      {limited && (
        <Field label="Minutos por dia" hint={`De ${MIN_DAILY_MINUTES} minutos a 8 horas.`} error={errors.dailyMinutes}>
          {(control) => (
            <input
              {...control}
              type="number"
              inputMode="numeric"
              min={MIN_DAILY_MINUTES}
              max={MAX_DAILY_MINUTES}
              step={5}
              value={minutes}
              onChange={(event) => setMinutes(event.currentTarget.value)}
            />
          )}
        </Field>
      )}
      <label className={toggles.toggle}>
        <span>Horário de descanso</span>
        <input type="checkbox" role="switch" checked={resting} onChange={(event) => setResting(event.currentTarget.checked)} />
      </label>
      {resting && (
        <div className={styles.hours}>
          <Field label="Das" error={errors.restFrom}>
            {(control) => (
              <select {...control} value={restFrom} onChange={(event) => setRestFrom(Number(event.currentTarget.value))}>
                {HOURS.map((hour) => (
                  <option key={hour} value={hour}>
                    {hourLabel(hour)}
                  </option>
                ))}
              </select>
            )}
          </Field>
          <Field label="Até" error={errors.restUntil}>
            {(control) => (
              <select {...control} value={restUntil} onChange={(event) => setRestUntil(Number(event.currentTarget.value))}>
                {HOURS.map((hour) => (
                  <option key={hour} value={hour}>
                    {hourLabel(hour)}
                  </option>
                ))}
              </select>
            )}
          </Field>
        </div>
      )}
      <label className={toggles.toggle}>
        <span>Eu aprovo novos seguidores</span>
        <input type="checkbox" role="switch" checked={approve} onChange={(event) => setApprove(event.currentTarget.checked)} />
      </label>
      <div>
        <button type="submit" className={`${button.button} ${button.primary}`} disabled={pending}>
          {pending ? "Salvando..." : "Salvar limites"}
        </button>
      </div>
      <p role="status" className={toggles.status}>
        {status}
      </p>
    </form>
  );
}

export function SuspendSwitch({ username, suspended, name }: { username: string; suspended: boolean; name: string }) {
  const router = useRouter();
  const [pending, setPending] = useState(false);
  const [message, setMessage] = useState("");

  async function toggle() {
    setPending(true);
    setMessage("");
    try {
      await apiSend(suspended ? "DELETE" : "PUT", `${base(username)}/suspension`);
      router.refresh();
    } catch (error) {
      setMessage(messageOf(error));
    } finally {
      setPending(false);
    }
  }

  return (
    <div className={privacy.block}>
      <p>
        {suspended
          ? `A conta de ${name} está pausada: dá para ler, mas não para publicar, responder ou entrar em laboratórios.`
          : `Pausar impede ${name} de publicar até você liberar de novo. Nada é apagado.`}
      </p>
      <button type="button" className={`${button.button} ${button.quiet}`} disabled={pending} onClick={toggle}>
        {pending ? "Salvando..." : suspended ? "Liberar a conta" : "Pausar a conta"}
      </button>
      <FormMessage>{message}</FormMessage>
    </div>
  );
}

type PeopleProps = { username: string; people: GuardianPerson[]; kind: "requests" | "followers" };

export function GuardianPeople({ username, people, kind }: PeopleProps) {
  const router = useRouter();
  const [busy, setBusy] = useState<string | null>(null);
  const [message, setMessage] = useState("");

  async function act(person: string, method: "POST" | "DELETE") {
    setBusy(person);
    setMessage("");
    try {
      const path = kind === "requests" ? `${base(username)}/follow-requests/${encodeURIComponent(person)}` : `${base(username)}/followers/${encodeURIComponent(person)}`;
      await apiSend(method, path);
      router.refresh();
    } catch (error) {
      setMessage(messageOf(error));
    } finally {
      setBusy(null);
    }
  }

  if (people.length === 0) {
    return <p className={styles.empty}>{kind === "requests" ? "Nenhum pedido esperando." : "Ninguém segue esta conta ainda."}</p>;
  }

  return (
    <>
      <ul className={styles.list}>
        {people.map((person) => (
          <li key={person.username} className={styles.row}>
            <Avatar name={person.displayName} src={person.avatar} size="small" />
            <span>
              {person.displayName}
              <small>@{person.username}</small>
            </span>
            <span className={styles.actions}>
              {kind === "requests" ? (
                <>
                  <button type="button" className={`${button.button} ${button.primary} ${button.small}`} disabled={busy !== null} onClick={() => act(person.username, "POST")}>
                    Aceitar
                  </button>
                  <button type="button" className={`${button.button} ${button.quiet} ${button.small}`} disabled={busy !== null} onClick={() => act(person.username, "DELETE")}>
                    Recusar
                  </button>
                </>
              ) : (
                <button type="button" className={`${button.button} ${button.quiet} ${button.small}`} disabled={busy !== null} onClick={() => act(person.username, "DELETE")}>
                  Remover
                </button>
              )}
            </span>
          </li>
        ))}
      </ul>
      <FormMessage>{message}</FormMessage>
    </>
  );
}

export function EraseMinor({ username, name }: { username: string; name: string }) {
  const router = useRouter();
  const [open, setOpen] = useState(false);

  async function erase(): Promise<string | null> {
    try {
      await apiSend("DELETE", base(username));
      router.replace("/responsavel");
      router.refresh();
      return null;
    } catch (error) {
      return messageOf(error);
    }
  }

  return (
    <div className={privacy.block}>
      <p>Excluir apaga a conta de {name} e tudo o que foi publicado. Não dá para desfazer. Baixe os dados antes, se quiser guardar.</p>
      <div className={styles.actions}>
        <a href={`${base(username)}/export`} download className={`${button.button} ${button.quiet}`}>
          Baixar os dados
        </a>
        <button type="button" className={`${button.button} ${privacy.danger}`} onClick={() => setOpen(true)}>
          Excluir a conta
        </button>
      </div>
      <ConfirmDialog
        open={open}
        title={`Excluir a conta de ${name}?`}
        text="A conta, as quests, as respostas e as imagens serão apagadas. Guardamos só o registro de que você pediu a exclusão."
        confirmLabel="Excluir a conta"
        pendingLabel="Excluindo..."
        onConfirm={erase}
        onClose={() => setOpen(false)}
      />
    </div>
  );
}

export function ResendInvite() {
  const router = useRouter();
  const [status, setStatus] = useState("");
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [pending, setPending] = useState(false);

  async function send(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    setPending(true);
    setStatus("");
    setErrors({});
    try {
      await apiSend("POST", "/api/me/guardian/invite", { guardianName: data.get("guardianName"), guardianEmail: data.get("guardianEmail") });
      setStatus("Enviamos um novo convite.");
      router.refresh();
    } catch (error) {
      if (error instanceof ApiError) {
        setErrors(error.fields);
      }
      setStatus(messageOf(error));
    } finally {
      setPending(false);
    }
  }

  return (
    <form className={form.form} onSubmit={send} noValidate>
      <Field label="Nome do responsável" error={errors.guardianName}>
        {(control) => <input {...control} name="guardianName" autoComplete="off" maxLength={80} required />}
      </Field>
      <Field label="E-mail do responsável" error={errors.guardianEmail}>
        {(control) => <input {...control} name="guardianEmail" type="email" autoComplete="off" maxLength={254} required />}
      </Field>
      <div>
        <button type="submit" className={`${button.button} ${button.quiet}`} disabled={pending}>
          {pending ? "Enviando..." : "Enviar novo convite"}
        </button>
      </div>
      <p role="status" className={toggles.status}>
        {status}
      </p>
    </form>
  );
}
