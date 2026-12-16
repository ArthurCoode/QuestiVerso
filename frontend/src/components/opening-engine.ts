import {
  CALM_END,
  cameraAt,
  clamp,
  DOT,
  inOut,
  lerp,
  outCubic,
  smooth,
  speed,
  TARGET,
  TIMES,
  type Camera,
} from "@/lib/opening";

export type OpeningParts = {
  root: HTMLElement;
  sky: HTMLElement;
  nebula: HTMLCanvasElement;
  stars: HTMLCanvasElement;
  skip: HTMLButtonElement;
  mark: HTMLElement;
  ring: SVGPathElement;
  halo: HTMLElement;
};

type Star = { z0: number; seed: number; tint: string; size: number };

type Box = { left: number; top: number; width: number };

const TINTS = ["236,231,218", "236,231,218", "236,231,218", "200,222,245", "127,180,230", "242,176,74"];
const RING_LENGTH = 104;

const VERTEX = "attribute vec2 p;void main(){gl_Position=vec4(p,0.,1.);}";

const FRAGMENT = `precision highp float;
uniform vec2 res;uniform float zoom,fade,warp,time;uniform vec2 cam,target;
float h(vec2 p){p=fract(p*vec2(123.34,456.21));p+=dot(p,p+45.32);return fract(p.x*p.y);}
float n2(vec2 p){vec2 i=floor(p),f=fract(p);vec2 u=f*f*(3.-2.*f);return mix(mix(h(i),h(i+vec2(1,0)),u.x),mix(h(i+vec2(0,1)),h(i+vec2(1,1)),u.x),u.y);}
float fbm(vec2 p){float v=0.,a=.5;mat2 m=mat2(1.6,1.2,-1.2,1.6);for(int i=0;i<5;i++){v+=a*n2(p);p=m*p+vec2(3.1,1.7);a*=.5;}return v;}
float layer(vec2 uv,float z,float freq,float seed){float a=fract(z),k=floor(z);
vec2 oA=vec2(k*17.31+seed,k*9.17),oB=vec2((k+1.)*17.31+seed,(k+1.)*9.17);
float A=fbm(uv*freq*exp2(-a)+oA);float B=fbm(uv*freq*exp2(1.-a)+oB);return mix(A,B,a);}
void main(){
vec2 uv=(gl_FragCoord.xy-.5*res)/res.y;float r0=length(uv);
float nz=zoom*.45;
float n=layer(uv,nz,1.5,0.);
float m=layer(uv+vec2(4.2,1.3),nz,.8,7.);
float d=layer(uv,zoom*.85,3.4,31.);
vec3 col=vec3(.012,.02,.022);
float neb=smoothstep(.38,.95,n);
col+=mix(vec3(.04,.17,.18),vec3(.16,.27,.52),smoothstep(.3,.72,m))*neb*1.05;
col+=vec3(.5,.62,.8)*pow(smoothstep(.62,1.,n),3.)*.35;
float dust=pow(smoothstep(.5,1.,d),2.2);
col+=vec3(.95,.62,.25)*dust*(.14+.55*warp);
float s=exp(zoom);
vec2 p=cam+uv/s-target;
float ca=.55,sa=sin(ca),cc=cos(ca);p=mat2(cc,-sa,sa,cc)*p;p.y*=1.75;
float r=length(p)*9.;float th=atan(p.y,p.x);
float arms=pow(.5+.5*cos(2.*th-5.2*log(r+.02)+time*.06),3.);
float disk=exp(-r*2.)*(1.-exp(-r*24.));
float mott=.55+.9*fbm(p*38.+3.);
float g=(arms*.9+.12)*disk*mott;
float core=exp(-r*13.);
float gf=1.-smoothstep(2.3,4.,zoom);
col+=(vec3(.5,.66,.92)*g*1.05+vec3(1.,.72,.36)*core*1.5)*gf;
col*=1.-.55*smoothstep(.35,1.25,r0);
col*=1.+warp*.45;
gl_FragColor=vec4(col*fade,1.);}`;

const hash = (n: number) => {
  const x = Math.sin(n) * 43758.5453;
  return x - Math.floor(x);
};

