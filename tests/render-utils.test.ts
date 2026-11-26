import { describe, expect, it } from 'vitest';
import { noteFreq } from '../src/audio/sfx';
import { fitCamera, toScreen, toWorld } from '../src/render/camera';
import { Particles } from '../src/render/particles';
import { WORLD_H, WORLD_W } from '../src/core/types';

describe('caméra', () => {
  it('fait tenir le plateau et centre', () => {
    const c = fitCamera(390, 700, 10);
    expect(WORLD_W * c.scale).toBeLessThanOrEqual(390 - 20 + 1e-9);
    expect(WORLD_H * c.scale).toBeLessThanOrEqual(700 - 20 + 1e-9);
    expect(c.ox * 2 + WORLD_W * c.scale).toBeCloseTo(390);
  });
  it('aller-retour monde ↔ écran', () => {
    const c = fitCamera(1280, 800);
    const p = toScreen(c, 3.25, 7.5);
    const w = toWorld(c, p.x, p.y);
    expect(w.x).toBeCloseTo(3.25);
    expect(w.y).toBeCloseTo(7.5);
  });
  it('ne descend jamais sous une échelle de 1', () => expect(fitCamera(5, 5).scale).toBe(1));
});

describe('particules', () => {
  it('pool fixe, recyclage et extinction', () => {
    let seed = 1;
    const P = new Particles(10, () => ((seed = (seed * 16807) % 2147483647) / 2147483647));
    P.emit(0, 0, { n: 25, speed: 2, life: 0.5, size: 0.1, color: '#fff', gravity: 5 });
    expect(P.count).toBe(10);
    expect(P.pool).toHaveLength(10);
    P.update(0.1);
    expect(P.pool.some((p) => p.x !== 0 || p.y !== 0)).toBe(true);
    for (let i = 0; i < 20; i++) P.update(0.1);
    expect(P.count).toBe(0);
    P.emit(0, 0, { n: 3, speed: 1, life: 1, size: 1, color: '#fff', kind: 'smoke' });
    P.clear();
    expect(P.count).toBe(0);
  });
});

describe('gamme des dominos', () => {
  it('monte en pentatonique et change d’octave', () => {
    expect(noteFreq(220, 0)).toBeCloseTo(220);
    expect(noteFreq(220, 5)).toBeCloseTo(440);
    expect(noteFreq(220, 1)).toBeGreaterThan(220);
    expect(noteFreq(220, 3)).toBeGreaterThan(noteFreq(220, 2));
    expect(noteFreq(220, -5)).toBeCloseTo(110);
  });
});
