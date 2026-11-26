import { describe, expect, it } from 'vitest';
import { checkSpot, entityBox, inZone, stockLeft, validatePlacements } from '../src/core/placement';
import type { LevelDef } from '../src/core/types';

const L: LevelDef = {
  id: 't', world: 'etabli', name: 't', solution: [],
  entities: [{ type: 'ball', x: 1, y: 1 }, { type: 'wall', x: 5, y: 8, w: 2, h: 0.3 }, { type: 'goal', x: 8, y: 14 }],
  zones: [{ x: 2, y: 4, w: 6, h: 6 }],
  inventory: { plank: 2, spring: 1 },
};
const P = (x: number, y: number, angle = 0, kind: 'plank' | 'spring' | 'fan' = 'plank') => ({ kind, x, y, angle });

describe('règles de pose', () => {
  it('accepte une pose propre', () => expect(checkSpot(L, P(4, 5), [])).toBeNull());
  it('refuse hors zone', () => expect(checkSpot(L, P(1, 1.5), [])).toBe('zone'));
  it('refuse hors grille', () => expect(checkSpot(L, P(4.1, 5), [])).toBe('grid'));
  it('refuse les angles hors pas de 15°', () => {
    expect(checkSpot(L, P(4, 5, 10), [])).toBe('angle');
    expect(checkSpot(L, P(4, 5, 360), [])).toBe('angle');
    expect(checkSpot(L, P(4, 5, -15), [])).toBe('angle');
    expect(checkSpot(L, P(4, 5, Number.NaN), [])).toBe('angle');
  });
  it('refuse de chevaucher un mur du niveau', () => expect(checkSpot(L, P(5, 8), [])).toBe('overlap'));
  it('refuse de chevaucher une autre pièce', () => {
    expect(checkSpot(L, P(4, 5), [P(4.5, 5)])).toBe('overlap');
    expect(checkSpot(L, P(4, 5), [P(4, 6)])).toBeNull();
  });
  it('compte le stock', () => {
    expect(stockLeft(L, [P(4, 5)], 'plank')).toBe(1);
    expect(stockLeft(L, [], 'fan')).toBe(0);
    const r = validatePlacements(L, [P(3, 5), P(3, 7), P(3, 9)]);
    expect(r.ok).toBe(false);
    expect(r.errors).toEqual([{ index: 2, reason: 'stock' }]);
  });
  it('valide un ensemble légal', () => expect(validatePlacements(L, [P(3, 5), P(3, 7, 30), P(6, 5, 0, 'spring')]).ok).toBe(true));
  it('inZone inclut les bords', () => {
    expect(inZone(L.zones[0]!, 2, 4)).toBe(true);
    expect(inZone(L.zones[0]!, 8, 10)).toBe(true);
    expect(inZone(L.zones[0]!, 8.01, 10)).toBe(false);
  });
  it('entityBox couvre toutes les entités (les étincelles ne gênent pas)', () => {
    const types = [
      { type: 'domino', x: 1, y: 1 }, { type: 'crate', x: 1, y: 1 }, { type: 'weight', x: 1, y: 1 }, { type: 'seesaw', x: 1, y: 1, length: 3 },
      { type: 'spring', x: 1, y: 1 }, { type: 'fan', x: 1, y: 1 }, { type: 'button', id: 'b', x: 1, y: 1 }, { type: 'gate', x: 1, y: 1, w: 1, h: 1, heldBy: 'b' },
      { type: 'firecracker', id: 'f', x: 1, y: 1 }, { type: 'goal', x: 1, y: 1 }, { type: 'ball', x: 1, y: 1 },
    ] as const;
    for (const e of types) expect(entityBox(e)).not.toBeNull();
    expect(entityBox({ type: 'spark', x: 1, y: 1 })).toBeNull();
  });
});
