import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { QuestForm } from "@/components/quest-form";
import { getAreas, getCurrentUser } from "@/lib/api-server";
import { loginPath } from "@/lib/params";
import styles from "../form-page.module.css";

export const metadata: Metadata = { title: "Criar quest" };

export default async function NewQuestPage() {
  if (!(await getCurrentUser())) {
    redirect(loginPath("/nova"));
  }
  return (
    <>
      <div className={styles.heading}>
        <h1>Criar quest</h1>
        <p>Uma boa quest não se resolve com uma busca rápida. Ela faz alguém querer descer mais um nível.</p>
      </div>
      <QuestForm areas={await getAreas()} />
    </>
  );
}
