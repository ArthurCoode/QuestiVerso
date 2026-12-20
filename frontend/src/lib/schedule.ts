const BRASILIA_OFFSET = "-03:00";
const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;

export const MIN_NOTICE_MINUTES = 5;
export const MAX_NOTICE_DAYS = 30;

const parts = new Intl.DateTimeFormat("en-CA", {
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
  hour: "2-digit",
  minute: "2-digit",
  hourCycle: "h23",
  timeZone: "America/Sao_Paulo",
});

const when = new Intl.DateTimeFormat("pt-BR", {
  weekday: "short",
  day: "numeric",
  month: "short",
  hour: "2-digit",
  minute: "2-digit",
  timeZone: "America/Sao_Paulo",
});

export function toLocalInput(date: Date): string {
  const value = Object.fromEntries(parts.formatToParts(date).map((part) => [part.type, part.value]));
  return `${value.year}-${value.month}-${value.day}T${value.hour}:${value.minute}`;
}

export function fromLocalInput(value: string): string | null {
  if (!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(value)) {
    return null;
  }
  const date = new Date(`${value}:00${BRASILIA_OFFSET}`);
  return Number.isNaN(date.getTime()) ? null : date.toISOString();
}

export function formatWhen(iso: string): string {
  const value = Object.fromEntries(when.formatToParts(new Date(iso)).map((part) => [part.type, part.value.replace(".", "")]));
  return `${value.weekday}, ${value.day} de ${value.month} às ${value.hour}:${value.minute}`;
}

export function untilText(iso: string, now: number = Date.now()): string {
  const left = new Date(iso).getTime() - now;
  if (left <= 0) {
    return "Na hora marcada";
  }
  if (left < HOUR) {
    return `Começa em ${Math.max(1, Math.ceil(left / MINUTE))} min`;
  }
  if (left < DAY) {
    const hours = Math.floor(left / HOUR);
    const minutes = Math.floor((left % HOUR) / MINUTE);
    return `Começa em ${hours} h${minutes > 0 ? ` ${minutes} min` : ""}`;
  }
  const days = Math.floor(left / DAY);
  return days === 1 ? "Começa amanhã" : `Começa em ${days} dias`;
}
