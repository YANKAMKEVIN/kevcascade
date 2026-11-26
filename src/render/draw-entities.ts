/** Dessin des objets du niveau, en coordonnées monde (1 unité = 1 m). */
import { DIM } from '../core/geometry';
import type { Actor } from '../core/sim/actors';
import type { Assets, AssetName } from './assets';
import { PAL } from './palette';

type Ctx = CanvasRenderingContext2D;

function rr(ctx: Ctx, x: number, y: number, w: number, h: number, r: number): void {
  const k = Math.min(r, w / 2, h / 2);
  ctx.beginPath();
  ctx.moveTo(x + k, y);
  ctx.arcTo(x + w, y, x + w, y + h, k);
  ctx.arcTo(x + w, y + h, x, y + h, k);
  ctx.arcTo(x, y + h, x, y, k);
  ctx.arcTo(x, y, x + w, y, k);
  ctx.closePath();
}

/** Dessine une image centrée (taille w×h) ou rien si absente. */
function sprite(ctx: Ctx, assets: Assets, name: AssetName, w: number, h: number, dy = 0): boolean {
  const img = assets.get(name);
  if (!img) return false;
  ctx.drawImage(img, -w / 2, -h / 2 + dy, w, h);
  return true;
}

function woodBox(ctx: Ctx, w: number, h: number, top: string, bottom: string): void {
  const g = ctx.createLinearGradient(0, -h / 2, 0, h / 2);
  g.addColorStop(0, top);
  g.addColorStop(1, bottom);
  ctx.fillStyle = g;
  rr(ctx, -w / 2, -h / 2, w, h, Math.min(0.08, h / 3));
  ctx.fill();
  ctx.strokeStyle = 'rgba(255,230,190,0.25)';
  ctx.lineWidth = 0.025;
  ctx.beginPath();
  ctx.moveTo(-w / 2 + 0.06, -h / 2 + 0.03);
  ctx.lineTo(w / 2 - 0.06, -h / 2 + 0.03);
  ctx.stroke();
}

export function drawWall(ctx: Ctx, a: Actor): void {
  woodBox(ctx, a.w, a.h, PAL.wallTop, PAL.wallBottom);
  // Fines veines du bois, déterministes.
  ctx.strokeStyle = 'rgba(0,0,0,0.18)';
  ctx.lineWidth = 0.015;
  const long = a.w >= a.h;
  const len = long ? a.w : a.h;
  for (let i = 1; i < 3; i++) {
    const o = (i / 3 - 0.5) * (long ? a.h : a.w) * 0.8;
    ctx.beginPath();
    if (long) {
      ctx.moveTo(-len / 2 + 0.1, o);
      ctx.lineTo(len / 2 - 0.1, o);
    } else {
      ctx.moveTo(o, -len / 2 + 0.1);
      ctx.lineTo(o, len / 2 - 0.1);
    }
    ctx.stroke();
  }
  // Clous de laiton aux extrémités.
  ctx.fillStyle = PAL.brass;
  const r = Math.min(0.05, Math.min(a.w, a.h) * 0.2);
  for (const s of [-1, 1]) {
    ctx.beginPath();
    if (long) ctx.arc((s * a.w) / 2 - s * 0.14, 0, r, 0, Math.PI * 2);
    else ctx.arc(0, (s * a.h) / 2 - s * 0.14, r, 0, Math.PI * 2);
    ctx.fill();
  }
}

export function drawPlank(ctx: Ctx, assets: Assets, a: Actor): void {
  if (!sprite(ctx, assets, 'planche', a.w * 1.04, a.h * 1.9)) woodBox(ctx, a.w, a.h, PAL.honeyLight, PAL.honey);
}

export function drawDomino(ctx: Ctx, assets: Assets, a: Actor): void {
  if (sprite(ctx, assets, 'domino', a.w * 1.35, a.h * 1.04)) return;
  woodBox(ctx, a.w, a.h, PAL.honeyLight, PAL.honey);
  ctx.fillStyle = PAL.brass;
  for (const y of [-0.25, 0, 0.25]) {
    ctx.beginPath();
    ctx.arc(0, y, 0.035, 0, Math.PI * 2);
    ctx.fill();
  }
}

export function drawCrate(ctx: Ctx, assets: Assets, a: Actor): void {
  if (sprite(ctx, assets, 'caisse', a.w * 1.06, a.h * 1.06)) return;
  woodBox(ctx, a.w, a.h, '#b98a58', '#8a5f3a');
  ctx.strokeStyle = PAL.brass;
  ctx.lineWidth = 0.04;
  ctx.strokeRect(-a.w / 2 + 0.05, -a.h / 2 + 0.05, a.w - 0.1, a.h - 0.1);
}

export function drawWeight(ctx: Ctx, assets: Assets, a: Actor): void {
  if (sprite(ctx, assets, 'poids', a.w * 1.1, a.h * 1.5, -a.h * 0.2)) return;
  ctx.fillStyle = '#2c3348';
  ctx.beginPath();
  ctx.moveTo(-a.w * 0.35, -a.h / 2);
  ctx.lineTo(a.w * 0.35, -a.h / 2);
  ctx.lineTo(a.w / 2, a.h / 2);
  ctx.lineTo(-a.w / 2, a.h / 2);
  ctx.fill();
}

