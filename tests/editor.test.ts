import { describe, expect, it } from 'vitest';
import { clampToZones, hitPiece, snapInZones, pieceOutline, placeAt, removePiece, rotatePiece, snapped } from '../src/core/editor';
import { LEVELS } from '../src/core/levels';
import { checkSpot, inZone } from '../src/core/placement';
import type { LevelDef } from '../src/core/types';

const L: LevelDef = {
  id: 't', world: 'etabli', name: 't', solution: [],
  entities: [{ type: 'ball', x: 1, y: 1 }, { type: 'wall', x: 5, y: 9.2, w: 6, h: 0.3 }, { type: 'goal', x: 8, y: 14 }],
  zones: [{ x: 2, y: 4, w: 6, h: 5 }],
  inventory: { plank: 2 },
};

describe("logique de l'atelier", () => {
  it('snapped aligne position et angle', () => {
    expect(snapped('plank', 3.12, 4.9, 37)).toEqual({ kind: 'plank', x: 3, y: 5, angle: 30 });
    expect(snapped('fan', 3, 5, -20).angle).toBe(345);
  });
  it('placeAt ajoute puis déplace', () => {
    const a = placeAt(L, [], null, snapped('plank', 4, 5, 0));
    expect(a.error).toBeNull();
    expect(a.placements).toHaveLength(1);
    const b = placeAt(L, a.placements, 0, snapped('plank', 4, 7, 0));
    expect(b.placements).toEqual([{ kind: 'plank', x: 4, y: 7, angle: 0 }]);
  });
  it('placeAt refuse sans rien changer', () => {
    const start = [snapped('plank', 4, 5, 0)];
    expect(placeAt(L, start, null, snapped('plank', 4.5, 5, 0)).error).toBe('overlap');
    expect(placeAt(L, start, null, snapped('plank', 1, 1, 0)).error).toBe('zone');
    const full = [snapped('plank', 4, 5, 0), snapped('plank', 4, 7, 0)];
    const r = placeAt(L, full, null, snapped('plank', 4, 6, 0));
    expect(r.error).toBe('stock');
    expect(r.placements).toEqual(full);
  });
  it('rotatePiece avance de 15° et saute les angles bloqués', () => {
    const r = rotatePiece(L, [snapped('plank', 4, 5, 0)], 0, 1);
    expect(r.placements[0]!.angle).toBe(15);
    const l = rotatePiece(L, [snapped('plank', 4, 5, 0)], 0, -1);
    expect(l.placements[0]!.angle).toBe(345);
    // Collée au mur : certains angles sont impossibles, on les saute.
    const near = [snapped('plank', 5, 8.75, 0)];
    const n = rotatePiece(L, near, 0, 1);
    expect(n.error).toBeNull();
    expect(n.placements[0]!.angle).not.toBe(0);
    expect(rotatePiece(L, near, 5, 1).placements).toEqual(near);
  });
  it('removePiece retire la bonne pièce', () => {
    const ps = [snapped('plank', 4, 5, 0), snapped('plank', 4, 7, 0)];
    expect(removePiece(ps, 0)).toEqual([ps[1]]);
  });
  it('hitPiece trouve la pièce sous le doigt, en tenant compte de la rotation', () => {
    const ps = [snapped('plank', 4, 5, 90)];
    expect(hitPiece(ps, 4, 6)).toBe(0);
    expect(hitPiece(ps, 5.1, 5)).toBe(-1);
    expect(hitPiece(ps, 9, 9)).toBe(-1);
  });
  it('clampToZones ramène vers la zone la plus proche', () => {
    expect(clampToZones(L, 1, 1)).toEqual({ x: 2, y: 4 });
    expect(clampToZones(L, 5, 6)).toEqual({ x: 5, y: 6 });
    expect(clampToZones(L, 9, 12)).toEqual({ x: 8, y: 9 });
  });
  it('pieceOutline renvoie 4 coins', () => expect(pieceOutline(snapped('spring', 4, 5, 0))).toHaveLength(4));
  describe('snapInZones (glisser une pièce contre un bord de zone hors grille)', () => {
    const Z: LevelDef = { ...L, zones: [{ x: 0.3, y: 2.8, w: 3.7, h: 3.4 }] };
    it('reste dans la zone même quand le bord ne tombe pas sur la grille', () => {
      // Avant : 0,3 était arrondi à 0,25, hors zone, et la pièce devenait impossible à poser.
      expect(snapInZones(Z, 0.1, 4)).toEqual({ x: 0.5, y: 4 });
      expect(snapInZones(Z, 0.32, 4)).toEqual({ x: 0.5, y: 4 });
      expect(snapInZones(Z, 3.3, 2.81)).toEqual({ x: 3.25, y: 3 });
      expect(snapInZones(Z, 9, 9)).toEqual({ x: 4, y: 6 });
    });
    it('ne modifie pas un point de grille déjà dans la zone', () => {
      expect(snapInZones(Z, 2.25, 4.5)).toEqual({ x: 2.25, y: 4.5 });
      expect(snapInZones(Z, 2.3, 4.4)).toEqual({ x: 2.25, y: 4.5 });
    });
    it('choisit la zone la plus proche', () => {
      const two: LevelDef = { ...L, zones: [{ x: 0, y: 0, w: 2, h: 2 }, { x: 6, y: 10, w: 2, h: 2 }] };
      expect(snapInZones(two, 7, 13)).toEqual({ x: 7, y: 12 });
      expect(snapInZones(two, 3, 1)).toEqual({ x: 2, y: 1 });
    });
    it('tout point du plateau donne une position dans une zone, sur la grille, pour les 24 niveaux', () => {
      for (const lv of LEVELS) {
        for (let x = -1; x <= 11; x += 0.37) {
          for (let y = -1; y <= 17; y += 0.41) {
            const p = snapInZones(lv, x, y);
            expect(lv.zones.some((z) => inZone(z, p.x, p.y)), `${lv.id} (${x}, ${y})`).toBe(true);
            expect(checkSpot(lv, { kind: 'spring', x: p.x, y: p.y, angle: 0 }, [])).not.toBe('grid');
            expect(checkSpot(lv, { kind: 'spring', x: p.x, y: p.y, angle: 0 }, [])).not.toBe('zone');
          }
        }
      }
    });
    it('glisser jusqu’à la position de la solution donne exactement la solution (24 niveaux)', () => {
      for (const lv of LEVELS) {
        for (const p of lv.solution) {
          for (const [dx, dy] of [[0, 0], [0.1, -0.1], [-0.12, 0.08]] as const) {
            expect(snapInZones(lv, p.x + dx, p.y + dy), lv.id).toEqual({ x: p.x, y: p.y });
          }
        }
      }
    });
  });
});
