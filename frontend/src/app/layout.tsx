import type { Metadata, Viewport } from "next";
import { Inter, Space_Grotesk } from "next/font/google";
import { Suspense, type ReactNode } from "react";
import "katex/dist/katex.min.css";
import "./globals.css";
import { Nav } from "@/components/nav";
import { EmailBanner, GuardianBanner } from "@/components/email-banner";
import { ErrorReporter } from "@/components/error-reporter";
import { JsonLd } from "@/components/json-ld";
import { TermsGate } from "@/components/terms-gate";
import { UsageGuard } from "@/components/usage-guard";
import { getCurrentUser } from "@/lib/api-server";
import { SITE_DESCRIPTION, SITE_NAME, SITE_TAGLINE, SITE_URL } from "@/lib/site";
import { siteGraph } from "@/lib/structured-data";

const spaceGrotesk = Space_Grotesk({ subsets: ["latin"], variable: "--font-space-grotesk" });
const inter = Inter({ subsets: ["latin"], variable: "--font-inter" });

const verification = {
  google: process.env.GOOGLE_SITE_VERIFICATION || undefined,
  other: process.env.BING_SITE_VERIFICATION ? { "msvalidate.01": process.env.BING_SITE_VERIFICATION } : undefined,
};

export const metadata: Metadata = {
  metadataBase: new URL(SITE_URL),
  title: { default: `${SITE_NAME}, ${SITE_TAGLINE}`, template: `%s | ${SITE_NAME}` },
  description: SITE_DESCRIPTION,
  applicationName: SITE_NAME,
  keywords: ["perguntas", "ciência", "filosofia", "matemática", "física", "curiosidade", "rede social de perguntas", "divulgação científica"],
  openGraph: { type: "website", siteName: SITE_NAME, locale: "pt_BR", title: `${SITE_NAME}, ${SITE_TAGLINE}`, description: SITE_DESCRIPTION },
  twitter: { card: "summary_large_image", title: `${SITE_NAME}, ${SITE_TAGLINE}`, description: SITE_DESCRIPTION },
  robots: { index: true, follow: true, googleBot: { index: true, follow: true, "max-image-preview": "large", "max-snippet": -1 } },
  appleWebApp: { capable: true, title: SITE_NAME, statusBarStyle: "black-translucent" },
  formatDetection: { telephone: false },
  verification,
};

export const viewport: Viewport = { themeColor: "#0e0f14", viewportFit: "cover" };

export default async function RootLayout({ children }: { children: ReactNode }) {
  const user = await getCurrentUser();
  return (
    <html lang="pt-BR" className={`${spaceGrotesk.variable} ${inter.variable}`}>
      <body>
        <JsonLd data={siteGraph()} />
        <a href="#conteudo" className="skip-link">
          Ir para o conteúdo
        </a>
        <div className="app">
          <main id="conteudo" className="view" tabIndex={-1}>
            {user && !user.emailVerified && <EmailBanner email={user.email} />}
            {user?.guardianPending && <GuardianBanner />}
            {children}
          </main>
          <Suspense>
            <Nav username={user?.username ?? null} />
          </Suspense>
        </div>
        {user && !user.termsAccepted && <TermsGate />}
        {user?.minor && !user.guardianPending && <UsageGuard />}
        <ErrorReporter />
      </body>
    </html>
  );
}
