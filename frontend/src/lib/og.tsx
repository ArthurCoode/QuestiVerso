import { readFile } from "node:fs/promises";
import { join } from "node:path";
import type { ReactNode } from "react";

export const OG_SIZE = { width: 1200, height: 630 };

export const INK = { ground: "#0e0f14", raised: "#171922", line: "#262938", chalk: "#eceae3", soft: "#9a9ca8", amber: "#f2b544", blue: "#7cc4e8" };

const BACKEND = process.env.BACKEND_URL ?? "http://localhost:8080";

export function backendAsset(path: string | null | undefined): string | null {
  return path ? `${BACKEND}${path}` : null;
}

export async function ogFonts() {
  const read = (file: string) => readFile(join(process.cwd(), "src/assets/fonts", file));
  const [title, titleMedium, text, textBold] = await Promise.all([
    read("space-grotesk-latin-700-normal.woff"),
    read("space-grotesk-latin-500-normal.woff"),
    read("inter-latin-400-normal.woff"),
    read("inter-latin-600-normal.woff"),
  ]);
  return [
    { name: "Space Grotesk", data: title, weight: 700 as const, style: "normal" as const },
    { name: "Space Grotesk", data: titleMedium, weight: 500 as const, style: "normal" as const },
    { name: "Inter", data: text, weight: 400 as const, style: "normal" as const },
    { name: "Inter", data: textBold, weight: 600 as const, style: "normal" as const },
  ];
}

export function Mark({ size }: { size: number }) {
  return (
    <svg width={size} height={size} viewBox="-8 -8 80 80">
      <path d="M37.69 53.25A22 22 0 1 1 53.25 37.69" fill="none" stroke={INK.chalk} strokeWidth="8" />
      <circle cx="47.56" cy="47.56" r="7" fill="#f2b04a" />
    </svg>
  );
}

export function Brand({ size = 34 }: { size?: number }) {
  return (
    <div style={{ display: "flex", alignItems: "center", gap: size * 0.4 }}>
      <Mark size={size * 1.5} />
      <div style={{ display: "flex", fontFamily: "Space Grotesk", fontSize: size, fontWeight: 500, color: INK.chalk, letterSpacing: -1 }}>
        questi<span style={{ color: INK.amber, fontWeight: 700 }}>verso</span>
      </div>
    </div>
  );
}

export function Levels({ reached, width = 112 }: { reached: boolean[]; width?: number }) {
  const opacity = [1, 0.75, 0.55, 0.4];
  return (
    <div style={{ display: "flex", gap: 10 }}>
      {reached.map((on, index) => (
        <div key={index} style={{ width, height: 10, borderRadius: 5, background: on ? INK.amber : INK.line, opacity: on ? opacity[index] : 1 }} />
      ))}
    </div>
  );
}

export function Canvas({ children, background }: { children: ReactNode; background?: string | null }) {
  return (
    <div
      style={{
        position: "relative",
        display: "flex",
        width: "100%",
        height: "100%",
        background: INK.ground,
        fontFamily: "Inter",
        color: INK.chalk,
      }}
    >
      {background ? (
        // eslint-disable-next-line @next/next/no-img-element
        <img src={background} alt="" width={1200} height={630} style={{ position: "absolute", inset: 0, width: 1200, height: 630, objectFit: "cover" }} />
      ) : null}
      <div
        style={{
          position: "absolute",
          inset: 0,
          display: "flex",
          background: background
            ? "linear-gradient(180deg, rgba(14,15,20,0.55) 0%, rgba(14,15,20,0.88) 55%, #0e0f14 100%)"
            : "radial-gradient(70% 90% at 100% 0%, rgba(242,181,68,0.22), rgba(242,181,68,0) 60%), radial-gradient(60% 80% at 0% 100%, rgba(124,196,232,0.16), rgba(124,196,232,0) 60%)",
        }}
      />
      <div style={{ position: "relative", display: "flex", flexDirection: "column", width: "100%", height: "100%", padding: "56px 64px" }}>{children}</div>
    </div>
  );
}

export function titleSize(text: string): number {
  return text.length <= 50 ? 72 : text.length <= 90 ? 60 : text.length <= 140 ? 50 : 42;
}
