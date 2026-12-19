"use client";

import { useEffect } from "react";
import button from "@/components/button.module.css";
import { Stage } from "@/components/stage";
import { reportError } from "@/lib/report-error";

export default function ErrorPage({ error }: { error: Error & { digest?: string } }) {
  useEffect(() => {
    reportError("render", error, error.digest);
  }, [error]);

  return (
    <div role="alert" style={{ height: "100%" }}>
      <Stage
        art="what_breaks"
        title="Não conseguimos carregar esta página"
        lead={`O problema é do nosso lado. Espere um instante e tente de novo.${error.digest ? ` Se continuar, informe o código ${error.digest}.` : ""}`}
      >
        <button type="button" className={`${button.button} ${button.primary}`} onClick={() => window.location.reload()}>
          Tentar de novo
        </button>
      </Stage>
    </div>
  );
}
