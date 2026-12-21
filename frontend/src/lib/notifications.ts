import type { AppNotification } from "./types";

export const NOTIFICATIONS_READ_EVENT = "qv:notifications-read";

export type NotificationText = { actor: string | null; text: string };

const MODERATION: Record<string, string> = {
  hide_content: "A moderação ocultou o que você publicou",
  auto_hide: "O que você publicou recebeu várias denúncias e saiu do ar até a moderação revisar",
  suspend_user: "Sua conta foi suspensa pela moderação",
  warn_user: "Você recebeu um aviso da moderação. Releia os Termos de Uso",
  remove_image: "A moderação removeu uma imagem sua",
  remove_video: "A moderação removeu um vídeo seu",
};

const GUARDIAN: Record<string, string> = {
  linked: "autorizou sua conta. Agora você pode publicar",
  for_guardian: "pediu para seguir a pessoa que você acompanha. Você decide no painel do responsável",
  adult_guardian: "fez 18 anos. O painel do responsável não mostra mais esta conta",
};

function quoted(title: string | null): string {
  return title ? ` “${title}”` : "";
}

function others(count: number): string {
  const rest = count - 1;
  return rest === 1 ? "e mais 1 pessoa" : `e mais ${rest} pessoas`;
}

export function describeNotification(notification: AppNotification): NotificationText {
  const actor = notification.actor?.displayName ?? null;
  const count = notification.count;
  switch (notification.type) {
    case "new_contribution":
      return count > 1
        ? { actor, text: `${others(count)} responderam sua quest${quoted(notification.questTitle)}` }
        : { actor, text: `respondeu sua quest${quoted(notification.questTitle)}` };
    case "reaction":
      return count > 1
        ? { actor, text: `${others(count)} disseram que sua resposta fez pensar` }
        : { actor, text: "disse que sua resposta fez pensar" };
    case "new_follower":
      return { actor, text: "começou a seguir você" };
    case "follow_request":
      return { actor, text: "pediu para seguir você" };
    case "follow_accepted":
      return { actor, text: "aceitou seu pedido para seguir" };
    case "new_link":
      return { actor, text: `ligou sua quest${quoted(notification.questTitle)} a outra por um buraco de minhoca` };
    case "lab_scheduled":
      return { actor, text: `agendou um laboratório sobre${quoted(notification.questTitle)}` };
    case "lab_starting":
      return notification.detail === "host"
        ? { actor: null, text: `Chegou a hora do seu laboratório sobre${quoted(notification.questTitle)}. Abra a sala para começar.` }
        : { actor, text: `abriu um laboratório ao vivo sobre${quoted(notification.questTitle)}` };
    case "weekly_answer":
      return { actor: null, text: `Sua resposta em${quoted(notification.questTitle)} foi a mais pensada da semana. Ela está em destaque no feed.` };
    case "guardian":
      return notification.detail === "adult"
        ? { actor: null, text: "Você fez 18 anos. Sua conta não tem mais um responsável e agora é toda sua." }
        : { actor, text: GUARDIAN[notification.detail ?? ""] ?? "tem uma novidade sobre a conta que você acompanha" };
    case "moderation": {
      const base = MODERATION[notification.detail ?? ""] ?? "A moderação analisou algo seu";
      return { actor: null, text: `${base}${notification.questTitle && notification.detail !== "suspend_user" && notification.detail !== "warn_user" ? ` em${quoted(notification.questTitle)}` : ""}.` };
    }
  }
}

export function badgeLabel(count: number): string {
  return count > 9 ? "9+" : String(count);
}
