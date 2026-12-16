"use client";

import { useEffect, useRef, useState } from "react";
import { OPENING_COOKIE } from "@/lib/opening";
import { runOpening } from "./opening-engine";
import styles from "./opening.module.css";

let played = false;

export function Opening() {
  const [done, setDone] = useState(() => typeof window !== "undefined" && played);
  const rootRef = useRef<HTMLDivElement>(null);
  const skyRef = useRef<HTMLDivElement>(null);
  const nebulaRef = useRef<HTMLCanvasElement>(null);
  const starsRef = useRef<HTMLCanvasElement>(null);
  const skipRef = useRef<HTMLButtonElement>(null);
  const markRef = useRef<HTMLDivElement>(null);
  const ringRef = useRef<SVGPathElement>(null);
  const haloRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const [root, sky, nebula, stars, skip, mark, ring, halo] = [
      rootRef.current,
      skyRef.current,
      nebulaRef.current,
      starsRef.current,
      skipRef.current,
      markRef.current,
      ringRef.current,
      haloRef.current,
    ];
    if (!root || !sky || !nebula || !stars || !skip || !mark || !ring || !halo) {
      return;
    }
    document.cookie = `${OPENING_COOKIE}=1; path=/; samesite=lax`;
    if (getComputedStyle(root).visibility === "hidden") {
      played = true;
      root.style.display = "none";
      return;
    }
    root.dataset.running = "";
    const calm = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    return runOpening(
      { root, sky, nebula, stars, skip, mark, ring, halo },
      {
        calm,
        onDone: () => {
          played = true;
          setDone(true);
        },
      },
    );
  }, []);

  if (done) {
    return null;
  }

  return (
    <div ref={rootRef} className={styles.opening} data-opening="">
      <div ref={skyRef} className={styles.sky} aria-hidden="true">
        <canvas ref={nebulaRef} className={styles.canvas} />
        <canvas ref={starsRef} className={styles.canvas} />
      </div>
      <div ref={markRef} className={styles.mark} aria-hidden="true">
        <div ref={haloRef} className={styles.halo} />
        <svg viewBox="-8 -8 80 80">
          <path ref={ringRef} d="M37.69 53.25A22 22 0 1 1 53.25 37.69" fill="none" stroke="#ece7da" strokeWidth="8" strokeDasharray="104 104" strokeDashoffset="104" />
          <circle cx="47.56" cy="47.56" r="7" fill="#f2b04a" />
        </svg>
      </div>
      <button ref={skipRef} type="button" className={styles.skip}>
        Pular abertura
      </button>
    </div>
  );
}
