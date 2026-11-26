/** Rendu Canvas2D du plateau : décor, objets, effets. Une seule passe par image, sans allocation lourde. */
import { pieceSize } from '../core/geometry';
import type { Actor, SimEvent } from '../core/sim/actors';
import type { Simulation } from '../core/sim/simulation';
import type { LevelDef, Placement, WorldId } from '../core/types';
import { WORLD_H, WORLD_W } from '../core/types';
import type { Assets } from './assets';
import { fitCamera, type Camera } from './camera';
import * as D from './draw-entities';
import { PAL, WORLD_TINT } from './palette';
import { Particles } from './particles';

export interface Ghost {
  placement: Placement;
  valid: boolean;
}

export interface FrameState {
  level: LevelDef;
  sim: Simulation;
  editing: boolean;
  selected: number;
  ghost: Ghost | null;
  hiddenIndex: number;
}

const TRAIL = 26;

export class Renderer {
  readonly ctx: CanvasRenderingContext2D;
  cam: Camera = { scale: 1, ox: 0, oy: 0 };
  readonly particles = new Particles(520);
  private dpr = 1;
  private w = 1;
  private h = 1;
  private time = 0;
  private shake = 0;
  private flash = 0;
  private trail: { x: number; y: number }[] = [];
  private springSquash = new Map<number, number>();
  private gateOpen = new Map<number, number>();
  private goalLit = 0;
  private springHits: { x: number; y: number }[] = [];

  constructor(
    private readonly canvas: HTMLCanvasElement,
    private readonly assets: Assets,
  ) {
    const ctx = canvas.getContext('2d', { alpha: false });
    if (!ctx) throw new Error('Canvas 2D indisponible');
    this.ctx = ctx;
  }

  /** Plafond de densité de pixels, abaissé automatiquement si l'appareil peine. */
  private dprCap = 2;
  private slowTime = 0;
  private lastSize: [number, number, number, number] = [1, 1, 0, 0];

  /** Qualité adaptative : si les images durent trop longtemps, on réduit la résolution interne. */
  monitor(dt: number): void {
    this.slowTime = dt > 1 / 40 ? this.slowTime + dt : Math.max(0, this.slowTime - dt * 0.5);
    if (this.slowTime > 2 && this.dprCap > 1) {
      this.dprCap = Math.max(1, this.dprCap - 0.5);
      this.slowTime = 0;
      this.resize(...this.lastSize);
    }
  }

  get pixelRatio(): number {
    return this.dpr;
  }

  resize(cssW: number, cssH: number, topPad: number, bottomPad: number): void {
    this.lastSize = [cssW, cssH, topPad, bottomPad];
    // Sur mobile, on limite la densité de pixels pour garder 60 i/s.
    this.dpr = Math.min(this.dprCap, globalThis.devicePixelRatio || 1);
    this.w = cssW;
    this.h = cssH;
    this.canvas.width = Math.round(cssW * this.dpr);
    this.canvas.height = Math.round(cssH * this.dpr);
    this.canvas.style.width = `${cssW}px`;
    this.canvas.style.height = `${cssH}px`;
    const c = fitCamera(cssW, cssH - topPad - bottomPad, 10);
    this.cam = { scale: c.scale, ox: c.ox, oy: c.oy + topPad };
  }

  resetEffects(): void {
    this.particles.clear();
    this.trail = [];
    this.shake = 0;
    this.flash = 0;
    this.springSquash.clear();
    this.gateOpen.clear();
    this.goalLit = 0;
  }

