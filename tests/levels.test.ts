import { describe, expect, it } from 'vitest';
import { LEVELS, WORLDS, levelById, levelsOf } from '../src/core/levels';
import { validatePlacements } from '../src/core/placement';
import { starsFor } from '../src/core/progress';
import { Simulation } from '../src/core/sim/simulation';
import { WORLD_H, WORLD_W, type Placement } from '../src/core/types';

describe('catalogue des niveaux', () => {
  it('contient 24 niveaux, 8 par monde, identifiants uniques', () => {
    expect(LEVELS).toHaveLength(24);
    expect(new Set(LEVELS.map((l) => l.id)).size).toBe(24);
    for (const w of WORLDS) expect(levelsOf(w.id)).toHaveLength(8);
    expect(levelById('2-3')?.world).toBe('jardin');
    expect(levelById('9-9')).toBeUndefined();
  });

  for (const L of LEVELS) {
    describe(`niveau ${L.id} « ${L.name} »`, () => {
      it('a une structure cohérente', () => {
        expect(L.entities.filter((e) => e.type === 'goal')).toHaveLength(1);
        expect(L.entities.some((e) => e.type === 'ball')).toBe(true);
        expect(L.zones.length).toBeGreaterThan(0);
        for (const z of L.zones) {
          expect(z.x).toBeGreaterThanOrEqual(0);
          expect(z.y).toBeGreaterThanOrEqual(0);
          expect(z.x + z.w).toBeLessThanOrEqual(WORLD_W);
          expect(z.y + z.h).toBeLessThanOrEqual(WORLD_H);
        }
        const total = Object.values(L.inventory).reduce((s, n) => s + (n ?? 0), 0);
        expect(total).toBeGreaterThan(0);
        const triggers = new Set(L.entities.flatMap((e) => ((e.type === 'button' || e.type === 'firecracker') && e.id ? [e.id] : [])));
        for (const e of L.entities) if ('heldBy' in e && e.heldBy) expect(triggers.has(e.heldBy), `${e.type} attend ${e.heldBy}`).toBe(true);
        const ids = L.entities.flatMap((e) => (e.id ? [e.id] : []));
        expect(new Set(ids).size).toBe(ids.length);
      });

      it('la solution de référence est une pose légale', () => {
        expect(validatePlacements(L, L.solution)).toEqual({ ok: true, errors: [] });
      });

      it('la solution allume la lanterne avec toutes les étincelles (3 étoiles)', () => {
        const s = new Simulation(L, L.solution);
        expect(s.run()).toBe('won');
        expect(s.sparks).toBe(s.totalSparks);
        expect(starsFor(true, s.sparks, s.totalSparks)).toBe(3);
      });

      it('sans aucune pièce, le niveau échoue (le puzzle a du sens)', () => {
        expect(new Simulation(L, []).run()).toBe('failed');
      });

      it('la solution résiste à de petites variations physiques', () => {
        for (const g of [0.99, 1.01]) expect(new Simulation(L, L.solution, { gravityScale: g }).run(), `gravité ×${g}`).toBe('won');
        const flipped: Placement[] = L.solution.map((p) => (p.kind === 'plank' ? { ...p, angle: (p.angle + 180) % 360 } : p));
        expect(new Simulation(L, flipped).run()).toBe('won');
      });

      it('est déterministe', () => {
        const a = new Simulation(L, L.solution);
        const b = new Simulation(L, L.solution);
        a.run();
        b.run();
        expect(a.time).toBe(b.time);
        expect(a.actors.map((x) => [x.x, x.y])).toEqual(b.actors.map((x) => [x.x, x.y]));
      });
    });
  }
});
