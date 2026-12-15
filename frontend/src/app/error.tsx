"use client";

import button from "@/components/button.module.css";
import { Stage } from "@/components/stage";

export default function ErrorPage() {
  return (
    <div role="alert" style={{ height: "100%" }}>
      <Stage art="what_breaks" title="Não conseguimos carregar esta página" lead="O problema é do nosso lado. Espere um instante e tente de novo.">
        <button type="button" className={`${button.button} ${button.primary}`} onClick={() => window.location.reload()}>
          Tentar de novo
        </button>
      </Stage>
    </div>
  );
}
