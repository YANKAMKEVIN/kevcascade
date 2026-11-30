import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { WORLD_H, WORLD_W } from '../src/core/types';
import { boardInsets, SIDE_LAYOUT_QUERY } from '../src/game/layout';
import { fitInsets } from '../src/render/camera';

const box = (left: number, top: number, right: number, bottom: number) => ({ left, top, right, bottom });

describe('disposition du plateau', () => {
  it('portrait : interface en haut et en bas (comme avant)', () => {
    const i = boardInsets(390, 800, false, box(0, 0, 390, 70), box(0, 700, 390, 800));
    expect(i).toEqual({ top: 74, bottom: 94, left: 0, right: 0 });
  });
  it('sans interface de partie : marges minimales', () => {
    expect(boardInsets(390, 800, false, null, null)).toEqual({ top: 4, bottom: 0, left: 0, right: 0 });
    expect(boardInsets(800, 360, true, null, null)).toEqual({ top: 0, bottom: 0, left: 0, right: 0 });
  });
  it('téléphone couché : interface sur les côtés, le plateau prend toute la hauteur', () => {
    const i = boardInsets(863, 360, true, box(0, 0, 184, 120), box(687, 0, 863, 360));
    expect(i).toEqual({ top: 0, bottom: 0, left: 184, right: 176 });
    const c = fitInsets(863, 360, i, 10);
    // Le plateau tient entre les deux colonnes…
    expect(c.ox).toBeGreaterThanOrEqual(184);
    expect(c.ox + WORLD_W * c.scale).toBeLessThanOrEqual(863 - 176 + 1e-9);
    // … et il est bien plus grand qu'avec l'interface en haut et en bas (≈ 200 px de haut auparavant).
    expect(WORLD_H * c.scale).toBeCloseTo(340);
    const avant = fitInsets(863, 360, boardInsets(863, 360, false, box(0, 0, 863, 70), box(0, 276, 863, 360)), 10);
    expect(c.scale / avant.scale).toBeGreaterThan(1.6);
  });
  it('plus petit téléphone couché (568 × 320) : le plateau tient encore entre les colonnes', () => {
    const c = fitInsets(568, 320, boardInsets(568, 320, true, box(0, 0, 184, 120), box(392, 0, 568, 320)), 10);
    expect(c.ox).toBeGreaterThanOrEqual(184);
    expect(c.ox + WORLD_W * c.scale).toBeLessThanOrEqual(392 + 1e-9);
    expect(c.oy).toBeGreaterThanOrEqual(0);
  });
  it('la feuille de style utilise la même requête que le code', () => {
    const css = readFileSync(new URL('../src/styles.css', import.meta.url), 'utf8');
    expect(css).toContain(`@media ${SIDE_LAYOUT_QUERY} {`);
  });
});
