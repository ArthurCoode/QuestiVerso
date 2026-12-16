import { parseRecords, type LabRecord } from "./lab-protocol";

export async function loadEvents(labId: string): Promise<LabRecord[]> {
  const records: LabRecord[] = [];
  let after = 0;
  while (true) {
    const response = await fetch(`/api/labs/${labId}/events?after=${after}`, { cache: "no-store" });
    if (!response.ok) {
      throw new Error("events");
    }
    const page = parseRecords(new Uint8Array(await response.arrayBuffer()));
    records.push(...page);
    if (response.headers.get("X-More-Events") !== "true" || page.length === 0) {
      return records;
    }
    after = page[page.length - 1]?.seq ?? after;
  }
}
