import type { Metadata } from "next";
import Link from "next/link";
import { redirect } from "next/navigation";
import { NotificationList } from "@/components/notification-list";
import styles from "@/components/notifications.module.css";
import { getCurrentUser, getNotifications } from "@/lib/api-server";
import { loginPath } from "@/lib/params";

export const metadata: Metadata = { title: "Avisos", robots: { index: false } };

export default async function NotificationsPage() {
  const user = await getCurrentUser();
  if (!user) {
    redirect(loginPath("/notificacoes"));
  }
  const page = await getNotifications();
  return (
    <div className={styles.page}>
      <h1>Avisos</h1>
      <NotificationList firstPage={page} />
      <p className={styles.soft}>
        Avisos com mais de 90 dias são apagados. Escolha quais receber em <Link href="/configuracoes#avisos">Configurações</Link>.
      </p>
    </div>
  );
}
