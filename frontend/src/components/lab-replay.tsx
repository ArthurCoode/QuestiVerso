"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useMemo, useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { formatDate } from "@/lib/format";
import { loadEvents } from "@/lib/lab-events";
import { chatAt } from "@/lib/lab-chat";
import type { LabRecord } from "@/lib/lab-protocol";
import { appliedAt, clock, timeline } from "@/lib/lab-replay";
import { loginPath } from "@/lib/params";
import { useLabPeople } from "@/lib/use-lab-people";
import type { Lab, ReportSubject } from "@/lib/types";
import { ActionMenu } from "./action-menu";
import button from "./button.module.css";
import { Icon } from "./icons";
import { LabChat } from "./lab-chat";
import { LabHeader } from "./lab-header";
import { ReportDialog } from "./report-dialog";
import styles from "./lab.module.css";

const SPEEDS = [1, 2, 4];

type Loaded = { status: "loading" } | { status: "error"; message: string } | { status: "ready"; records: LabRecord[] };

export function LabReplay({ lab, userId }: { lab: Lab; userId: string | null }) {
  const [loaded, setLoaded] = useState<Loaded>({ status: "loading" });
  const [reporting, setReporting] = useState<ReportSubject | null>(null);

  useEffect(() => {
    let active = true;
    loadEvents(lab.id)
      .then((records) => active && setLoaded({ status: "ready", records }))
      .catch(() => active && setLoaded({ status: "error", message: "Não foi possível carregar o replay. Tente de novo em instantes." }));
    return () => {
      active = false;
    };
  }, [lab.id]);

  return (
    <div className={styles.lab}>
      <LabHeader lab={lab} state="replay">
        <p className={styles.viewers}>{lab.endedAt ? `Encerrado em ${formatDate(lab.endedAt)}` : "Encerrado"}</p>
        {userId && userId !== lab.host.id && (
          <ActionMenu
            label="Opções do replay"
            actions={[
              {
                label: "Denunciar laboratório",
                icon: "flag",
                danger: true,
                onSelect: () => setReporting({ type: "lab", id: lab.id, label: lab.title ?? lab.quest.title }),
              },
            ]}
          />
        )}
      </LabHeader>
      <ReportDialog subject={reporting} onClose={() => setReporting(null)} />
      {lab.format === "board" && (
        <div className={styles.empty}>
          <p>Este laboratório foi feito no quadro antigo, que não existe mais, por isso o replay dele não está disponível.</p>
          <Link href={`/quest/${lab.quest.id}`} className={`${button.button} ${button.quiet}`}>
            Voltar para a quest
          </Link>
        </div>
      )}
      {lab.format !== "board" && loaded.status === "loading" && (
        <p className={styles.status} aria-busy="true">
          Carregando o replay...
        </p>
      )}
      {lab.format !== "board" && loaded.status === "error" && (
        <p className={styles.status} role="alert">
          {loaded.message}
        </p>
      )}
      {lab.format !== "board" &&
        loaded.status === "ready" &&
        (loaded.records.length === 0 ? (
          <div className={styles.empty}>
            <p>Este laboratório terminou sem nenhuma mensagem.</p>
            <Link href={`/quest/${lab.quest.id}`} className={`${button.button} ${button.quiet}`}>
              Voltar para a quest
            </Link>
          </div>
        ) : (
          <Player lab={lab} records={loaded.records} userId={userId} />
        ))}
    </div>
  );
}

function Player({ lab, records, userId }: { lab: Lab; records: LabRecord[]; userId: string | null }) {
  const router = useRouter();
  const people = useLabPeople(lab);
  const line = useMemo(() => timeline(records.map((record) => record.at)), [records]);
  const [position, setPosition] = useState(line.duration);
  const [playing, setPlaying] = useState(false);
  const [speed, setSpeed] = useState(1);
  const [forking, setForking] = useState<{ pending: boolean; error?: string }>({ pending: false });
  const target = appliedAt(line.times, position);
  const chat = useMemo(() => chatAt(records, target), [records, target]);

  useEffect(() => {
    if (!playing) {
      return;
    }
    let frame = 0;
    let last = performance.now();
    const tick = (now: number) => {
      const elapsed = (now - last) * speed;
      last = now;
      setPosition((current) => {
        const next = Math.min(line.duration, current + elapsed);
        if (next >= line.duration) {
          setPlaying(false);
        }
        return next;
      });
      frame = requestAnimationFrame(tick);
    };
    frame = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(frame);
  }, [playing, speed, line.duration]);

  function toggle() {
    if (!playing && position >= line.duration) {
      setPosition(0);
    }
    setPlaying(!playing);
  }

  async function continueHere() {
    const seq = records[target - 1]?.seq;
    if (!seq) {
      return;
    }
    setPlaying(false);
    setForking({ pending: true });
    try {
      const created = await apiSend<Lab>("POST", "/api/labs", {
        questId: lab.quest.id,
        type: lab.type,
        title: lab.title,
        from: { lab: lab.id, seq },
      });
      router.push(`/lab/${created.id}`);
    } catch (error) {
      setForking({ pending: false, error: error instanceof ApiError ? error.message : "Não foi possível abrir o laboratório." });
    }
  }

  return (
    <>
      <div className={styles.toolbar}>
        <ul className={styles.people} aria-label="Quem participou">
          {lab.people.map((person) => (
            <li key={person.id}>
              <Link href={`/u/${person.username}`}>{person.displayName}</Link>
            </li>
          ))}
        </ul>
      </div>

      <LabChat chat={chat} people={people} hostId={lab.host.id} me={null} label="Conversa do replay" empty="Nenhuma mensagem até este momento." />

      <div className={styles.player} role="group" aria-label="Controles do replay">
        <button type="button" className={styles.play} onClick={toggle} aria-label={playing ? "Pausar" : "Assistir"}>
          <Icon name={playing ? "pause" : "play"} />
        </button>
        <input
          type="range"
          className={styles.scrub}
          min={0}
          max={Math.max(line.duration, 1)}
          step={50}
          value={position}
          onChange={(event) => {
            setPlaying(false);
            setPosition(Number(event.target.value));
          }}
          aria-label="Momento do replay"
          aria-valuetext={`${clock(position)} de ${clock(line.duration)}`}
        />
        <span className={styles.time}>
          {clock(position)} / {clock(line.duration)}
        </span>
        <div className={styles.speeds} role="group" aria-label="Velocidade">
          {SPEEDS.map((value) => (
            <button key={value} type="button" aria-pressed={speed === value} onClick={() => setSpeed(value)}>
              {value}x
            </button>
          ))}
        </div>
        {userId ? (
          <button
            type="button"
            className={`${button.button} ${button.primary} ${button.small}`}
            onClick={continueHere}
            disabled={forking.pending || target === 0}
          >
            {forking.pending ? "Abrindo..." : "Continuar daqui"}
          </button>
        ) : (
          <Link href={loginPath(`/lab/${lab.id}`)} className={`${button.button} ${button.quiet} ${button.small}`}>
            Entrar para continuar daqui
          </Link>
        )}
      </div>
      <p role="status" className={styles.status}>
        {forking.error}
      </p>
      {lab.forkedFrom && (
        <p className={styles.origin}>
          Continuação de <Link href={`/lab/${lab.forkedFrom.id}`}>outro laboratório</Link>.
        </p>
      )}
    </>
  );
}
