const dayFormat = new Intl.DateTimeFormat("pt-BR", { weekday: "long", day: "numeric", month: "long", timeZone: "UTC" });
const shortFormat = new Intl.DateTimeFormat("pt-BR", { day: "numeric", month: "short", timeZone: "UTC" });

function noon(day: string): Date {
  return new Date(`${day}T12:00:00Z`);
}

export function formatDay(day: string): string {
  return dayFormat.format(noon(day));
}

export function formatDayTitle(day: string): string {
  const text = formatDay(day);
  return text.charAt(0).toLocaleUpperCase("pt-BR") + text.slice(1);
}

export function formatWeek(week: string): string {
  const start = noon(week);
  const end = new Date(start.getTime() + 6 * 86_400_000);
  const clean = (date: Date) => shortFormat.format(date).replace(".", "");
  return `${clean(start)} a ${clean(end)}`;
}

export function questIdFrom(text: string): string | null {
  const match = text.match(/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/i);
  return match ? match[0].toLowerCase() : null;
}
