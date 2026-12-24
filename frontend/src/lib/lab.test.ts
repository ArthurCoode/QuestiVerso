import { describe, expect, it } from "vitest";
import { cursorMessage, message, parseFrame, parseRecords, toBase64 } from "./lab-protocol";
import { appliedAt, clock, timeline } from "./lab-replay";

function record(seq: number, at: number, payload: number[]): number[] {
  const bytes = new Uint8Array(20);
  const view = new DataView(bytes.buffer);
  view.setBigInt64(0, BigInt(seq));
  view.setBigInt64(8, BigInt(at));
  view.setInt32(16, payload.length);
  return [...bytes, ...payload];
}

describe("lab protocol", () => {
  it("reads every record of a frame in order", () => {
    const frame = new Uint8Array([1, ...record(1, 1000, [7, 8]), ...record(2, 1500, [9])]);
    const parsed = parseFrame(frame);
    expect(parsed.kind).toBe("records");
    if (parsed.kind === "records") {
      expect(parsed.records.map((item) => [item.seq, item.at, [...item.payload]])).toEqual([
        [1, 1000, [7, 8]],
        [2, 1500, [9]],
      ]);
    }
  });

  it("ignores a truncated record", () => {
    expect(parseRecords(new Uint8Array(record(1, 0, [1, 2, 3]).slice(0, 21)))).toEqual([]);
  });

  it("reads cursors with the person id", () => {
    const frame = new Uint8Array(1 + 16 + 8);
    frame[0] = 2;
    frame.set([0x01, 0x9b, 0, 0, 0, 0, 0x70, 0, 0x80, 0, 0, 0, 0, 0, 0, 0x2a], 1);
    new DataView(frame.buffer).setFloat32(17, 12.5);
    new DataView(frame.buffer).setFloat32(21, 40);
    expect(parseFrame(frame)).toEqual({ kind: "cursor", id: "019b0000-0000-7000-8000-00000000002a", x: 12.5, y: 40 });
  });

  it("prefixes outgoing messages with their kind", () => {
    expect([...message(1, new Uint8Array([5, 6]))]).toEqual([1, 5, 6]);
    expect(cursorMessage(1, 2).length).toBe(9);
    expect(toBase64(new Uint8Array([104, 105]))).toBe("aGk=");
  });
});

describe("lab replay", () => {
  it("shortens long pauses", () => {
    expect(timeline([0, 500, 60_500, 61_000])).toEqual({ times: [0, 500, 1500, 2000], duration: 2000 });
  });

  it("counts the events already played at a moment", () => {
    const { times } = timeline([0, 500, 1000]);
    expect(appliedAt(times, -1)).toBe(0);
    expect(appliedAt(times, 0)).toBe(1);
    expect(appliedAt(times, 700)).toBe(2);
    expect(appliedAt(times, 5000)).toBe(3);
    expect(clock(65_000)).toBe("1:05");
  });
});
