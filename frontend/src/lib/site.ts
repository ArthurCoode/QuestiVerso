export const SITE_URL = (process.env.SITE_URL || "https://questi-verso.vercel.app").replace(/\/+$/, "");
export const SITE_NAME = "QuestiVerso";
export const SITE_TAGLINE = "o universo das perguntas";
export const SITE_DESCRIPTION =
  "Grandes perguntas de ciência, filosofia e matemática respondidas em quatro níveis de profundidade, da Superfície ao Abismo. Pergunte, responda e pense junto.";

export const SHARE_IMAGE = { url: "/opengraph-image", width: 1200, height: 630, alt: "QuestiVerso, o universo das perguntas" };

export function absolute(path: string): string {
  if (/^https?:\/\//.test(path)) {
    return path;
  }
  return `${SITE_URL}${path.startsWith("/") ? path : `/${path}`}`;
}

export function jsonLd(data: unknown): string {
  return JSON.stringify(data).replace(/</g, "\\u003c").replace(/\u2028/g, "\\u2028").replace(/\u2029/g, "\\u2029");
}