const isShown = (element: Element) => element.getClientRects().length > 0;

class Nebula {
  private gl: WebGLRenderingContext;
  private uniforms: Record<string, WebGLUniformLocation | null> = {};

  constructor(gl: WebGLRenderingContext) {
    this.gl = gl;
    const compile = (type: number, source: string) => {
      const shader = gl.createShader(type);
      if (!shader) {
        throw new Error("shader");
      }
      gl.shaderSource(shader, source);
      gl.compileShader(shader);
      if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) {
        throw new Error(gl.getShaderInfoLog(shader) ?? "shader");
      }
      return shader;
    };
    const program = gl.createProgram();
    gl.attachShader(program, compile(gl.VERTEX_SHADER, VERTEX));
    gl.attachShader(program, compile(gl.FRAGMENT_SHADER, FRAGMENT));
    gl.linkProgram(program);
    if (!gl.getProgramParameter(program, gl.LINK_STATUS)) {
      throw new Error("program");
    }
    gl.useProgram(program);
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
    const position = gl.getAttribLocation(program, "p");
    gl.enableVertexAttribArray(position);
    gl.vertexAttribPointer(position, 2, gl.FLOAT, false, 0, 0);
    for (const name of ["res", "zoom", "fade", "warp", "time", "cam", "target"]) {
      this.uniforms[name] = gl.getUniformLocation(program, name);
    }
  }

  resize(width: number, height: number) {
    this.gl.viewport(0, 0, width, height);
  }

  draw(t: number, camera: Camera, warp: number, fade: number, width: number, height: number) {
    const { gl, uniforms } = this;
    gl.uniform2f(uniforms.res!, width, height);
    gl.uniform1f(uniforms.zoom!, camera.zoom);
    gl.uniform1f(uniforms.fade!, fade);
    gl.uniform1f(uniforms.warp!, warp);
    gl.uniform1f(uniforms.time!, t);
    gl.uniform2f(uniforms.cam!, camera.camX, camera.camY);
    gl.uniform2f(uniforms.target!, TARGET.x, TARGET.y);
    gl.drawArrays(gl.TRIANGLES, 0, 3);
  }
}

