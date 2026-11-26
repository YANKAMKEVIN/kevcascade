import { describe, expect, it } from 'vitest';
import { boxCorners, boxesOverlap, normAngle, pieceSize, rotate, snap } from '../src/core/geometry';

describe('géométrie', () => {
  it('rotate tourne dans le sens horaire (y vers le bas)', () => {
    const r = rotate(1, 0, 90);
    expect(r.x).toBeCloseTo(0);
    expect(r.y).toBeCloseTo(1);
    const back = rotate(r.x, r.y, -90);
    expect(back.x).toBeCloseTo(1);
  });
  it('snap arrondit à la grille', () => {
    expect(snap(1.13, 0.25)).toBe(1.25);
    expect(snap(-0.12, 0.25)).toBe(-0);
    expect(snap(37, 15)).toBe(30);
  });
  it('normAngle ramène dans [0, 360)', () => {
    expect(normAngle(-15)).toBe(345);
    expect(normAngle(720)).toBe(0);
    expect(normAngle(375)).toBe(15);
  });
  it('boxCorners donne 4 coins symétriques', () => {
    const c = boxCorners(0, 0, 2, 1, 0);
    expect(c).toHaveLength(4);
    expect(c[0]).toEqual({ x: -1, y: -0.5 });
    expect(c[2]).toEqual({ x: 1, y: 0.5 });
  });
  it('boxesOverlap détecte les recouvrements, y compris tournés', () => {
    const a = { x: 0, y: 0, w: 2, h: 0.2, angle: 0 };
    expect(boxesOverlap(a, { x: 0.5, y: 0, w: 2, h: 0.2, angle: 0 })).toBe(true);
    expect(boxesOverlap(a, { x: 3, y: 0, w: 2, h: 0.2, angle: 0 })).toBe(false);
    expect(boxesOverlap(a, { x: 0, y: 0.5, w: 2, h: 0.2, angle: 90 })).toBe(true);
    expect(boxesOverlap(a, { x: 1.5, y: 1.5, w: 2, h: 0.2, angle: 45 })).toBe(false);
    expect(boxesOverlap(a, { x: 0, y: 0.25, w: 2, h: 0.2, angle: 0 }, -0.02)).toBe(false);
  });
  it('pieceSize connaît chaque pièce', () => {
    expect(pieceSize('plank').w).toBeGreaterThan(pieceSize('spring').w);
    expect(pieceSize('fan').w).toBeGreaterThan(0);
  });
});
