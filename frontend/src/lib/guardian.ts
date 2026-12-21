export type GuardianRequest = { childName: string; childUsername: string; guardianName: string };

export type AgeCheckStatus = { available: boolean; verified: boolean; adult: boolean | null; pending: boolean };

export type Controls = { dailyMinutes: number | null; restFrom: number | null; restUntil: number | null; approveFollowers: boolean };

export type Usage = {
  tracked: boolean;
  usedMinutes: number;
  dailyMinutes: number | null;
  restFrom: number | null;
  restUntil: number | null;
  reason: string | null;
  timeUp: boolean;
};

export type PendingInvite = { guardianName: string; guardianEmail: string; sentAt: string; expiresAt: string; refused: boolean };

export type GuardianPerson = { username: string; displayName: string; avatar: string | null };

export type MinorView = {
  minor: boolean;
  guardian: GuardianPerson | null;
  linkedAt: string | null;
  controls: Controls | null;
  invite: PendingInvite | null;
  usage: Usage;
};

export type MinorSummary = GuardianPerson & {
  age: number;
  linkedAt: string;
  controls: Controls;
  suspended: boolean;
  usedMinutesToday: number;
  questsThisWeek: number;
  answersThisWeek: number;
  followers: number;
  pendingRequests: number;
  reportsThisMonth: number;
};

export type GuardianActivity = { kind: "quest" | "answer"; id: string; questId: string; title: string; at: string };

export type ConsentEvent = { kind: string; detail: string | null; at: string | number; actor: string | null };

export type MinorDetail = {
  minor: MinorSummary;
  activity: GuardianActivity[];
  requests: GuardianPerson[];
  followers: GuardianPerson[];
  week: { day: string; minutes: number }[];
  history: ConsentEvent[];
};

export type MediaReviewItem = {
  kind: "image" | "video";
  id: string;
  createdAt: string;
  purpose: string;
  owner: { id: string; username: string; displayName: string; avatar: string | null };
  preview: string;
  video: string | null;
  usedIn: string | null;
};

export const MIN_DAILY_MINUTES = 15;
export const MAX_DAILY_MINUTES = 480;

const EVENTS: Record<string, string> = {
  requested: "Convite enviado ao responsável",
  linked: "Responsável autorizou a conta",
  refused: "Responsável recusou o convite",
  suspended: "Conta pausada pelo responsável",
  resumed: "Conta liberada pelo responsável",
  controls: "Limites alterados",
  adult: "Fez 18 anos e o vínculo terminou",
  erased: "Conta excluída pelo responsável",
  age_verified: "Idade do responsável confirmada",
  age_rejected: "Verificação de idade não confirmou maioridade",
};

export function describeEvent(kind: string): string {
  return EVENTS[kind] ?? "Registro";
}

export function hourLabel(hour: number): string {
  return `${String(hour).padStart(2, "0")}h`;
}

export function controlsProblem(controls: Controls): Partial<Record<keyof Controls, string>> {
  const problems: Partial<Record<keyof Controls, string>> = {};
  const minutes = controls.dailyMinutes;
  if (minutes !== null && (!Number.isInteger(minutes) || minutes < MIN_DAILY_MINUTES || minutes > MAX_DAILY_MINUTES)) {
    problems.dailyMinutes = `Use de ${MIN_DAILY_MINUTES} minutos a 8 horas`;
  }
  const { restFrom, restUntil } = controls;
  if ((restFrom === null) !== (restUntil === null)) {
    problems.restFrom = "Escolha o início e o fim do descanso";
  } else if (restFrom !== null && restFrom === restUntil) {
    problems.restFrom = "O descanso precisa começar e terminar em horas diferentes";
  }
  return problems;
}

export function minutesLabel(minutes: number): string {
  if (minutes < 60) {
    return `${minutes} min`;
  }
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  return rest === 0 ? `${hours} h` : `${hours} h ${rest} min`;
}

export function usageSummary(usage: Usage): string {
  if (!usage.tracked) {
    return "";
  }
  const parts: string[] = [];
  parts.push(usage.dailyMinutes ? `Hoje: ${minutesLabel(usage.usedMinutes)} de ${minutesLabel(usage.dailyMinutes)}` : `Hoje: ${minutesLabel(usage.usedMinutes)}`);
  if (usage.restFrom !== null && usage.restUntil !== null) {
    parts.push(`descanso das ${hourLabel(usage.restFrom)} às ${hourLabel(usage.restUntil)}`);
  }
  return parts.join(" · ");
}