export function runOpening(parts: OpeningParts, options: { calm: boolean; onDone: () => void }): () => void {
  const { root, sky, nebula, stars: starCanvas, skip, mark, ring, halo } = parts;
  const context = starCanvas.getContext("2d");
  let sceneDetail = 1;
  let nebulaLayer: Nebula | null = null;
  try {
    const gl = nebula.getContext("webgl", { antialias: false, alpha: false, depth: false, powerPreference: "high-performance" });
    nebulaLayer = gl ? new Nebula(gl) : null;
  } catch {
    nebulaLayer = null;
  }
  if (!nebulaLayer) {
    nebula.style.background = "radial-gradient(60% 50% at 62% 58%, #1d3a4a, #0c1211 60%, #000)";
  }

  let width = 0;
  let height = 0;
  let ratio = 1;
  let size = 120;
  let slot: Box = { left: 16, top: 16, width: 26 };
  let slotMark: SVGElement | null = null;
  let rises: HTMLElement[] = [];
  let starList: Star[] = [];
  let portal = { x: 0, y: 0 };

  function makeStars() {
    const count = Math.round(clamp(((width * height) / 850) * sceneDetail, 300, 1500));
    starList = Array.from({ length: count }, (_, i) => ({
      z0: hash(i * 7.91 + 1.3),
      seed: hash(i * 1.37 + 9.1) * 1000,
      tint: TINTS[Math.floor(hash(i * 3.17 + 0.5) * TINTS.length)]!,
      size: 0.45 + Math.pow(hash(i * 5.3), 3) * 1.7,
    }));
  }

  function layout() {
    width = window.innerWidth;
    height = window.innerHeight;
    ratio = Math.min(window.devicePixelRatio || 1, 2);
    starCanvas.width = Math.round(width * ratio);
    starCanvas.height = Math.round(height * ratio);
    const nebulaScale = 0.5 * Math.min(window.devicePixelRatio || 1, 1.5) * sceneDetail;
    nebula.width = Math.max(2, Math.round(width * nebulaScale));
    nebula.height = Math.max(2, Math.round(height * nebulaScale));
    nebulaLayer?.resize(nebula.width, nebula.height);
    size = clamp(Math.min(width, height) * 0.26, 92, 180);
    mark.style.width = mark.style.height = `${size}px`;
    if (slotMark) {
      slotMark.style.opacity = "";
    }
    slotMark = [...document.querySelectorAll<SVGElement>("[data-brand-mark]")].find(isShown) ?? null;
    const box = slotMark?.getBoundingClientRect();
    slot = box ? { left: box.left, top: box.top, width: box.width } : { left: width / 2 - 12, top: 16, width: 24 };
    rises = [...document.querySelectorAll<HTMLElement>("[data-opening-rise], article[data-quest]")]
      .filter((element) => isShown(element) && element.getBoundingClientRect().top < height)
      .slice(0, 8);
    makeStars();
  }

  function drawStars(t: number, camera: Camera, velocity: number, light: number) {
    if (!context) {
      return;
    }
    context.setTransform(ratio, 0, 0, ratio, 0, 0);
    context.clearRect(0, 0, width, height);
    context.globalCompositeOperation = "lighter";
    context.lineCap = "round";
    const focal = Math.min(width, height) * 0.42;
    const spreadX = width / Math.min(width, height);
    const spreadY = height / Math.min(width, height);
    const depth = camera.zoom * 0.24;
    const tail = velocity * 0.03 + 0.0012;
    for (let i = 0; i < starList.length; i++) {
      const star = starList[i]!;
      const travelled = star.z0 - depth;
      const cycle = Math.floor(travelled);
      const z = 0.035 + (travelled - cycle) * 0.965;
      const x = (hash(star.seed + cycle * 13.1) * 2 - 1) * 1.7 * spreadX;
      const y = (hash(star.seed * 1.7 + cycle * 7.3) * 2 - 1) * 1.7 * spreadY;
      const px = camera.x + (x / z) * focal;
      const py = camera.y + (y / z) * focal;
      if (px < -60 || px > width + 60 || py < -60 || py > height + 60) {
        continue;
      }
      const alpha = smooth(1, 0.78, z) * light;
      if (alpha <= 0.01) {
        continue;
      }
      const behind = Math.min(1, z + tail);
      const qx = camera.x + (x / behind) * focal;
      const qy = camera.y + (y / behind) * focal;
      const thickness = Math.min(3.4, star.size * (0.32 / z));
      context.globalAlpha = Math.min(1, alpha * (0.55 + 0.45 / (z * 3 + 0.2)));
      if (Math.hypot(px - qx, py - qy) < 1.2) {
        context.fillStyle = `rgb(${star.tint})`;
        context.beginPath();
        context.arc(px, py, thickness * 0.6, 0, Math.PI * 2);
        context.fill();
      } else {
        context.strokeStyle = `rgb(${star.tint})`;
        context.lineWidth = thickness;
        context.beginPath();
        context.moveTo(qx, qy);
        context.lineTo(px, py);
        context.stroke();
      }
    }
    const shown = smooth(1.4, 2.6, t) * (1 - smooth(3.86, 4.05, t)) * light;
    if (shown > 0.01) {
      const dot = (7 / 80) * size;
      const radius = lerp(1.1, dot, inOut(clamp((t - 2.5) / 1.35, 0, 1)));
      const glow = radius * (5 + 7 * clamp(velocity / 2.7, 0, 1));
      context.globalAlpha = shown;
      const gradient = context.createRadialGradient(camera.x, camera.y, 0, camera.x, camera.y, glow);
      gradient.addColorStop(0, "rgba(255,226,170,0.95)");
      gradient.addColorStop(0.18, "rgba(242,176,74,0.55)");
      gradient.addColorStop(1, "rgba(242,176,74,0)");
      context.fillStyle = gradient;
      context.beginPath();
      context.arc(camera.x, camera.y, glow, 0, Math.PI * 2);
      context.fill();
      context.globalAlpha = shown * 0.35;
      context.strokeStyle = "rgb(242,176,74)";
      context.lineWidth = 1;
      context.beginPath();
      context.moveTo(camera.x - glow * 2.2, camera.y);
      context.lineTo(camera.x + glow * 2.2, camera.y);
      context.stroke();
      context.globalAlpha = shown;
      context.globalCompositeOperation = "source-over";
      context.fillStyle = "#f2b04a";
      context.beginPath();
      context.arc(camera.x, camera.y, radius, 0, Math.PI * 2);
      context.fill();
    }
    context.globalAlpha = 1;
    context.globalCompositeOperation = "source-over";
  }

  function placeMark(t: number, camera: Camera) {
    const settle = inOut(clamp((t - TIMES.ring) / 0.85, 0, 1));
    let x = lerp(camera.x - DOT * size, width / 2 - size / 2, settle);
    let y = lerp(camera.y - DOT * size, height / 2 - size / 2, settle);
    let scale = 1;
    const fly = inOut(clamp((t - TIMES.reveal) / (TIMES.revealEnd - TIMES.reveal), 0, 1));
    if (fly > 0) {
      x = lerp(x, slot.left, fly);
      y = lerp(y, slot.top, fly);
      scale = lerp(1, slot.width / size, fly);
    } else {
      portal = { x: x + DOT * size, y: y + DOT * size };
    }
    mark.style.transform = `translate(${x.toFixed(2)}px, ${y.toFixed(2)}px) scale(${scale.toFixed(4)})`;
    mark.style.opacity = String(t >= TIMES.revealEnd ? 0 : smooth(3.82, 3.9, t));
    ring.setAttribute("stroke-dashoffset", (RING_LENGTH * (1 - outCubic(clamp((t - TIMES.ring) / 0.75, 0, 1)))).toFixed(2));
    const pulse = 1 + 0.08 * Math.sin(clamp((t - TIMES.ringEnd) / 0.3, 0, 1) * Math.PI);
    halo.style.opacity = String(smooth(3.85, 4.15, t) * (1 - smooth(TIMES.reveal, TIMES.reveal + 0.55, t)));
    halo.style.transform = `translate(-50%, -50%) scale(${pulse.toFixed(3)})`;
    if (slotMark) {
      slotMark.style.opacity = t >= TIMES.revealEnd ? "" : "0";
    }
  }

  function openPortal(t: number) {
    const open = inOut(clamp((t - TIMES.reveal) / (TIMES.revealEnd - TIMES.reveal - 0.05), 0, 1));
    const corners = [
      Math.hypot(portal.x, portal.y),
      Math.hypot(width - portal.x, portal.y),
      Math.hypot(portal.x, height - portal.y),
      Math.hypot(width - portal.x, height - portal.y),
    ];
    const radius = open * Math.max(...corners);
    const mask = open > 0 ? `radial-gradient(circle at ${portal.x.toFixed(1)}px ${portal.y.toFixed(1)}px, transparent ${radius.toFixed(1)}px, #000 ${(radius + 1.5).toFixed(1)}px)` : "";
    sky.style.setProperty("mask-image", mask);
    sky.style.setProperty("-webkit-mask-image", mask);
    const zoomIn = `scale(${(1 + 0.18 * open).toFixed(4)})`;
    nebula.style.transform = zoomIn;
    starCanvas.style.transform = zoomIn;
    root.style.pointerEvents = open > 0 ? "none" : "";
    rises.forEach((element, index) => {
      const rise = outCubic(clamp((t - 5.12 - index * 0.05) / 0.5, 0, 1));
      element.style.opacity = rise >= 1 ? "" : rise.toFixed(3);
      element.style.transform = rise >= 1 ? "" : `translateY(${((1 - rise) * 14).toFixed(1)}px)`;
    });
  }

  function render(t: number) {
    const camera = cameraAt(t, width, height);
    const velocity = speed(t);
    const warp = clamp((velocity - 0.3) / 2.4, 0, 1);
    const light = smooth(0, 0.7, t);
    nebulaLayer?.draw(t, camera, warp, light * (1 - 0.6 * smooth(3.7, 4.7, t)), nebula.width, nebula.height);
    drawStars(t, camera, velocity, light * (1 - 0.5 * smooth(4.2, 5.0, t)));
    skip.style.opacity = String(smooth(0.3, 0.7, t) * (1 - smooth(4.6, 4.9, t)));
    skip.style.visibility = t > 4.9 ? "hidden" : "";
    placeMark(t, camera);
    openPortal(t);
  }

  let calmDrawn = false;
  function renderCalm(t: number) {
    if (!calmDrawn) {
      const still = cameraAt(TIMES.ringEnd, width, height);
      nebulaLayer?.draw(TIMES.ringEnd, still, 0, 0.4, nebula.width, nebula.height);
      drawStars(TIMES.ringEnd, still, 0.04, 0.5);
      mark.style.transform = `translate(${width / 2 - size / 2}px, ${height / 2 - size / 2}px)`;
      ring.setAttribute("stroke-dashoffset", "0");
      halo.style.opacity = "0.6";
      calmDrawn = true;
    }
    mark.style.opacity = String(smooth(0, 0.35, t) * (1 - smooth(1.0, 1.4, t)));
    root.style.opacity = String(1 - smooth(1.0, 1.4, t));
    root.style.pointerEvents = t > 1.0 ? "none" : "";
  }

  let start = 0;
  let frame = 0;
  let pausedAt: number | null = null;
  let finished = false;
  let slowFrames = 0;
  let lastNow = 0;
  const end = options.calm ? CALM_END : TIMES.end;

  function finish() {
    if (finished) {
      return;
    }
    finished = true;
    cancelAnimationFrame(frame);
    rises.forEach((element) => {
      element.style.opacity = "";
      element.style.transform = "";
    });
    if (slotMark) {
      slotMark.style.opacity = "";
    }
    options.onDone();
  }

  function tick(now: number) {
    const t = (now - start) / 1000;
    if (!options.calm && lastNow && t < 2 && now - lastNow > 45) {
      slowFrames += 1;
      if (slowFrames === 12 && sceneDetail === 1) {
        sceneDetail = 0.6;
        layout();
      }
    }
    lastNow = now;
    if (options.calm) {
      renderCalm(t);
    } else {
      render(t);
    }
    if (t >= end) {
      finish();
      return;
    }
    frame = requestAnimationFrame(tick);
  }

  function skipAhead() {
    if (finished || options.calm) {
      return;
    }
    const t = (performance.now() - start) / 1000;
    if (t < TIMES.ringEnd) {
      start -= (TIMES.ringEnd - t) * 1000;
    }
  }

  const onSkip = (event: Event) => {
    event.stopPropagation();
    skipAhead();
  };
  const onKey = (event: KeyboardEvent) => {
    if (["Escape", "Enter", " "].includes(event.key)) {
      event.preventDefault();
      skipAhead();
    }
  };
  const onResize = () => layout();
  const onVisibility = () => {
    if (finished) {
      return;
    }
    if (document.hidden) {
      cancelAnimationFrame(frame);
      pausedAt = performance.now();
    } else if (pausedAt !== null) {
      start += performance.now() - pausedAt;
      pausedAt = null;
      lastNow = 0;
      frame = requestAnimationFrame(tick);
    }
  };

  skip.addEventListener("click", onSkip);
  sky.addEventListener("click", skipAhead);
  window.addEventListener("keydown", onKey);
  window.addEventListener("resize", onResize);
  document.addEventListener("visibilitychange", onVisibility);

  layout();
  start = performance.now();
  frame = requestAnimationFrame(tick);

  return () => {
    cancelAnimationFrame(frame);
    skip.removeEventListener("click", onSkip);
    sky.removeEventListener("click", skipAhead);
    window.removeEventListener("keydown", onKey);
    window.removeEventListener("resize", onResize);
    document.removeEventListener("visibilitychange", onVisibility);
    rises.forEach((element) => {
      element.style.opacity = "";
      element.style.transform = "";
    });
    if (slotMark) {
      slotMark.style.opacity = "";
    }
  };
}