  /** Transforme les événements de simulation en « jus » visuel. */
  onEvents(events: readonly SimEvent[]): void {
    const P = this.particles;
    for (const e of events) {
      switch (e.type) {
        case 'impact':
          if (e.speed > 3) P.emit(e.x, e.y, { n: Math.min(10, Math.round(e.speed)), speed: 1.6, life: 0.45, size: 0.05, color: PAL.paper, gravity: 4 });
          break;
        case 'domino':
          P.emit(e.x, e.y + 0.5, { n: 5, speed: 1.2, life: 0.5, size: 0.06, color: PAL.honeyLight, gravity: 3, kind: 'smoke' });
          break;
        case 'button':
          P.emit(e.x, e.y - 0.2, { n: 14, speed: 2.4, life: 0.6, size: 0.05, color: PAL.coral, kind: 'spark', spread: Math.PI, dir: -Math.PI / 2 });
          break;
        case 'gate':
          P.emit(e.x, e.y, { n: 18, speed: 1.8, life: 0.8, size: 0.09, color: '#8a6a50', gravity: 5, kind: 'smoke' });
          break;
        case 'release':
          P.emit(e.x, e.y, { n: 10, speed: 1.5, life: 0.5, size: 0.05, color: PAL.teal, kind: 'spark' });
          break;
        case 'explode':
          P.emit(e.x, e.y, { n: 60, speed: 7, life: 0.7, size: 0.07, color: '#ffd27a', gravity: 6, kind: 'spark' });
          P.emit(e.x, e.y, { n: 22, speed: 2.2, life: 1.4, size: 0.35, color: 'rgba(90,80,110,0.5)', kind: 'smoke' });
          P.emit(e.x, e.y, { n: 1, speed: 0, life: 0.35, size: 3.2, color: '#ffe9b0', kind: 'ring' });
          this.shake = Math.max(this.shake, 0.32);
          this.flash = Math.max(this.flash, 0.35);
          break;
        case 'spring':
          P.emit(e.x, e.y - 0.2, { n: 10, speed: 2.5, life: 0.4, size: 0.05, color: PAL.coral, kind: 'spark', spread: 1.4, dir: -Math.PI / 2 });
          break;
        case 'spark':
          P.emit(e.x, e.y, { n: 30, speed: 3.5, life: 0.8, size: 0.06, color: PAL.lumi, kind: 'spark' });
          P.emit(e.x, e.y, { n: 1, speed: 0, life: 0.4, size: 1.2, color: '#fff2b0', kind: 'ring' });
          break;
        case 'goal':
          P.emit(e.x, e.y, { n: 90, speed: 6, life: 1.4, size: 0.07, color: PAL.lumi, gravity: 2, kind: 'spark' });
          P.emit(e.x, e.y, { n: 1, speed: 0, life: 0.6, size: 4, color: '#fff2b0', kind: 'ring' });
          this.flash = 0.6;
          this.shake = Math.max(this.shake, 0.12);
          break;
        case 'lost':
          P.emit(e.x, e.y, { n: 12, speed: 1.5, life: 0.6, size: 0.12, color: 'rgba(160,170,210,0.5)', kind: 'smoke' });
          break;
        default:
          break;
      }
      if (e.type === 'spring') this.springHits.push({ x: e.x, y: e.y });
    }
  }

  frame(dt: number, s: FrameState): void {
    this.time += dt;
    this.particles.update(dt);
    this.shake = Math.max(0, this.shake - dt * 1.2);
    this.flash = Math.max(0, this.flash - dt * 1.6);
    const ctx = this.ctx;
    ctx.setTransform(this.dpr, 0, 0, this.dpr, 0, 0);
    this.drawBackdrop(s.level.world);

    const sx = (Math.random() - 0.5) * this.shake * this.cam.scale * 0.6;
    const sy = (Math.random() - 0.5) * this.shake * this.cam.scale * 0.6;
    const k = this.cam.scale * this.dpr;
    ctx.setTransform(k, 0, 0, k, (this.cam.ox + sx) * this.dpr, (this.cam.oy + sy) * this.dpr);
    this.drawBoard(s.level.world);
    if (s.editing) this.drawZones(s.level);
    this.drawActors(s, dt);
    this.springHits.length = 0;
    this.drawTrail(s.sim);
    this.drawParticles();
    if (s.ghost) this.drawGhost(s.ghost);

    ctx.setTransform(this.dpr, 0, 0, this.dpr, 0, 0);
    if (this.flash > 0) {
      ctx.fillStyle = `rgba(255, 236, 190, ${this.flash * 0.35})`;
      ctx.fillRect(0, 0, this.w, this.h);
    }
  }

  private drawBackdrop(world: WorldId): void {
    const ctx = this.ctx;
    const tint = WORLD_TINT[world] ?? WORLD_TINT.etabli!;
    ctx.fillStyle = tint.sky;
    ctx.fillRect(0, 0, this.w, this.h);
    const img = this.assets.get(`fond_${world}`);
    if (img) {
      const r = Math.max(this.w / img.width, this.h / img.height);
      const iw = img.width * r;
      const ih = img.height * r;
      ctx.globalAlpha = 0.55;
      ctx.drawImage(img, (this.w - iw) / 2, (this.h - ih) / 2, iw, ih);
      ctx.globalAlpha = 1;
    }
    const v = ctx.createRadialGradient(this.w / 2, this.h * 0.45, this.h * 0.2, this.w / 2, this.h / 2, this.h * 0.8);
    v.addColorStop(0, 'rgba(0,0,0,0)');
    v.addColorStop(1, 'rgba(5,6,18,0.7)');
    ctx.fillStyle = v;
    ctx.fillRect(0, 0, this.w, this.h);
  }

