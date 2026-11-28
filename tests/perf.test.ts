/** Garde-fous de performance mobile : pas d'allocation par pas, décor pré-rendu, pause onglet caché. */
import { describe, expect, it, vi } from 'vitest';
import { watchVisibility, type VisibilitySource } from '../src/game/lifecycle';
import { LEVELS } from '../src/core/levels';
import { Simulation } from '../src/core/sim/simulation';
import { Backdrop, backdropKey, type LayerFactory } from '../src/render/backdrop';
import type { Assets } from '../src/render/assets';

/** Contexte 2D factice : compte les appels, renvoie des dégradés factices. */
function fakeCtx(): CanvasRenderingContext2D & { calls: string[] } {
  const calls: string[] = [];
  const grad = { addColorStop: () => undefined };
  return new Proxy({ calls } as Record<string, unknown>, {
    get(t, k) {
      if (k in t) return t[k as string];
      if (typeof k !== 'string') return undefined;
      return (..._a: unknown[]) => {
        calls.push(k);
        return k.startsWith('create') ? grad : undefined;
      };
    },
    set(t, k, v) {
      t[k as string] = v;
      return true;
    },
  }) as unknown as CanvasRenderingContext2D & { calls: string[] };
}

describe('simulation sans allocation inutile', () => {
  it('un pas sans événement renvoie toujours le même tableau vide (figé)', () => {
    const L = LEVELS[0]!;
    const s = new Simulation(L, L.solution);
    s.launch();
    const empties = new Set<readonly unknown[]>();
    for (let i = 0; i < 200; i++) {
      const ev = s.step();
      if (ev.length === 0) empties.add(ev);
    }
    expect(empties.size).toBe(1);
    const [only] = [...empties];
    expect(Object.isFrozen(only)).toBe(true);
  });
});

describe('décor pré-rendu', () => {
  const assets = { get: () => null } as unknown as Assets;
  const make = () => {
    const made: { w: number; h: number; ctx: ReturnType<typeof fakeCtx> }[] = [];
    const factory: LayerFactory = (w, h) => {
      const ctx = fakeCtx();
      made.push({ w, h, ctx });
      return { canvas: { width: w, height: h } as HTMLCanvasElement, ctx };
    };
    return { made, bd: new Backdrop(assets, factory) };
  };

  it('ne reconstruit les calques que si la taille, le monde ou la densité changent', () => {
    const { bd, made } = make();
    for (let i = 0; i < 120; i++) expect(bd.ensure('etabli', 390, 844, 2, 36)).toBe(true);
    expect(bd.rebuilds).toBe(1);
    expect(made).toHaveLength(2);
    bd.ensure('jardin', 390, 844, 2, 36);
    bd.ensure('jardin', 844, 390, 2, 20);
    bd.ensure('jardin', 844, 390, 1.5, 20);
    expect(bd.rebuilds).toBe(4);
  });
  it('dimensionne les calques en pixels physiques', () => {
    const { bd, made } = make();
    bd.ensure('toits', 400, 800, 2, 40);
    expect(made[0]).toMatchObject({ w: 800, h: 1600 });
    expect(made[1]!.w).toBeGreaterThanOrEqual(10 * 40 * 2);
    expect(made[1]!.h).toBeGreaterThanOrEqual(16 * 40 * 2);
  });
  it('dessiner une image coûte deux drawImage, sans dégradé recréé', () => {
    const { bd } = make();
    bd.ensure('etabli', 390, 844, 2, 36);
    const target = fakeCtx();
    for (let i = 0; i < 60; i++) {
      bd.drawScreen(target);
      bd.drawBoard(target, 10, 20, 72);
    }
    expect(target.calls.filter((c) => c === 'drawImage')).toHaveLength(120);
    expect(target.calls.some((c) => c.startsWith('create'))).toBe(false);
  });
  it('se replie sur un dessin direct si les calques sont indisponibles', () => {
    const bd = new Backdrop(assets, () => null);
    expect(bd.ensure('etabli', 390, 844, 2, 36)).toBe(false);
  });
  it('la clé dépend de l’illustration chargée', () => {
    expect(backdropKey('etabli', 1, 1, 1, 1, false)).not.toBe(backdropKey('etabli', 1, 1, 1, 1, true));
  });
});

describe('pause quand l’onglet est caché', () => {
  class Doc implements VisibilitySource {
    hidden = false;
    fns = new Set<() => void>();
    addEventListener(_t: 'visibilitychange', fn: () => void) { this.fns.add(fn); }
    removeEventListener(_t: 'visibilitychange', fn: () => void) { this.fns.delete(fn); }
    set(h: boolean) { this.hidden = h; for (const f of this.fns) f(); }
  }
  it('met en pause puis reprend, une seule fois par transition', () => {
    const d = new Doc();
    const pause = vi.fn();
    const resume = vi.fn();
    const off = watchVisibility(d, { pause, resume });
    d.set(true);
    d.set(true);
    expect(pause).toHaveBeenCalledTimes(1);
    d.set(false);
    d.set(false);
    expect(resume).toHaveBeenCalledTimes(1);
    off();
    d.set(true);
    expect(pause).toHaveBeenCalledTimes(1);
  });
  it('part en pause si la page démarre cachée', () => {
    const d = new Doc();
    d.hidden = true;
    const pause = vi.fn();
    watchVisibility(d, { pause, resume: vi.fn() });
    expect(pause).toHaveBeenCalledTimes(1);
  });
});