export function drawSeesawStand(ctx: Ctx, assets: Assets, a: Actor, time: number): void {
  ctx.fillStyle = PAL.ink;
  ctx.beginPath();
  ctx.moveTo(0, 0);
  ctx.lineTo(0.45, 0.9);
  ctx.lineTo(-0.45, 0.9);
  ctx.closePath();
  ctx.fill();
  ctx.strokeStyle = PAL.brass;
  ctx.lineWidth = 0.04;
  ctx.stroke();
  ctx.save();
  ctx.rotate(time * 0.3 + a.angle * 0.02);
  if (!sprite(ctx, assets, 'engrenage', 0.5, 0.5)) {
    ctx.fillStyle = PAL.brass;
    ctx.beginPath();
    ctx.arc(0, 0, 0.16, 0, Math.PI * 2);
    ctx.fill();
  }
  ctx.restore();
}

export function drawSpring(ctx: Ctx, assets: Assets, a: Actor, squash: number): void {
  ctx.save();
  ctx.scale(1, 1 - squash * 0.3);
  if (!sprite(ctx, assets, 'ressort', a.w * 1.2, a.w * 1.2, a.w * 0.32)) {
    ctx.fillStyle = PAL.coral;
    rr(ctx, -a.w / 2, -a.h / 2, a.w, a.h * 0.45, 0.06);
    ctx.fill();
    ctx.strokeStyle = PAL.brass;
    ctx.lineWidth = 0.05;
    ctx.beginPath();
    for (let i = 0; i <= 6; i++) ctx.lineTo((i % 2 ? 1 : -1) * a.w * 0.3, -a.h * 0.05 + (i / 6) * a.h * 0.55);
    ctx.stroke();
  }
  ctx.restore();
}

