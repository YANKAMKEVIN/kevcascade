/** Rendu Canvas2D du plateau : décor, objets, effets. Une seule passe par image, sans allocation lourde. */
import { pieceSize } from '../core/geometry';
import type { Actor, SimEvent } from '../core/sim/actors';
import type { Simulation } from '../core/sim/simulation';
import type { LevelDef, Placement, WorldId } from '../core/types';
import type { Assets } from './assets';
import { fitCamera, type Camera } from './camera';
import * as D from './draw-entities';
import { Backdrop, paintBackdrop, paintBoard } from './backdrop';
import { PAL } from './palette';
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
/** Couleurs de traînée précalculées (évite une chaîne CSS neuve par segment et par image). */
const TRAIL_STYLES = Array.from({ length: 16 }, (_, i) => `rgba(255, 200, 90, ${((i / 15) * 0.45).toFixed(3)})`);

export class Renderer {
  readonly ctx: CanvasRenderingContext2D;
  cam: Camera = { scale: 1, ox: 0, oy: 0 };
  readonly particles = new Particles(520);
  private readonly backdrop: Backdrop;
  private dpr = 1;
  private w = 1;
  private h = 1;
  private time = 0;
  private shake = 0;
  private flash = 0;
  /** Traînée : tampon circulaire (aucune allocation par image). */
  private readonly trailXY = new Float64Array(TRAIL * 2);
  private trailHead = 0;
  private trailLen = 0;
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
    this.backdrop = new Backdrop(assets);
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
    this.trailLen = 0;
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
    this.drawBoard(s.level.world, sx, sy);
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
    if (this.backdrop.ensure(world, this.w, this.h, this.dpr, this.cam.scale)) {
      ctx.setTransform(1, 0, 0, 1, 0, 0);
      this.backdrop.drawScreen(ctx);
      ctx.setTransform(this.dpr, 0, 0, this.dpr, 0, 0);
    } else paintBackdrop(ctx, this.assets.get(`fond_${world}`), world, this.w, this.h);
  }

  private drawBoard(world: WorldId, sx: number, sy: number): void {
    const ctx = this.ctx;
    const k = this.cam.scale * this.dpr;
    const ox = (this.cam.ox + sx) * this.dpr;
    const oy = (this.cam.oy + sy) * this.dpr;
    const cached = this.backdrop.ensure(world, this.w, this.h, this.dpr, this.cam.scale);
    if (cached) {
      ctx.setTransform(1, 0, 0, 1, 0, 0);
      this.backdrop.drawBoard(ctx, ox, oy, k);
    }
    ctx.setTransform(k, 0, 0, k, ox, oy);
    if (!cached) paintBoard(ctx, this.assets.get(`fond_${world}`), world);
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
      this.trailLen = 0;
      return;
    }
    if (!m.gone) {
      this.trailXY[this.trailHead * 2] = m.x;
      this.trailXY[this.trailHead * 2 + 1] = m.y;
      this.trailHead = (this.trailHead + 1) % TRAIL;
      this.trailLen = Math.min(TRAIL, this.trailLen + 1);
    } else if (this.trailLen > 0) this.trailLen--;
    const n = this.trailLen;
    if (n < 2) return;
    const ctx = this.ctx;
    const xy = this.trailXY;
    // Indice (dans le tampon) du i-ème point, du plus ancien (0) au plus récent (n - 1).
    const at = (i: number): number => ((this.trailHead - n + i + TRAIL) % TRAIL) * 2;
    ctx.save();
    ctx.globalCompositeOperation = 'lighter';
    ctx.lineCap = 'round';
    for (let i = 1; i < n; i++) {
      const p = at(i);
      const q = at(i - 1);
      const t = i / n;
      ctx.strokeStyle = TRAIL_STYLES[Math.min(TRAIL_STYLES.length - 1, Math.round(t * (TRAIL_STYLES.length - 1)))]!;
      ctx.lineWidth = 0.08 + t * 0.32;
      ctx.beginPath();
      ctx.moveTo(xy[q]!, xy[q + 1]!);
      ctx.lineTo(xy[p]!, xy[p + 1]!);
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
