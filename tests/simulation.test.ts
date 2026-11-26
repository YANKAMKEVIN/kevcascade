import { describe, expect, it } from 'vitest';
import { PHYS } from '../src/core/geometry';
import type { SimEvent } from '../src/core/sim/actors';
import { Simulation } from '../src/core/sim/simulation';
import type { EntityDef, LevelDef, Placement } from '../src/core/types';
import { floor } from '../src/core/levels/kit';

const lvl = (entities: EntityDef[], extra: Partial<LevelDef> = {}): LevelDef => ({
  id: 't', world: 'etabli', name: 't', zones: [{ x: 0, y: 0, w: 10, h: 16 }], inventory: { plank: 3, spring: 3, fan: 3 }, solution: [], entities, ...extra,
});
function runCollect(s: Simulation, steps = 2000): SimEvent[] {
  s.launch();
  const all: SimEvent[] = [];
  for (let i = 0; i < steps && s.outcome === 'running'; i++) all.push(...s.step());
  return all;
}

describe('simulation', () => {
  it('rien ne bouge avant le lancer', () => {
    const s = new Simulation(lvl([{ type: 'ball', x: 5, y: 2 }, { type: 'goal', x: 5, y: 14 }]), []);
    s.step();
    expect(s.mainBall()!.y).toBe(2);
    expect(s.time).toBe(0);
  });
  it('une bille qui tombe dans la lanterne gagne', () => {
    const s = new Simulation(lvl([{ type: 'ball', x: 5, y: 2 }, { type: 'goal', x: 5, y: 12 }]), []);
    const ev = runCollect(s);
    expect(s.outcome).toBe('won');
    expect(ev.map((e) => e.type)).toContain('goal');
    expect(s.actors.find((a) => a.kind === 'goal')!.on).toBe(true);
  });
  it('une bille perdue par le bas fait échouer', () => {
    const s = new Simulation(lvl([{ type: 'ball', x: 2, y: 2 }, { type: 'goal', x: 8, y: 5 }]), []);
    const ev = runCollect(s);
    expect(s.outcome).toBe('failed');
    expect(ev.some((e) => e.type === 'lost')).toBe(true);
  });
  it("échoue quand tout s'immobilise", () => {
    const s = new Simulation(lvl([{ type: 'ball', x: 2, y: 13.9 }, floor(0, 10, 14.6), { type: 'goal', x: 8, y: 5 }]), []);
    runCollect(s);
    expect(s.outcome).toBe('failed');
    expect(s.time).toBeLessThan(PHYS.restDelay + 1.5);
  });
  it('la bille principale est la première bille libre', () => {
    const s = new Simulation(lvl([{ type: 'ball', x: 2, y: 2, heldBy: 'b' }, { type: 'ball', x: 4, y: 2 }, { type: 'button', id: 'b', x: 1, y: 15 }, { type: 'goal', x: 8, y: 5 }]), []);
    expect(s.mainBall()!.x).toBe(4);
  });
  it('un bouton libère une bille suspendue et ouvre une porte', () => {
    const s = new Simulation(
      lvl([
        { type: 'ball', x: 3, y: 2 },
        floor(0, 10, 10),
        { type: 'button', id: 'b', x: 3, y: 9.87 },
        { type: 'ball', x: 7, y: 2, heldBy: 'b' },
        { type: 'gate', x: 7, y: 6, w: 2, h: 0.3, heldBy: 'b' },
        { type: 'goal', x: 7, y: 9 },
      ]),
      [],
    );
    const ev = runCollect(s);
    const types = ev.map((e) => e.type);
    expect(types).toEqual(expect.arrayContaining(['button', 'trigger', 'release', 'gate', 'goal']));
    expect(s.outcome).toBe('won');
    expect(s.actors.find((a) => a.kind === 'gate')!.body).toBeNull();
  });
  it('le ressort renvoie la bille vers le haut à vitesse fixe', () => {
    const pl: Placement[] = [{ kind: 'spring', x: 5, y: 12, angle: 0 }];
    const s = new Simulation(lvl([{ type: 'ball', x: 5, y: 9 }, { type: 'goal', x: 9, y: 1 }]), pl);
    s.launch();
    let maxUp = 0;
    let bounced = false;
    for (let i = 0; i < 120; i++) {
      for (const e of s.step()) if (e.type === 'spring') bounced = true;
      const v = s.mainBall()!.body?.getLinearVelocity();
      if (v) maxUp = Math.max(maxUp, -v.y);
    }
    expect(bounced).toBe(true);
    expect(maxUp).toBeGreaterThan(PHYS.springSpeed * 0.9);
  });
  it('le ventilateur pousse dans sa direction, seulement s’il est allumé', () => {
    const mk = (held: boolean) => new Simulation(lvl([{ type: 'ball', x: 3, y: 13.9 }, floor(0, 10, 14.6), { type: 'fan', x: 1.5, y: 13.9, ...(held ? { heldBy: 'x' } : {}) }, { type: 'button', id: 'x', x: 9, y: 2 }, { type: 'goal', x: 9, y: 5 }]), []);
    const on = mk(false);
    const off = mk(true);
    on.launch();
    off.launch();
    for (let i = 0; i < 60; i++) {
      on.step();
      off.step();
    }
    expect(on.mainBall()!.x).toBeGreaterThan(3.5);
    expect(off.mainBall()!.x).toBeCloseTo(3, 1);
  });
  it('les pétards explosent, se propagent avec un délai de mèche et repoussent les objets', () => {
    const s = new Simulation(
      lvl([
        { type: 'ball', x: 2, y: 2 },
        floor(0, 10, 14.6),
        { type: 'firecracker', id: 'f1', x: 2, y: 14.2 },
        { type: 'firecracker', id: 'f2', x: 6, y: 14.2, heldBy: 'f1' },
        { type: 'crate', x: 6.8, y: 14.15 },
        { type: 'goal', x: 9, y: 2 },
      ]),
      [],
    );
    s.launch();
    const times: number[] = [];
    for (let i = 0; i < 200; i++) for (const e of s.step()) if (e.type === 'explode') times.push(s.time);
    expect(times).toHaveLength(2);
    expect(times[1]! - times[0]!).toBeGreaterThanOrEqual(PHYS.fuse - 0.02);
    expect(s.actors.find((a) => a.kind === 'crate')!.x).toBeGreaterThan(7);
    expect(s.actors.filter((a) => a.kind === 'firecracker').every((a) => a.gone)).toBe(true);
  });
  it("un pétard ne part pas si un objet s'y pose sans vitesse", () => {
    const s = new Simulation(lvl([{ type: 'ball', x: 5, y: 13.5 }, floor(0, 10, 14.6), { type: 'firecracker', id: 'f', x: 5, y: 14.2 }, { type: 'goal', x: 9, y: 2 }]), []);
    s.launch();
    let exploded = false;
    for (let i = 0; i < 30; i++) for (const e of s.step()) if (e.type === 'explode') exploded = true;
    expect(exploded).toBe(false);
  });
  it('les dominos annoncent leur chute dans l’ordre', () => {
    const s = new Simulation(
      lvl([{ type: 'ball', x: 9, y: 2 }, floor(0, 10, 10), { type: 'domino', x: 2, y: 10, angle: 15 }, { type: 'domino', x: 2.7, y: 10 }, { type: 'domino', x: 3.4, y: 10 }, { type: 'goal', x: 9, y: 14 }]),
      [],
    );
    const idx = runCollect(s).flatMap((e) => (e.type === 'domino' ? [e.index] : []));
    expect(idx).toEqual([0, 1, 2]);
  });
  it('ramasse les étincelles', () => {
    const s = new Simulation(lvl([{ type: 'ball', x: 5, y: 2 }, { type: 'spark', x: 5, y: 6 }, { type: 'spark', x: 5, y: 9 }, { type: 'goal', x: 5, y: 13 }]), []);
    runCollect(s);
    expect(s.sparks).toBe(2);
    expect(s.totalSparks).toBe(2);
  });
  it('une bascule propulse la bille posée de l’autre côté', () => {
    const s = new Simulation(
      lvl([
        { type: 'ball', x: 9, y: 2 },
        { type: 'weight', x: 3.1, y: 6, heldBy: 'b' },
        { type: 'button', id: 'b', x: 9, y: 9.4 },
        floor(7.5, 10, 9.6),
        { type: 'seesaw', x: 5, y: 11.3, length: 4.4 },
        { type: 'wall', x: 7.05, y: 13, w: 0.3, h: 3.2 },
        { type: 'ball', x: 6.9, y: 10.89 },
        { type: 'goal', x: 9, y: 15 },
      ]),
      [],
    );
    s.launch();
    let minY = 99;
    const second = s.actors.filter((a) => a.kind === 'ball')[1]!;
    for (let i = 0; i < 240; i++) {
      s.step();
      minY = Math.min(minY, second.y);
    }
    expect(minY).toBeLessThan(9);
  });
  it('respecte la limite de temps', () => {
    const s = new Simulation(lvl([{ type: 'ball', x: 5, y: 8 }, { type: 'fan', x: 5, y: 10, angle: 270 }, { type: 'goal', x: 9, y: 1 }]), []);
    s.run();
    expect(s.outcome).toBe('failed');
  });
  it('step après la fin ne fait plus rien', () => {
    const s = new Simulation(lvl([{ type: 'ball', x: 5, y: 2 }, { type: 'goal', x: 5, y: 12 }]), []);
    s.run();
    const t = s.time;
    expect(s.step()).toEqual([]);
    expect(s.time).toBe(t);
    s.launch();
    expect(s.launched).toBe(true);
  });
});
