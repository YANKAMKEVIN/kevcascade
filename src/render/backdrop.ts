/**
 * Décor statique (fond d'écran + fond du plateau) pré-rendu dans des calques hors écran.
 * Avant : deux dégradés recréés et deux grandes images redessinées à chaque image ;
 * maintenant : deux drawImage par image, et le calque n'est refait qu'au redimensionnement,
 * au changement de monde ou quand l'illustration finit de charger.
 */
import type { WorldId } from '../core/types';
import { WORLD_H, WORLD_W } from '../core/types';
import type { Assets } from './assets';
import { WORLD_TINT } from './palette';

type Layer = { canvas: HTMLCanvasElement; ctx: CanvasRenderingContext2D };
export type LayerFactory = (w: number, h: number) => Layer | null;

const defaultFactory: LayerFactory = (w, h) => {
  if (typeof document === 'undefined') return null;
  const canvas = document.createElement('canvas');
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext('2d');
  return ctx ? { canvas, ctx } : null;
};

/** Clé d'invalidation : tout ce dont dépend le décor. */
export function backdropKey(world: WorldId, cssW: number, cssH: number, dpr: number, scale: number, hasImage: boolean): string {
  return `${world}|${cssW}|${cssH}|${dpr}|${scale.toFixed(4)}|${hasImage ? 1 : 0}`;
}

/** Marge (m) autour du plateau incluse dans le calque, pour le cadre doré. */
const PAD = 0.1;

export class Backdrop {
  private key = '';
  private screen: Layer | null = null;
  private board: Layer | null = null;
  /** Nombre de reconstructions (exposé pour les tests de non-régression perf). */
  rebuilds = 0;

  constructor(
    private readonly assets: Assets,
    private readonly factory: LayerFactory = defaultFactory,
  ) {}

  /** Prépare les calques si nécessaire. Renvoie false si le pré-rendu est indisponible. */
  ensure(world: WorldId, cssW: number, cssH: number, dpr: number, scale: number): boolean {
    const img = this.assets.get(`fond_${world}`);
    const key = backdropKey(world, cssW, cssH, dpr, scale, !!img);
    if (key === this.key && this.screen && this.board) return true;
    const pw = Math.max(1, Math.round(cssW * dpr));
    const ph = Math.max(1, Math.round(cssH * dpr));
    const k = scale * dpr;
    this.screen = this.factory(pw, ph);
    this.board = this.factory(Math.max(1, Math.ceil((WORLD_W + PAD * 2) * k)), Math.max(1, Math.ceil((WORLD_H + PAD * 2) * k)));
    if (!this.screen || !this.board) return false;
    this.key = key;
    this.rebuilds++;
    this.screen.ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    paintBackdrop(this.screen.ctx, img, world, cssW, cssH);
    this.board.ctx.setTransform(k, 0, 0, k, PAD * k, PAD * k);
    paintBoard(this.board.ctx, img, world);
    return true;
  }

  /** Dessine le fond d'écran (repère en pixels physiques). */
  drawScreen(ctx: CanvasRenderingContext2D): void {
    if (this.screen) ctx.drawImage(this.screen.canvas, 0, 0);
  }

  /** Dessine le plateau à l'origine (ox, oy) en pixels physiques (secousse comprise). */
  drawBoard(ctx: CanvasRenderingContext2D, ox: number, oy: number, k: number): void {
    if (this.board) ctx.drawImage(this.board.canvas, ox - PAD * k, oy - PAD * k);
  }
}

export function paintBackdrop(ctx: CanvasRenderingContext2D, img: HTMLImageElement | null, world: WorldId, w: number, h: number): void {
  const tint = WORLD_TINT[world] ?? WORLD_TINT.etabli!;
  ctx.fillStyle = tint.sky;
  ctx.fillRect(0, 0, w, h);
  if (img) {
    const r = Math.max(w / img.width, h / img.height);
    const iw = img.width * r;
    const ih = img.height * r;
    ctx.globalAlpha = 0.55;
    ctx.drawImage(img, (w - iw) / 2, (h - ih) / 2, iw, ih);
    ctx.globalAlpha = 1;
  }
  const v = ctx.createRadialGradient(w / 2, h * 0.45, h * 0.2, w / 2, h / 2, h * 0.8);
  v.addColorStop(0, 'rgba(0,0,0,0)');
  v.addColorStop(1, 'rgba(5,6,18,0.7)');
  ctx.fillStyle = v;
  ctx.fillRect(0, 0, w, h);
}

export function paintBoard(ctx: CanvasRenderingContext2D, img: HTMLImageElement | null, world: WorldId): void {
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