export function drawFan(ctx: Ctx, assets: Assets, a: Actor, time: number): void {
  if (a.on) {
    // Courants d'air animés le long de la direction.
    ctx.save();
    ctx.globalCompositeOperation = 'lighter';
    for (let i = 0; i < 7; i++) {
      const t = (time * 1.4 + i / 7) % 1;
      const x = a.w / 2 + t * DIM.fan.reach;
      const y = Math.sin(i * 2.3 + time * 3) * DIM.fan.width * 0.35;
      ctx.strokeStyle = `rgba(120, 240, 225, ${0.35 * (1 - t)})`;
      ctx.lineWidth = 0.04;
      ctx.beginPath();
      ctx.moveTo(x, y);
      ctx.lineTo(x + 0.5, y + Math.sin(time * 4 + i) * 0.05);
      ctx.stroke();
    }
    ctx.restore();
  }
  ctx.save();
  if (!a.on) ctx.globalAlpha = 0.6;
  if (!sprite(ctx, assets, 'ventilateur', a.w * 1.35, a.w * 1.35)) {
    ctx.fillStyle = PAL.brass;
    ctx.beginPath();
    ctx.arc(0, 0, a.w / 2, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = PAL.teal;
    ctx.fillRect(a.w * 0.2, -0.05, a.w * 0.4, 0.1);
  }
  ctx.restore();
}

export function drawButton(ctx: Ctx, assets: Assets, a: Actor): void {
  const dy = a.on ? 0.08 : 0;
  ctx.save();
  if (!sprite(ctx, assets, 'bouton', a.w * 1.1, a.w * 1.1, dy - a.w * 0.2)) {
    ctx.fillStyle = PAL.brass;
    rr(ctx, -a.w / 2, -a.h / 2 + 0.06, a.w, a.h - 0.06, 0.05);
    ctx.fill();
    ctx.fillStyle = PAL.coral;
    rr(ctx, -a.w * 0.3, -a.h / 2 - 0.06 + dy, a.w * 0.6, 0.16, 0.06);
    ctx.fill();
  }
  ctx.restore();
}

export function drawGate(ctx: Ctx, assets: Assets, a: Actor, openT: number): void {
  if (openT >= 1) return;
  ctx.save();
  ctx.globalAlpha = 1 - openT;
  const vertical = a.h >= a.w;
  if (!vertical) ctx.rotate(Math.PI / 2);
  const len = Math.max(a.w, a.h);
  const thick = Math.min(a.w, a.h);
  ctx.translate(0, -openT * len * 0.5);
  if (!sprite(ctx, assets, 'porte', thick * 2.6, len * 1.04)) {
    woodBox(ctx, thick, len, '#5a3a2a', '#3a2418');
  }
  ctx.restore();
}

export function drawFirecracker(ctx: Ctx, assets: Assets, a: Actor, time: number): void {
  if (!sprite(ctx, assets, 'petard', a.w * 2.2, a.h * 1.25, -0.05)) {
    ctx.fillStyle = '#d8423a';
    rr(ctx, -a.w / 2, -a.h / 2, a.w, a.h, 0.06);
    ctx.fill();
    ctx.fillStyle = PAL.paper;
    ctx.fillRect(-a.w / 2, -a.h * 0.1, a.w, a.h * 0.15);
  }
  if (a.on) {
    const r = 0.08 + Math.abs(Math.sin(time * 40)) * 0.08;
    ctx.fillStyle = '#fff3b0';
    ctx.beginPath();
    ctx.arc(0, -a.h / 2 - 0.12, r, 0, Math.PI * 2);
    ctx.fill();
  }
}

export function drawGoal(ctx: Ctx, assets: Assets, a: Actor, time: number, litT: number): void {
  // Fil de suspension jusqu'au haut du plateau.
  ctx.strokeStyle = 'rgba(244,230,200,0.35)';
  ctx.lineWidth = 0.025;
  ctx.beginPath();
  ctx.moveTo(0, -a.r * 0.9);
  ctx.lineTo(0, -a.y);
  ctx.stroke();
  const sway = Math.sin(time * 1.3) * 0.03;
  ctx.rotate(sway);
  const glow = 0.25 + litT * 0.9;
  const g = ctx.createRadialGradient(0, 0, 0, 0, 0, a.r * (2.2 + litT * 1.5));
  g.addColorStop(0, `rgba(255, 207, 90, ${0.55 * glow})`);
  g.addColorStop(1, 'rgba(255, 207, 90, 0)');
  ctx.fillStyle = g;
  ctx.beginPath();
  ctx.arc(0, 0, a.r * (2.2 + litT * 1.5), 0, Math.PI * 2);
  ctx.fill();
  const name = litT > 0.5 ? 'lanterne_on' : 'lanterne_off';
  if (!sprite(ctx, assets, name, a.r * 2.4, a.r * 2.4)) {
    ctx.fillStyle = litT > 0.5 ? PAL.lumi : PAL.paper;
    ctx.beginPath();
    ctx.ellipse(0, 0, a.r * 0.9, a.r, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.strokeStyle = PAL.brass;
    ctx.lineWidth = 0.05;
    ctx.stroke();
  }
}

export function drawSpark(ctx: Ctx, assets: Assets, a: Actor, time: number): void {
  const pulse = 1 + Math.sin(time * 4 + a.x) * 0.08;
  ctx.scale(pulse, pulse);
  ctx.rotate(time * 0.8);
  const g = ctx.createRadialGradient(0, 0, 0, 0, 0, a.r * 1.6);
  g.addColorStop(0, 'rgba(255, 230, 140, 0.6)');
  g.addColorStop(1, 'rgba(255, 230, 140, 0)');
  ctx.fillStyle = g;
  ctx.beginPath();
  ctx.arc(0, 0, a.r * 1.6, 0, Math.PI * 2);
  ctx.fill();
  if (!sprite(ctx, assets, 'etincelle', a.r * 2.2, a.r * 2.2)) {
    ctx.fillStyle = PAL.lumi;
    ctx.beginPath();
    for (let i = 0; i < 8; i++) {
      const rad = i % 2 ? a.r * 0.3 : a.r;
      ctx.lineTo(Math.cos((i * Math.PI) / 4) * rad, Math.sin((i * Math.PI) / 4) * rad);
    }
    ctx.fill();
  }
}

export function drawBall(ctx: Ctx, assets: Assets, a: Actor, time: number): void {
  const R = a.r;
  const g = ctx.createRadialGradient(0, 0, R * 0.2, 0, 0, R * (a.main ? 3.2 : 2.2));
  g.addColorStop(0, `rgba(255, 214, 110, ${a.main ? 0.55 : 0.3})`);
  g.addColorStop(1, 'rgba(255, 214, 110, 0)');
  ctx.fillStyle = g;
  ctx.beginPath();
  ctx.arc(0, 0, R * (a.main ? 3.2 : 2.2), 0, Math.PI * 2);
  ctx.fill();
  ctx.save();
  ctx.rotate(a.angle * (Math.PI / 180));
  if (!sprite(ctx, assets, 'bille', R * 2.25, R * 2.25)) {
    const b = ctx.createRadialGradient(-R * 0.3, -R * 0.3, R * 0.1, 0, 0, R);
    b.addColorStop(0, PAL.lumiCore);
    b.addColorStop(1, a.main ? PAL.lumi : PAL.teal);
    ctx.fillStyle = b;
    ctx.beginPath();
    ctx.arc(0, 0, R, 0, Math.PI * 2);
    ctx.fill();
  }
  ctx.restore();
  if (!a.main) {
    // Les billes « amies » portent un anneau turquoise pour se distinguer de Lumi.
    ctx.strokeStyle = 'rgba(79, 209, 197, 0.9)';
    ctx.lineWidth = 0.05;
    ctx.beginPath();
    ctx.arc(0, 0, R * 1.08, 0, Math.PI * 2);
    ctx.stroke();
  }
  if (a.heldBy) {
    // Bille suspendue : petit crochet de laiton qui scintille.
    ctx.strokeStyle = PAL.brass;
    ctx.lineWidth = 0.035;
    ctx.beginPath();
    ctx.arc(0, -R - 0.12, 0.1, Math.PI * 0.1, Math.PI * 0.9 + Math.sin(time * 3) * 0.05);
    ctx.stroke();
  }
}
