"use client";

import { useEffect, useRef } from "react";
import { paintArt } from "@/lib/art";
import type { QuestType } from "@/lib/types";

type Props = { type: QuestType; animate?: boolean; className?: string };

const FRAME_INTERVAL = 1000 / 30;

export function QuestArt({ type, animate = false, className }: Props) {
  const canvasRef = useRef<HTMLCanvasElement>(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) {
      return;
    }
    const still = window.matchMedia("(prefers-reduced-motion: reduce)");
    let visible = false;
    let frame = 0;
    let last = 0;

    const draw = (time = performance.now()) => paintArt(canvas, type, 1 + time / 1000);

    const tick = (time: number) => {
      frame = 0;
      if (!visible || still.matches || document.hidden) {
        return;
      }
      if (time - last >= FRAME_INTERVAL) {
        last = time;
        draw(time);
      }
      frame = requestAnimationFrame(tick);
    };

    const start = () => {
      if (animate && visible && !still.matches && frame === 0) {
        frame = requestAnimationFrame(tick);
      }
    };

    const resize = new ResizeObserver(() => draw());
    const intersection = new IntersectionObserver(([entry]) => {
      visible = entry?.isIntersecting ?? false;
      start();
    });
    const onVisibility = () => start();

    draw();
    resize.observe(canvas);
    intersection.observe(canvas);
    still.addEventListener("change", start);
    document.addEventListener("visibilitychange", onVisibility);

    return () => {
      cancelAnimationFrame(frame);
      resize.disconnect();
      intersection.disconnect();
      still.removeEventListener("change", start);
      document.removeEventListener("visibilitychange", onVisibility);
    };
  }, [type, animate]);

  return <canvas ref={canvasRef} className={className} aria-hidden="true" />;
}
