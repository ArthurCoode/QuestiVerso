import type { Metadata } from "next";
import { ForgotPasswordForm } from "@/components/email-forms";
import { Stage } from "@/components/stage";

export const metadata: Metadata = { title: "Esqueci a senha", robots: { index: false } };

export default function ForgotPasswordPage() {
  return (
    <Stage art="what_if" title="Esqueci a senha" lead="Informe o e-mail da conta e enviaremos um link para você criar uma senha nova.">
      <ForgotPasswordForm />
    </Stage>
  );
}
