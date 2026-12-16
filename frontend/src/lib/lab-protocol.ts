export const UPDATE = 1;
export const CURSOR = 2;
export const CURSOR_GONE = 3;

const HEADER_BYTES = 8 + 8 + 4;

export type LabRecord = { seq: number; at: number; payload: Uint8Array };

export function parseRecords(bytes: Uint8Array): LabRecord[] {
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  const records: LabRecord[] = [];
  let offset = 0;
  while (offset + HEADER_BYTES <= bytes.byteLength) {
    const seq = Number(view.getBigInt64(offset));
    const at = Number(view.getBigInt64(offset + 8));
    const length = view.getInt32(offset + 16);
    const start = offset + HEADER_BYTES;
    if (length < 0 || start + length > bytes.byteLength) {
      break;
    }
    records.push({ seq, at, payload: bytes.slice(start, start + length) });
    offset = start + length;
  }
  return records;
}

export function message(kind: number, payload: Uint8Array): Uint8Array<ArrayBuffer> {
  const out = new Uint8Array(1 + payload.byteLength);
  out[0] = kind;
  out.set(payload, 1);
  return out;
}

export function cursorMessage(x: number, y: number): Uint8Array<ArrayBuffer> {
  const out = new Uint8Array(1 + 8);
  const view = new DataView(out.buffer);
  out[0] = CURSOR;
  view.setFloat32(1, x);
  view.setFloat32(5, y);
  return out;
}

export type ServerFrame =
  | { kind: "records"; records: LabRecord[] }
  | { kind: "cursor"; id: string; x: number; y: number }
  | { kind: "cursor-gone"; id: string }
  | { kind: "unknown" };

export function parseFrame(bytes: Uint8Array): ServerFrame {
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  if (bytes[0] === UPDATE) {
    return { kind: "records", records: parseRecords(bytes.subarray(1)) };
  }
  if (bytes[0] === CURSOR && bytes.byteLength === 1 + 16 + 8) {
    return { kind: "cursor", id: uuidAt(bytes, 1), x: view.getFloat32(17), y: view.getFloat32(21) };
  }
  if (bytes[0] === CURSOR_GONE && bytes.byteLength === 1 + 16) {
    return { kind: "cursor-gone", id: uuidAt(bytes, 1) };
  }
  return { kind: "unknown" };
}

function uuidAt(bytes: Uint8Array, offset: number): string {
  const hex = Array.from(bytes.subarray(offset, offset + 16), (byte) => byte.toString(16).padStart(2, "0")).join("");
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

export function toBase64(bytes: Uint8Array): string {
  let text = "";
  for (let i = 0; i < bytes.length; i += 0x8000) {
    text += String.fromCharCode(...bytes.subarray(i, i + 0x8000));
  }
  return btoa(text);
}
