import { ImageResponse } from "next/og";
import { getPublicProfile } from "@/lib/api-server";
import { backendAsset, Brand, Canvas, INK, OG_SIZE, ogFonts } from "@/lib/og";
import { excerpt } from "@/lib/plain-text";

export const alt = "O perfil desta pessoa no QuestiVerso";
export const size = OG_SIZE;
export const contentType = "image/png";

function Count({ value, label }: { value: number; label: string }) {
  return (
    <div style={{ display: "flex", flexDirection: "column" }}>
      <div style={{ display: "flex", fontSize: 50, fontWeight: 600 }}>{value}</div>
      <div style={{ display: "flex", fontSize: 24, color: INK.soft }}>{label}</div>
    </div>
  );
}

export default async function Image({ params }: { params: Promise<{ username: string }> }) {
  const profile = await getPublicProfile((await params).username);
  const fonts = await ogFonts();
  if (!profile) {
    return new ImageResponse(
      <Canvas>
        <Brand />
      </Canvas>,
      { ...size, fonts },
    );
  }
  const photo = backendAsset(profile.avatar);
  return new ImageResponse(
    <Canvas>
      <Brand />
      <div style={{ display: "flex", flex: 1, alignItems: "center", gap: 48 }}>
        {photo ? (
          // eslint-disable-next-line @next/next/no-img-element
          <img src={photo} alt="" width={220} height={220} style={{ borderRadius: 110, border: `4px solid ${INK.amber}`, objectFit: "cover" }} />
        ) : (
          <div
            style={{
              display: "flex",
              alignItems: "center",
              justifyContent: "center",
              width: 220,
              height: 220,
              borderRadius: 110,
              background: INK.raised,
              border: `4px solid ${INK.amber}`,
              fontFamily: "Space Grotesk",
              fontSize: 110,
              fontWeight: 700,
            }}
          >
            {profile.displayName.charAt(0).toUpperCase()}
          </div>
        )}
        <div style={{ display: "flex", flexDirection: "column", gap: 10, flex: 1 }}>
          <div style={{ display: "block", fontFamily: "Space Grotesk", fontSize: 68, fontWeight: 700, letterSpacing: -2, lineClamp: 1 }}>{profile.displayName}</div>
          <div style={{ display: "flex", fontSize: 30, color: INK.soft }}>@{profile.username}</div>
          {profile.bio ? <div style={{ display: "block", fontSize: 28, lineHeight: 1.35, marginTop: 8, lineClamp: 2 }}>{excerpt(profile.bio, 120)}</div> : null}
        </div>
      </div>
      <div style={{ display: "flex", gap: 64 }}>
        <Count value={profile.counts.quests} label={profile.counts.quests === 1 ? "quest" : "quests"} />
        <Count value={profile.counts.answers} label={profile.counts.answers === 1 ? "resposta" : "respostas"} />
        <Count value={profile.counts.followers} label={profile.counts.followers === 1 ? "seguidor" : "seguidores"} />
      </div>
    </Canvas>,
    { ...size, fonts },
  );
}
