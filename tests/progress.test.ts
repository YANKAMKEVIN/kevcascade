import { describe, expect, it } from 'vitest';
import { LEVELS } from '../src/core/levels';
import { continueLevelId, isUnlocked, mergeRecord, nextLevelId, starsFor, totalStars } from '../src/core/progress';
import { defaultSave } from '../src/core/save/save';

describe('progression', () => {
  it('starsFor', () => {
    expect(starsFor(false, 2, 2)).toBe(0);
    expect(starsFor(true, 0, 2)).toBe(1);
    expect(starsFor(true, 1, 2)).toBe(2);
    expect(starsFor(true, 2, 2)).toBe(3);
    expect(starsFor(true, 0, 0)).toBe(3);
    expect(starsFor(true, 0, 1)).toBe(1);
  });
  it('mergeRecord garde le meilleur', () => {
    const a = mergeRecord(undefined, 1, 0, 2);
    expect(a).toEqual({ solved: true, stars: 1, sparks: 0, pieces: 2 });
    const b = mergeRecord(a, 3, 2, 3);
    expect(b).toEqual({ solved: true, stars: 3, sparks: 2, pieces: 2 });
    expect(mergeRecord(b, 1, 0, 1).stars).toBe(3);
    expect(mergeRecord({ solved: false, stars: 0, sparks: 0, pieces: 0 }, 2, 1, 1)).toEqual({ solved: true, stars: 2, sparks: 1, pieces: 1 });
  });
  it('déblocage linéaire', () => {
    const s = defaultSave();
    expect(isUnlocked(s, '1-1')).toBe(true);
    expect(isUnlocked(s, '1-2')).toBe(false);
    expect(isUnlocked(s, 'zz')).toBe(false);
    s.levels['1-1'] = { solved: true, stars: 1, sparks: 0, pieces: 1 };
    expect(isUnlocked(s, '1-2')).toBe(true);
    expect(continueLevelId(s)).toBe('1-2');
  });
  it('niveau suivant et fin du jeu', () => {
    expect(nextLevelId('1-8')).toBe('2-1');
    expect(nextLevelId('3-8')).toBeUndefined();
    expect(nextLevelId('??')).toBeUndefined();
  });
  it('total des étoiles', () => {
    const s = defaultSave();
    expect(totalStars(s)).toEqual({ got: 0, max: 72 });
    s.levels['2-1'] = { solved: true, stars: 3, sparks: 1, pieces: 1 };
    expect(totalStars(s, 'jardin')).toEqual({ got: 3, max: 24 });
    expect(totalStars(s, 'etabli').got).toBe(0);
  });
  it('quand tout est fini, « Continuer » mène au dernier niveau', () => {
    const s = defaultSave();
    for (const l of LEVELS) s.levels[l.id] = { solved: true, stars: 3, sparks: 0, pieces: 1 };
    expect(continueLevelId(s)).toBe('3-8');
  });
});
