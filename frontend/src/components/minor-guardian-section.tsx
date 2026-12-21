import { Avatar } from "./avatar";
import styles from "./guardian.module.css";
import { ResendInvite } from "./guardian-panel";
import { formatDate } from "@/lib/format";
import { hourLabel, minutesLabel, usageSummary, type MinorView } from "@/lib/guardian";
import page from "@/app/configuracoes/configuracoes.module.css";

export function MinorGuardianSection({ view }: { view: MinorView }) {
  if (view.guardian) {
    const controls = view.controls;
    return (
      <>
        <div className={styles.row}>
          <Avatar name={view.guardian.displayName} src={view.guardian.avatar} size="small" />
          <span>
            {view.guardian.displayName}
            <small>
              @{view.guardian.username}
              {view.linkedAt ? ` · responsável desde ${formatDate(view.linkedAt)}` : ""}
            </small>
          </span>
        </div>
        {controls && (
          <ul className={page.soft}>
            <li>{controls.dailyMinutes ? `Limite de ${minutesLabel(controls.dailyMinutes)} por dia` : "Sem limite de tempo por dia"}</li>
            <li>
              {controls.restFrom !== null && controls.restUntil !== null
                ? `Descanso das ${hourLabel(controls.restFrom)} às ${hourLabel(controls.restUntil)}`
                : "Sem horário de descanso"}
            </li>
            <li>{controls.approveFollowers ? "Seu responsável aprova quem pode seguir você" : "Você aprova quem pode seguir você"}</li>
          </ul>
        )}
        {view.usage.tracked && <p className={page.soft}>{usageSummary(view.usage)}</p>}
        <p className={page.soft}>Seu responsável vê o que você publica, seus seguidores e quanto tempo você passa aqui. Ele não vê o que você só lê.</p>
      </>
    );
  }

  return (
    <>
      {view.invite ? (
        <p className={page.soft}>
          {view.invite.refused ? (
            <>
              <b>{view.invite.guardianName}</b> recusou o convite. Envie para outro responsável.
            </>
          ) : (
            <>
              Convite enviado para <b>{view.invite.guardianName}</b> ({view.invite.guardianEmail}) em {formatDate(view.invite.sentAt)}. Ele
              precisa entrar no QuestiVerso, confirmar a idade e autorizar.
            </>
          )}
        </p>
      ) : (
        <p className={page.soft}>Ainda não há convite para um responsável. Envie um para poder publicar.</p>
      )}
      <ResendInvite />
    </>
  );
}
