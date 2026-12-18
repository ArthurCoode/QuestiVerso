import { ImageResponse } from "next/og";
import { getPublicQuest } from "@/lib/api-server";
import { depthOf } from "@/lib/card";
import { backendAsset, Brand, Canvas, INK, Levels, OG_SIZE, ogFonts, titleSize } from "@/lib/og";
import { TYPES } from "@/lib/vocabulary";

export const alt = "A pergunta desta quest no QuestiVerso, com os níveis já respondidos";
export const size = OG_SIZE;
export const contentType = "image/png";

export default async function Image({ params }: { params: Promise<{ id: string }> }) {
  const quest = await getPublicQuest((await params).id);
  const fonts = await ogFonts();
  if (!quest) {
    return new ImageResponse(
      <Canvas>
        <Brand />
      </Canvas>,
      { ...size, fonts },
    );
  }
  const depth = depthOf(quest.contributionCounts);
  const answers = Object.values(quest.contributionCounts).reduce((sum, count) => sum + count, 0);
  const blue = ["counterfactual", "what_if", "frontier"].includes(quest.type);
  return new ImageResponse(
    <Canvas background={backendAsset(quest.image)}>
      <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between" }}>
        <Brand />
        <div
          style={{
            display: "flex",
            padding: "10px 18px",
            borderRadius: 10,
            fontSize: 24,
            fontWeight: 600,
            letterSpacing: 1,
            textTransform: "uppercase",
            background: blue ? "transparent" : INK.amber,
            color: blue ? INK.blue : INK.ground,
            border: blue ? `2px solid ${INK.blue}` : "2px solid transparent",
          }}
        >
          {TYPES[quest.type].name}
        </div>
      </div>
      <div style={{ display: "flex", flex: 1, alignItems: "center" }}>
        <div
          style={{
            display: "block",
            fontFamily: "Space Grotesk",
            fontSize: titleSize(quest.title),
            fontWeight: 700,
            lineHeight: 1.12,
            letterSpacing: -1.5,
            lineClamp: 4,
          }}
        >
          {quest.title}
        </div>
      </div>
      <div style={{ display: "flex", alignItems: "flex-end", justifyContent: "space-between", gap: 40 }}>
        <div style={{ display: "flex", flexDirection: "column", gap: 14 }}>
          <Levels reached={depth.reached} />
          <div style={{ display: "flex", fontSize: 26, color: INK.soft }}>
            {answers > 0 ? `${depth.answered} de 4 níveis · ${answers} ${answers === 1 ? "resposta" : "respostas"}` : "Seja a primeira resposta"}
          </div>
        </div>
        <div style={{ display: "flex", flexDirection: "column", alignItems: "flex-end", gap: 6 }}>
          <div style={{ display: "flex", fontSize: 26, fontWeight: 600 }}>{quest.author.displayName}</div>
          <div style={{ display: "flex", fontSize: 22, color: INK.soft }}>{quest.areas.map((area) => area.name).join(" · ")}</div>
        </div>
      </div>
    </Canvas>,
    { ...size, fonts },
  );
}
