import type { MetadataRoute } from "next";
import { getPublicAreas, getSitemap } from "@/lib/api-server";
import { absolute } from "@/lib/site";

export const revalidate = 3600;

export default async function sitemap(): Promise<MetadataRoute.Sitemap> {
  const [content, areas] = await Promise.all([getSitemap(), getPublicAreas()]);
  const pages: MetadataRoute.Sitemap = [
    { url: absolute("/"), changeFrequency: "hourly", priority: 1 },
    { url: absolute("/explorar"), changeFrequency: "hourly", priority: 0.9 },
    { url: absolute("/salas"), changeFrequency: "hourly", priority: 0.5 },
    { url: absolute("/rituais"), changeFrequency: "daily", priority: 0.6 },
    { url: absolute("/termos"), changeFrequency: "yearly", priority: 0.2 },
    { url: absolute("/privacidade"), changeFrequency: "yearly", priority: 0.2 },
    { url: absolute("/seguranca"), changeFrequency: "yearly", priority: 0.3 },
    ...(areas ?? []).map((area) => ({ url: absolute(`/explorar?area=${area.slug}`), changeFrequency: "daily" as const, priority: 0.8 })),
  ];
  const quests: MetadataRoute.Sitemap = (content?.quests ?? []).map((quest) => ({
    url: absolute(`/quest/${quest.id}`),
    lastModified: quest.updatedAt,
    changeFrequency: "weekly",
    priority: 0.8,
  }));
  const people: MetadataRoute.Sitemap = (content?.people ?? []).map((person) => ({
    url: absolute(`/u/${person.username}`),
    lastModified: person.updatedAt,
    changeFrequency: "weekly",
    priority: 0.5,
  }));
  return [...pages, ...quests, ...people];
}
