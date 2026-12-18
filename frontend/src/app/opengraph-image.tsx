import { ImageResponse } from "next/og";
import { Canvas, INK, Levels, Mark, OG_SIZE, ogFonts } from "@/lib/og";

export const alt = "QuestiVerso, o universo das perguntas: grandes perguntas respondidas da Superfície ao Abismo";
export const size = OG_SIZE;
export const contentType = "image/png";

const LEVEL_NAMES = ["Superfície", "Órbita", "Mergulho", "Abismo"];

export default async function Image() {
  return new ImageResponse(
    <Canvas>
      <div style={{ display: "flex", flex: 1, alignItems: "center", gap: 56 }}>
        <Mark size={260} />
        <div style={{ display: "flex", flexDirection: "column", gap: 18 }}>
          <div style={{ display: "flex", fontFamily: "Space Grotesk", fontSize: 92, fontWeight: 500, letterSpacing: -3 }}>
            questi<span style={{ color: INK.amber, fontWeight: 700 }}>verso</span>
          </div>
          <div style={{ display: "flex", fontFamily: "Space Grotesk", fontSize: 40, fontWeight: 500, color: INK.soft }}>o universo das perguntas</div>
        </div>
      </div>
      <div style={{ display: "flex", flexDirection: "column", gap: 14 }}>
        <Levels reached={[true, true, true, true]} width={252} />
        <div style={{ display: "flex", gap: 10 }}>
          {LEVEL_NAMES.map((name) => (
            <div key={name} style={{ display: "flex", width: 252, fontSize: 24, color: INK.soft }}>
              {name}
            </div>
          ))}
        </div>
      </div>
    </Canvas>,
    { ...size, fonts: await ogFonts() },
  );
}
