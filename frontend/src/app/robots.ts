import type { MetadataRoute } from "next";
import { absolute, SITE_URL } from "@/lib/site";

export default function robots(): MetadataRoute.Robots {
  return {
    rules: [
      {
        userAgent: "*",
        allow: "/",
        disallow: ["/api/", "/nova", "/quest/*/editar", "/configuracoes", "/conta", "/moderacao"],
      },
    ],
    sitemap: absolute("/sitemap.xml"),
    host: SITE_URL,
  };
}
