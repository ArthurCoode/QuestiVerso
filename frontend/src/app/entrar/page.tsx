import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { LoginForm } from "@/components/login-form";
import { getCurrentUser } from "@/lib/api-server";
import { safeReturnPath } from "@/lib/params";
import styles from "../form-page.module.css";

export const metadata: Metadata = { title: "Entrar", robots: { index: false } };

export default async function LoginPage({ searchParams }: PageProps<"/entrar">) {
  const returnTo = safeReturnPath((await searchParams).voltar);
  if (await getCurrentUser()) {
    redirect(returnTo);
  }
  return (
    <>
      <div className={styles.heading}>
        <h1>Entrar</h1>
        <p>Para criar quests, responder e dizer o que te fez pensar.</p>
      </div>
      <LoginForm returnTo={returnTo} />
    </>
  );
}
