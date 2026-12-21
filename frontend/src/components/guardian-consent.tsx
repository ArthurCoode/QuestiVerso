"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import type { AgeCheckStatus, GuardianRequest } from "@/lib/guardian";
import { loginPath } from "@/lib/params";
import { AgeCheckButton } from "./age-check-button";
import button from "./button.module.css";
import { FormMessage } from "./field";
import form from "./form.module.css";

type Viewer = { username: string; ageVerified: boolean } | null;

type Props = { code: string; request: GuardianRequest | null; viewer: Viewer; ageCheck: AgeCheckStatus | null };

export function GuardianConsent({ code, request, viewer, ageCheck }: Props) {
  const router = useRouter();
  const [decided, setDecided] = useState<{ consent: boolean; child: string } | null>(null);
  const [pending, setPending] = useState(false);
  const [message, setMessage] = useState("");
  const here = `/autorizar?codigo=${encodeURIComponent(code)}`;

  async function decide(consent: boolean) {
    setPending(true);
    setMessage("");
    try {
      await apiSend("POST", "/api/auth/guardian", { token: code, consent });
      setDecided({ consent, child: request?.childName ?? "" });
      router.refresh();
    } catch (error) {
      setMessage(error instanceof ApiError ? (error.fields.token ?? error.message) : "Não foi possível registrar agora.");
    } finally {
      setPending(false);
    }
  }

  if (decided) {
    return (
      <div className={form.form}>
        <p className={form.notice} role="status">
          {decided.consent
            ? `Pronto. ${decided.child} já pode publicar. Você acompanha tudo no painel do responsável.`
            : `Convite recusado. A conta de ${decided.child} continua sem publicar.`}
        </p>
        {decided.consent && (
          <Link href="/responsavel" className={`${button.button} ${button.primary} ${button.wide}`}>
            Abrir o painel do responsável
          </Link>
        )}
      </div>
    );
  }

  if (!request) {
    return (
      <div className={form.form}>
        <FormMessage>Este convite expirou ou já foi usado. A pessoa pode enviar um novo nas configurações da conta.</FormMessage>
      </div>
    );
  }

  const child = request.childName;

  const refuse = (
    <div>
      <button type="button" className={`${button.button} ${button.quiet} ${button.wide}`} disabled={pending} onClick={() => decide(false)}>
        Não sou responsável por {child}
      </button>
    </div>
  );

  const promises = (
    <ul className={form.footnote}>
      <li>A conta de {child} fica sempre privada e não aparece na busca para quem {child} não conhece.</li>
      <li>Você aprova quem pode seguir, define um limite de tempo por dia e um horário de descanso, e pode pausar a conta.</li>
      <li>Não há mensagens privadas no QuestiVerso. Imagens e vídeos de adolescentes passam pela moderação antes de aparecer.</li>
      <li>Você pode baixar os dados ou excluir a conta a qualquer momento.</li>
    </ul>
  );

  if (!viewer) {
    return (
      <div className={form.form}>
        {promises}
        <p className={form.notice}>
          Para autorizar, entre na sua conta do QuestiVerso ou crie uma. Ela é só sua e é por ela que você acompanha {child}.
        </p>
        <Link href={loginPath(here)} className={`${button.button} ${button.primary} ${button.wide}`}>
          Entrar para autorizar
        </Link>
        <Link href={`/cadastro?voltar=${encodeURIComponent(here)}`} className={`${button.button} ${button.quiet} ${button.wide}`}>
          Criar minha conta
        </Link>
        <FormMessage>{message}</FormMessage>
        {refuse}
      </div>
    );
  }

  if (viewer.username === request.childUsername) {
    return (
      <div className={form.form}>
        <FormMessage>Este link é para o seu responsável. Peça para ele abrir o e-mail que enviamos.</FormMessage>
      </div>
    );
  }

  if (!viewer.ageVerified) {
    return (
      <div className={form.form}>
        {promises}
        <p className={form.notice}>
          Antes de autorizar, confirme que você tem 18 anos ou mais. A verificação é feita por um serviço parceiro e leva poucos minutos. O
          QuestiVerso guarda só o resultado, não os seus documentos.
        </p>
        {ageCheck && !ageCheck.available ? (
          <FormMessage>A verificação de idade ainda não está disponível. Tente de novo mais tarde.</FormMessage>
        ) : (
          <AgeCheckButton returnTo={here} />
        )}
        {ageCheck?.verified && ageCheck.adult === false && (
          <FormMessage>A verificação não confirmou que você tem 18 anos ou mais, então não é possível autorizar.</FormMessage>
        )}
        {refuse}
      </div>
    );
  }

  return (
    <div className={form.form}>
      {promises}
      <FormMessage>{message}</FormMessage>
      <div>
        <button type="button" className={`${button.button} ${button.primary} ${button.wide}`} disabled={pending} onClick={() => decide(true)}>
          {pending ? "Registrando..." : `Autorizar ${child}`}
        </button>
      </div>
      {refuse}
    </div>
  );
}
