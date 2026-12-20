import type { Metadata } from "next";
import Link from "next/link";
import { redirect } from "next/navigation";
import { FollowRequests } from "@/components/follow-requests";
import { Icon } from "@/components/icons";
import styles from "@/components/profile.module.css";
import { getCurrentUser, getFollowRequests } from "@/lib/api-server";
import { loginPath } from "@/lib/params";

export const metadata: Metadata = { title: "Pedidos para seguir", robots: { index: false } };

export default async function FollowRequestsPage() {
  const user = await getCurrentUser();
  if (!user) {
    redirect(loginPath("/pedidos"));
  }
  const requests = await getFollowRequests();
  return (
    <div className={styles.page}>
      <header className={styles.listHeader}>
        <Link href={`/u/${user.username}`} aria-label="Voltar ao seu perfil">
          <Icon name="back" />
        </Link>
        <div>
          <h1>Pedidos para seguir</h1>
          <small>Só quem você aceitar vê suas quests e respostas.</small>
        </div>
      </header>
      <FollowRequests key={user.id} people={requests.items} privateProfile={user.privateProfile} />
    </div>
  );
}
