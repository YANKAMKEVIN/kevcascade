/**
 * Rejeu headless des solutions de référence, comme un joueur les poserait,
 * et preuve de déterminisme pas à pas (trajectoires et événements identiques).
 */
import { describe, expect, it } from 'vitest';
import { placeAt, snapInZones, snapped } from '../src/core/editor';
import { LEVELS } from '../src/core/levels';
import { starsFor } from '../src/core/progress';
import type { SimEvent } from '../src/core/sim/actors';
import { Simulation } from '../src/core/sim/simulation';
import type { LevelDef, Placement } from '../src/core/types';

/** Empreinte FNV-1a de toute la trajectoire : positions et angles de chaque objet à chaque pas, plus les événements. */
function trace(level: LevelDef, placements: readonly Placement[], interleave?: Simulation): { hash: string; events: string[]; steps: number; sim: Simulation } {
  const s = new Simulation(level, placements);
  s.launch();
  let h = 0x811c9dc5;
  const mix = (n: number): void => {
    const v = Math.round(n * 1e6) | 0;
    h = Math.imul(h ^ v, 0x01000193);
  };
  const events: string[] = [];
  let steps = 0;
  while (s.outcome === 'running' && steps < 2000) {
    const ev: readonly SimEvent[] = s.step();
    // Une autre simulation qui avance en même temps ne doit rien changer (aucun état global partagé).
    interleave?.step();
    steps++;
    for (const a of s.actors) {
      mix(a.x);
      mix(a.y);
      mix(a.angle);
    }
    for (const e of ev) events.push(`${steps}:${e.type}`);
  }
  return { hash: (h >>> 0).toString(16), events, steps, sim: s };
}

/** Pose les pièces une à une par la logique de l'atelier, à partir de là où le doigt les lâche. */
function placeLikeAPlayer(level: LevelDef): Placement[] {
  let placements: Placement[] = [];
  for (const p of level.solution) {
    const at = snapInZones(level, p.x + 0.07, p.y - 0.06);
    const r = placeAt(level, placements, null, snapped(p.kind, at.x, at.y, p.angle));
    expect(r.error, `${level.id} : pose de ${p.kind}`).toBeNull();
    placements = r.placements;
  }
  return placements;
}

describe('rejeu des solutions', () => {
  for (const L of LEVELS) {
    it(`${L.id} « ${L.name} » : posée comme un joueur, la solution allume la lanterne et ramasse toutes les étincelles`, () => {
      const placed = placeLikeAPlayer(L);
      expect(placed).toEqual(L.solution);
      const { sim, events } = trace(L, placed);
      expect(sim.outcome).toBe('won');
      expect(events.filter((e) => e.endsWith(':goal'))).toHaveLength(1);
      expect(sim.actors.filter((a) => a.kind === 'goal').every((g) => g.on)).toBe(true);
      expect(sim.actors.filter((a) => a.kind === 'spark').every((sp) => sp.gone)).toBe(true);
      expect(sim.sparks).toBe(sim.totalSparks);
      expect(starsFor(true, sim.sparks, sim.totalSparks)).toBe(3);
      expect(sim.time).toBeLessThan(20);
    });
  }
});

describe('déterminisme pas à pas', () => {
  for (const L of LEVELS) {
    it(`${L.id} : deux rejeux donnent la même trajectoire, même entrelacés avec une autre partie`, () => {
      const a = trace(L, L.solution);
      const other = LEVELS[(LEVELS.indexOf(L) + 5) % LEVELS.length]!;
      const noisy = new Simulation(other, other.solution);
      noisy.launch();
      const b = trace(L, L.solution, noisy);
      expect(b.steps).toBe(a.steps);
      expect(b.events).toEqual(a.events);
      expect(b.hash).toBe(a.hash);
    });
  }

  it('un échec est lui aussi reproductible (même verdict, même instant)', () => {
    const L = LEVELS[0]!;
    const a = trace(L, []);
    const b = trace(L, []);
    expect(a.sim.outcome).toBe('failed');
    expect(b.sim.time).toBe(a.sim.time);
    expect(b.hash).toBe(a.hash);
  });
});
