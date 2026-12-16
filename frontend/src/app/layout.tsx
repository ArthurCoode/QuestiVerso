import type { Metadata, Viewport } from "next";
import { Inter, Space_Grotesk } from "next/font/google";
import { Suspense, type ReactNode } from "react";
import "katex/dist/katex.min.css";
import "./globals.css";
import { Nav } from "@/components/nav";
import { getCurrentUser } from "@/lib/api-server";

const spaceGrotesk = Space_Grotesk({ subsets: ["latin"], variable: "--font-space-grotesk" });
const inter = Inter({ subsets: ["latin"], variable: "--font-inter" });

export const metadata: Metadata = {
  title: { default: "QuestiVerso, o universo das perguntas", template: "%s | QuestiVerso" },
  description: "Grandes perguntas respondidas em quatro níveis de profundidade, da Superfície ao Abismo.",
};

export const viewport: Viewport = { themeColor: "#0e0f14", viewportFit: "cover" };

export default async function RootLayout({ children }: { children: ReactNode }) {
  const user = await getCurrentUser();
  return (
    <html lang="pt-BR" className={`${spaceGrotesk.variable} ${inter.variable}`}>
      <body>
        <a href="#conteudo" className="skip-link">
          Ir para o conteúdo
        </a>
        <div className="app">
          <main id="conteudo" className="view" tabIndex={-1}>
            {children}
          </main>
          <Suspense>
            <Nav username={user?.username ?? null} />
          </Suspense>
        </div>
      </body>
    </html>
  );
}
