import { describe, expect, it } from 'vitest';
import { placeAt, rotatePiece, snapped } from '../src/core/editor';
import { freeSpot, nudgePiece } from '../src/core/keyboard-edit';
import { LEVELS } from '../src/core/levels';
import { checkSpot } from '../src/core/placement';
import type { LevelDef, Placement } from '../src/core/types';
import { PIECE_KINDS } from '../src/core/types';

const L: LevelDef = {
  id: 't', world: 'etabli', name: 't', solution: [],
  entities: [{ type: 'ball', x: 1, y: 1 }, { type: 'goal', x: 8, y: 14 }],
  zones: [{ x: 2, y: 4, w: 6, h: 5 }, { x: 10, y: 4, w: 2, h: 2 }],
  inventory: { plank: 2, spring: 1 },
};

/**
 * Pose au clavier comme un joueur : case libre proposée, puis exploration en largeur des
 * seules actions disponibles au clavier (flèches et rotation) jusqu'à la case cible.
 */
function keyboardPlace(level: LevelDef, placements: Placement[], target: Placement): Placement[] {
  const spot = freeSpot(level, placements, target.kind);
  if (!spot) throw new Error(`${level.id} : aucune case libre pour ${target.kind}`);
  const start = placeAt(level, placements, null, spot).placements;
  const i = start.length - 1;
  const key = (p: Placement): string => `${p.x}|${p.y}|${p.angle}`;
  const seen = new Set([key(start[i]!)]);
  const queue = [start];
  const moves: ((c: Placement[]) => Placement[])[] = [
    (c) => nudgePiece(level, c, i, 1, 0).placements,
    (c) => nudgePiece(level, c, i, -1, 0).placements,
    (c) => nudgePiece(level, c, i, 0, 1).placements,
    (c) => nudgePiece(level, c, i, 0, -1).placements,
    (c) => rotatePiece(level, c, i, 1).placements,
    (c) => rotatePiece(level, c, i, -1).placements,
  ];
  for (let q = 0; q < queue.length; q++) {
    const cur = queue[q]!;
    if (key(cur[i]!) === key(target)) return cur;
    for (const m of moves) {
      const n = m(cur);
      const k = key(n[i]!);
      if (!seen.has(k)) {
        seen.add(k);
        queue.push(n);
      }
    }
  }
  throw new Error(`${level.id} : ${target.kind} (${key(target)}) inaccessible au clavier`);
}

describe('atelier au clavier', () => {
  it('freeSpot vise le centre de la première zone puis contourne les pièces', () => {
    const a = freeSpot(L, [], 'plank');
    expect(a).toEqual({ kind: 'plank', x: 5, y: 6.5, angle: 0 });
    const b = freeSpot(L, [a!], 'plank');
    expect(b).not.toBeNull();
    expect(checkSpot(L, b!, [a!])).toBeNull();
  });

  it('freeSpot rend null quand le stock est épuisé ou absent', () => {
    const two = [snapped('plank', 4, 5, 0), snapped('plank', 4, 7, 0)];
    expect(freeSpot(L, two, 'plank')).toBeNull();
    expect(freeSpot(L, [], 'fan')).toBeNull();
  });

  it('nudgePiece avance d’une case, saute les obstacles et refuse de sortir des zones', () => {
    const start = [snapped('plank', 4, 5, 0)];
    expect(nudgePiece(L, start, 0, 0, 1).placements[0]).toMatchObject({ x: 4, y: 5.25 });
    expect(nudgePiece(L, start, 0, -1, 0).placements[0]).toMatchObject({ x: 3.75, y: 5 });
    // Une autre planche juste dessous : on saute par-dessus au lieu de rester bloqué.
    const two = [snapped('plank', 4, 5, 0), snapped('plank', 4, 5.25, 0)];
    const hop = nudgePiece(L, two, 0, 0, 1);
    expect(hop.error).toBeNull();
    expect(checkSpot(L, hop.placements[0]!, [two[1]!])).toBeNull();
    expect(hop.placements[0]!.y).toBeGreaterThan(5.25);
    // Bord haut de la zone : rien au-dessus, rien ne change.
    const top = [snapped('plank', 4, 4, 0)];
    const r = nudgePiece(L, top, 0, 0, -1);
    expect(r.error).toBe('zone');
    expect(r.placements).toEqual(top);
  });

  it('nudgePiece franchit l’espace entre deux zones', () => {
    const r = nudgePiece(L, [snapped('spring', 8, 5, 0)], 0, 1, 0);
    expect(r.error).toBeNull();
    expect(r.placements[0]!.x).toBe(10);
  });

  it('nudgePiece sans direction ou avec un mauvais indice ne change rien', () => {
    const start = [snapped('plank', 4, 5, 0)];
    expect(nudgePiece(L, start, 0, 0, 0)).toEqual({ placements: start, error: null });
    expect(nudgePiece(L, start, 3, 1, 0)).toEqual({ placements: start, error: null });
  });

  for (const level of LEVELS) {
    it(`${level.id} : chaque pièce de l’inventaire a une case libre, et les flèches restent dans les règles`, () => {
      for (const k of PIECE_KINDS) {
        if (!level.inventory[k]) continue;
        const s = freeSpot(level, [], k);
        expect(s, `${level.id} ${k}`).not.toBeNull();
        expect(checkSpot(level, s!, [])).toBeNull();
        let cur = [s!];
        for (const [dx, dy] of [[1, 0], [0, 1], [-1, 0], [0, -1], [1, 1]] as const) {
          for (let n = 0; n < 6; n++) {
            cur = nudgePiece(level, cur, 0, dx, dy).placements;
            expect(checkSpot(level, cur[0]!, [])).toBeNull();
          }
        }
      }
    });

    it(`${level.id} : la solution se pose entièrement au clavier`, () => {
      let cur: Placement[] = [];
      for (const target of level.solution) cur = keyboardPlace(level, cur, target);
      expect(cur).toEqual(level.solution.map((p) => ({ ...p })));
    });
  }
});
