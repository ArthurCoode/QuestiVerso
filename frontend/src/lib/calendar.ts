const HOUR = 3_600_000;

function stamp(date: Date): string {
  return date.toISOString().replace(/[-:]/g, "").replace(/\.\d{3}/, "");
}

function escape(text: string): string {
  return text.replace(/[\;,]/g, (match) => `\\${match}`).replace(/\r?\n/g, "\\n");
}

export function calendarFile({ id, title, start, url }: { id: string; title: string; start: string; url: string }): string {
  const begin = new Date(start);
  return [
    "BEGIN:VCALENDAR",
    "VERSION:2.0",
    "PRODID:-//QuestiVerso//Laboratorios//PT",
    "BEGIN:VEVENT",
    `UID:${id}@questiverso`,
    `DTSTAMP:${stamp(begin)}`,
    `DTSTART:${stamp(begin)}`,
    `DTEND:${stamp(new Date(begin.getTime() + HOUR))}`,
    `SUMMARY:${escape(`Laboratório: ${title}`)}`,
    `URL:${url}`,
    `DESCRIPTION:${escape(`Entre na sala: ${url}`)}`,
    "END:VEVENT",
    "END:VCALENDAR",
  ].join("\r\n");
}
