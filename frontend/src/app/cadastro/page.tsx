import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { RegisterForm } from "@/components/register-form";
import { getCurrentUser } from "@/lib/api-server";
import { safeReturnPath } from "@/lib/params";
import styles from "../form-page.module.css";

export const metadata: Metadata = { title: "Criar conta", robots: { index: false } };

export default async function RegisterPage({ searchParams }: PageProps<"/cadastro">) {
  const returnTo = safeReturnPath((await searchParams).voltar);
  if (await getCurrentUser()) {
    redirect(returnTo);
  }
  return (
    <>
      <div className={styles.heading}>
        <h1>Criar conta</h1>
        <p>Entre para o grupo de quem prefere uma boa pergunta a uma resposta pronta.</p>
      </div>
      <RegisterForm returnTo={returnTo} />
    </>
  );
}