  private drawBoard(world: WorldId): void {
    const ctx = this.ctx;
    const img = this.assets.get(`fond_${world}`);
    ctx.save();
    ctx.beginPath();
    ctx.rect(0, 0, WORLD_W, WORLD_H);
    ctx.clip();
    if (img) {
      const r = Math.max(WORLD_W / img.width, WORLD_H / img.height);
      ctx.drawImage(img, (WORLD_W - img.width * r) / 2, (WORLD_H - img.height * r) / 2, img.width * r, img.height * r);
      ctx.fillStyle = 'rgba(12, 14, 32, 0.38)';
      ctx.fillRect(0, 0, WORLD_W, WORLD_H);
    } else {
      const g = ctx.createLinearGradient(0, 0, 0, WORLD_H);
      g.addColorStop(0, '#22284a');
      g.addColorStop(1, '#1a1530');
      ctx.fillStyle = g;
      ctx.fillRect(0, 0, WORLD_W, WORLD_H);
    }
    const tint = WORLD_TINT[world] ?? WORLD_TINT.etabli!;
    const glow = ctx.createRadialGradient(2, 1.5, 0.5, 2, 1.5, 12);
    glow.addColorStop(0, tint.glow);
    glow.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = glow;
    ctx.fillRect(0, 0, WORLD_W, WORLD_H);
    ctx.restore();
    ctx.strokeStyle = 'rgba(217, 164, 65, 0.55)';
    ctx.lineWidth = 0.06;
    ctx.strokeRect(-0.03, -0.03, WORLD_W + 0.06, WORLD_H + 0.06);
  }

  private drawZones(level: LevelDef): void {
    const ctx = this.ctx;
    const pulse = 0.5 + Math.sin(this.time * 2.4) * 0.15;
    for (const z of level.zones) {
      ctx.fillStyle = `rgba(79, 209, 197, ${0.1 + pulse * 0.08})`;
      ctx.fillRect(z.x, z.y, z.w, z.h);
      ctx.setLineDash([0.18, 0.12]);
      ctx.lineDashOffset = -this.time * 0.4;
      ctx.strokeStyle = `rgba(120, 240, 225, ${0.55 + pulse * 0.3})`;
      ctx.lineWidth = 0.04;
      ctx.strokeRect(z.x, z.y, z.w, z.h);
      ctx.setLineDash([]);
    }
  }

  private drawActors(s: FrameState, dt: number): void {
    const ctx = this.ctx;
    let placedIdx = -1;
    for (const a of s.sim.actors) {
      if (a.placed) placedIdx++;
      if (a.placed && placedIdx === s.hiddenIndex) continue;
      if (a.gone && a.kind !== 'goal' && a.kind !== 'gate') continue;
      if (a.kind === 'goal' && a.on) this.goalLit = Math.min(1, this.goalLit + dt * 2.5);
      ctx.save();
      ctx.translate(a.x, a.y);
      if (a.kind === 'seesaw') {
        D.drawSeesawStand(ctx, this.assets, a, this.time);
      }
      ctx.rotate((a.angle * Math.PI) / 180);
      this.drawOne(a, dt);
      ctx.restore();
      if (a.placed && s.editing && placedIdx === s.selected) this.drawSelection(a);
    }
  }

