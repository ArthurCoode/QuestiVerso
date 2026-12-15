import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { Avatar } from "@/components/avatar";
import { LogoutButton } from "@/components/logout-button";
import { Stage } from "@/components/stage";
import { getCurrentUser } from "@/lib/api-server";
import { loginPath } from "@/lib/params";
import styles from "./conta.module.css";

export const metadata: Metadata = { title: "Conta", robots: { index: false } };

export default async function AccountPage() {
  const user = await getCurrentUser();
  if (!user) {
    redirect(loginPath("/conta"));
  }
  return (
    <Stage art="what_if" title="Sua conta">
      <div className={styles.profile}>
        <Avatar name={user.displayName} size="large" />
        <div>
          <p className={styles.name}>{user.displayName}</p>
          <p className={styles.soft}>@{user.username}</p>
          <p className={styles.soft}>{user.email}</p>
        </div>
      </div>
      <p className={styles.soft}>Seu perfil, com suas quests e quem você segue, chega em breve.</p>
      <LogoutButton />
    </Stage>
  );
}
