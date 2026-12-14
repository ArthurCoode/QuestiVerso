"use client";

import styles from "./form-page.module.css";
import button from "@/components/button.module.css";

export default function ErrorPage() {
  return (
    <>
      <div className={styles.heading} role="alert">
        <h1>Não conseguimos carregar esta página</h1>
        <p>O problema é do nosso lado. Espere um instante e tente de novo.</p>
      </div>
      <button type="button" className={`${button.button} ${button.primary}`} onClick={() => window.location.reload()}>
        Tentar de novo
      </button>
    </>
  );
}
