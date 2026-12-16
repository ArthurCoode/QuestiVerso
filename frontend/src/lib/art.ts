import type { QuestType } from "./types";

type Painter = (x: CanvasRenderingContext2D, w: number, h: number, t: number) => void;

const AMBER = "#f2b544";
const BLUE = "#7cc4e8";
const CHALK = "#eceae3";
const TAU = Math.PI * 2;

function seeded(seed: number): () => number {
  let s = seed;
  return () => {
    s = (Math.imul(s ^ (s >>> 15), 2246822519) + 0x6d2b79f5) | 0;
    return (s >>> 0) / 4294967296;
  };
}

function ridge(x: CanvasRenderingContext2D, w: number, h: number, t: number, i: number, n: number) {
  const y = h * (0.17 + i * 0.0175);
  const k = Math.sin((i / n) * Math.PI);
  x.beginPath();
  for (let j = 0; j <= 90; j++) {
    const u = j / 90;
    const d = (u - 0.5) * 5.2;
    const v = Math.exp(-d * d) * k * h * 0.15 * (0.6 + 0.4 * Math.sin(u * 23 + i * 1.7 + t) * Math.cos(u * 11 - i + t * 0.6));
    x.lineTo(u * w, y - Math.abs(v));
  }
}

export const PAINTERS: Record<QuestType, Painter> = {
  how_why(x, w, h, t) {
    const n = 30;
    x.lineWidth = w * 0.0042;
    for (let i = 0; i < n; i++) {
      ridge(x, w, h, t, i, n);
      x.lineTo(w, h * 0.8);
      x.lineTo(0, h * 0.8);
      x.fillStyle = "#1d2030";
      x.fill();
      ridge(x, w, h, t, i, n);
      x.strokeStyle = i % 6 === 3 ? AMBER : CHALK;
      x.stroke();
    }
  },
  counterfactual(x, w, h, t) {
    const ox = w * 0.5;
    const oy = h * 0.44;
    x.lineCap = "round";
    for (let i = 0; i < 22; i++) {
      const f = i / 21 - 0.5;
      const s = Math.sin(t * 0.5 + i * 0.6) * 0.03;
      x.beginPath();
      x.moveTo(ox, oy);
      x.bezierCurveTo(w * 0.5, h * 0.3, w * (0.5 + f * 0.5), h * 0.28, w * (0.5 + (f + s) * 1.9), h * -0.02);
      x.strokeStyle = i === 6 ? AMBER : BLUE;
      x.globalAlpha = i === 6 ? 1 : 0.3 + 0.5 * Math.abs(f);
      x.lineWidth = i === 6 ? w * 0.016 : w * 0.006;
      x.stroke();
    }
    x.globalAlpha = 1;
    x.beginPath();
    x.moveTo(w * 0.5, h);
    x.lineTo(ox, oy);
    x.strokeStyle = AMBER;
    x.lineWidth = w * 0.016;
    x.stroke();
    x.beginPath();
    x.arc(ox, oy, w * 0.04, 0, TAU);
    x.fillStyle = CHALK;
    x.fill();
  },
  frontier(x, w, h, t) {
    const r = seeded(7);
    for (let i = 0; i < 620; i++) {
      const angle = r() * TAU + t * 0.05 * (r() + 0.3);
      const radius = Math.pow(r(), 0.65) * w * 0.62;
      const matter = r() < 0.84;
      x.beginPath();
      x.arc(w * 0.5 + Math.cos(angle) * radius, h * 0.33 + Math.sin(angle) * radius * 0.8, w * (0.003 + r() * 0.011), 0, TAU);
      x.fillStyle = matter ? AMBER : BLUE;
      x.globalAlpha = 0.35 + r() * 0.65;
      x.fill();
    }
    x.globalAlpha = 1;
  },
  paradox(x, w, h, t) {
    const radius = w * 0.25;
    x.lineWidth = w * 0.0045;
    x.globalAlpha = 0.75;
    for (let i = 0; i < 46; i++) {
      const angle = (i / 46) * TAU + t * 0.12;
      x.beginPath();
      x.ellipse(
        w * 0.5 + Math.cos(angle) * radius * 0.82,
        h * 0.33 + Math.sin(angle) * radius * 0.82,
        radius,
        radius * (0.55 + 0.45 * Math.abs(Math.cos(angle * 0.5))),
        angle,
        0,
        TAU,
      );
      x.strokeStyle = i % 2 ? AMBER : CHALK;
      x.stroke();
    }
    x.globalAlpha = 1;
  },
  what_if(x, w, h, t) {
    const cx = w * (0.5 + 0.1 * Math.sin(t * 0.4));
    const cy = h * 0.33;
    for (let i = -2; i < 19; i++) {
      for (let j = -2; j < 24; j++) {
        let px = (i / 16) * w;
        let py = (j / 30) * h * 1.02;
        const dx = px - cx;
        const dy = py - cy;
        const d = Math.hypot(dx, dy) + 1;
        const pull = Math.min(0.82, (w * w * 0.032) / (d * d));
        px -= dx * pull;
        py -= dy * pull;
        x.beginPath();
        x.arc(px, py, w * (0.0055 + pull * 0.011), 0, TAU);
        x.fillStyle = pull > 0.3 ? AMBER : CHALK;
        x.globalAlpha = Math.min(1, 0.45 + pull * 0.6);
        x.fill();
      }
    }
    x.globalAlpha = 1;
    x.beginPath();
    x.arc(cx, cy, w * 0.085, 0, TAU);
    x.fillStyle = AMBER;
    x.fill();
  },
  what_breaks(x, w, h, t) {
    const r = seeded(3);
    for (let i = 0; i < 17; i++) {
      const y = h * (0.07 + i * 0.034);
      const offset = (r() - 0.5) * w * 0.34 * Math.sin(t * 0.5 + i * 0.9);
      const half = Math.sqrt(Math.max(0, 1 - Math.pow((i - 8) / 8.8, 2))) * w * 0.4;
      x.fillStyle = i % 5 === 2 ? BLUE : i % 7 === 4 ? CHALK : AMBER;
      x.fillRect(w * 0.5 - half + offset, y, half * 2, h * 0.025);
    }
  },
  steelman(x, w, h, t) {
    const cx = w * 0.5;
    const cy = h * 0.33;
    const radius = w * 0.21;
    x.lineWidth = w * 0.005;
    x.globalAlpha = 0.75;
    for (let i = 0; i < 34; i++) {
      const band = (i / 33 - 0.5) * h * 0.72;
      const side = band < 0 ? -1 : 1;
      x.beginPath();
      for (let j = 0; j <= 80; j++) {
        const px = (j / 80) * w;
        const dx = px - cx;
        const bulge = Math.exp((-dx * dx) / (radius * radius * 1.9));
        const y =
          cy +
          band +
          side * bulge * radius * 1.12 * Math.exp(-Math.abs(band) / (radius * 1.3)) +
          Math.sin(j * 0.16 - t * 1.3 + i * 0.5) * h * 0.004;
        x.lineTo(px, y);
      }
      x.strokeStyle = i % 4 ? CHALK : BLUE;
      x.stroke();
    }
    x.globalAlpha = 1;
    x.beginPath();
    x.arc(cx, cy, radius * 0.92, 0, TAU);
    x.fillStyle = AMBER;
    x.fill();
  },
};

export function paintArt(canvas: HTMLCanvasElement, type: QuestType, time: number): void {
  const ratio = Math.min(window.devicePixelRatio || 1, 2);
  const width = canvas.clientWidth;
  const height = canvas.clientHeight;
  if (!width || !height) {
    return;
  }
  const pixelWidth = Math.round(width * ratio);
  const pixelHeight = Math.round(height * ratio);
  if (canvas.width !== pixelWidth || canvas.height !== pixelHeight) {
    canvas.width = pixelWidth;
    canvas.height = pixelHeight;
  }
  const context = canvas.getContext("2d");
  if (!context) {
    return;
  }
  context.setTransform(ratio, 0, 0, ratio, 0, 0);
  context.clearRect(0, 0, width, height);
  PAINTERS[type](context, width, height, time);
}