  private drawOne(a: Actor, dt: number): void {
    const ctx = this.ctx;
    switch (a.kind) {
      case 'wall':
        return D.drawWall(ctx, a);
      case 'plank':
      case 'seesaw':
        return D.drawPlank(ctx, this.assets, a);
      case 'domino':
        return D.drawDomino(ctx, this.assets, a);
      case 'crate':
        return D.drawCrate(ctx, this.assets, a);
      case 'weight':
        return D.drawWeight(ctx, this.assets, a);
      case 'spring': {
        let sq = this.springSquash.get(a.uid) ?? 0;
        if (this.springHits.some((h) => Math.abs(h.x - a.x) < 0.01 && Math.abs(h.y - a.y) < 0.01)) sq = 1;
        this.springSquash.set(a.uid, Math.max(0, sq - dt * 4));
        return D.drawSpring(ctx, this.assets, a, sq);
      }
      case 'fan':
        return D.drawFan(ctx, this.assets, a, this.time);
      case 'button':
        return D.drawButton(ctx, this.assets, a);
      case 'gate': {
        const t = a.on ? Math.min(1, (this.gateOpen.get(a.uid) ?? 0) + dt * 3) : 0;
        this.gateOpen.set(a.uid, t);
        return D.drawGate(ctx, this.assets, a, t);
      }
      case 'firecracker':
        return D.drawFirecracker(ctx, this.assets, a, this.time);
      case 'goal':
        return D.drawGoal(ctx, this.assets, a, this.time, this.goalLit);
      case 'spark':
        return D.drawSpark(ctx, this.assets, a, this.time);
      case 'ball':
        return D.drawBall(ctx, this.assets, a, this.time);
    }
  }

  private drawSelection(a: Actor): void {
    const ctx = this.ctx;
    ctx.save();
    ctx.translate(a.x, a.y);
    ctx.rotate((a.angle * Math.PI) / 180);
    ctx.strokeStyle = `rgba(255, 246, 216, ${0.6 + Math.sin(this.time * 6) * 0.3})`;
    ctx.lineWidth = 0.05;
    ctx.setLineDash([0.12, 0.08]);
    ctx.strokeRect(-a.w / 2 - 0.12, -a.h / 2 - 0.12, a.w + 0.24, a.h + 0.24);
    ctx.setLineDash([]);
    ctx.restore();
  }

  private drawTrail(sim: Simulation): void {
    const m = sim.mainBall();
    if (!m || !sim.launched) {
      this.trail = [];
      return;
    }
    if (!m.gone) {
      this.trail.push({ x: m.x, y: m.y });
      if (this.trail.length > TRAIL) this.trail.shift();
    } else if (this.trail.length) this.trail.shift();
    const ctx = this.ctx;
    ctx.save();
    ctx.globalCompositeOperation = 'lighter';
    for (let i = 1; i < this.trail.length; i++) {
      const p = this.trail[i]!;
      const q = this.trail[i - 1]!;
      const t = i / this.trail.length;
      ctx.strokeStyle = `rgba(255, 200, 90, ${t * 0.45})`;
      ctx.lineWidth = 0.08 + t * 0.32;
      ctx.lineCap = 'round';
      ctx.beginPath();
      ctx.moveTo(q.x, q.y);
      ctx.lineTo(p.x, p.y);
      ctx.stroke();
    }
    ctx.restore();
  }

  private drawParticles(): void {
    const ctx = this.ctx;
    ctx.save();
    for (const p of this.particles.pool) {
      if (!p.alive) continue;
      const t = p.life / p.max;
      if (p.kind === 'ring') {
        ctx.strokeStyle = p.color;
        ctx.globalAlpha = t * 0.8;
        ctx.lineWidth = 0.08 * t + 0.01;
        ctx.beginPath();
        ctx.arc(p.x, p.y, p.size * (1 - t) + 0.1, 0, Math.PI * 2);
        ctx.stroke();
        continue;
      }
      ctx.globalCompositeOperation = p.kind === 'smoke' ? 'source-over' : 'lighter';
      ctx.globalAlpha = p.kind === 'smoke' ? t * 0.6 : t;
      ctx.fillStyle = p.color;
      const r = p.kind === 'smoke' ? p.size * (1.6 - t) : p.size * (0.4 + t * 0.6);
      ctx.beginPath();
      ctx.arc(p.x, p.y, r, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.restore();
  }

  private drawGhost(g: Ghost): void {
    const ctx = this.ctx;
    const p = g.placement;
    const { w, h } = pieceSize(p.kind);
    ctx.save();
    ctx.translate(p.x, p.y);
    ctx.rotate((p.angle * Math.PI) / 180);
    ctx.globalAlpha = 0.85;
    const fake = { kind: p.kind, w, h, r: 0, x: p.x, y: p.y, angle: p.angle, on: true } as Actor;
    this.drawOne(fake, 0);
    ctx.globalAlpha = 1;
    ctx.strokeStyle = g.valid ? 'rgba(255,246,216,0.9)' : 'rgba(255,90,80,0.95)';
    ctx.lineWidth = 0.05;
    ctx.strokeRect(-w / 2 - 0.1, -h / 2 - 0.1, w + 0.2, h + 0.2);
    ctx.restore();
  }
}
