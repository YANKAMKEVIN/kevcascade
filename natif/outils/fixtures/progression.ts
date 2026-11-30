/** Étoiles, records et déblocage des niveaux. */
import { LEVELS } from '../../../src/core/levels';
import { continueLevelId, isUnlocked, mergeRecord, nextLevelId, starsFor, totalStars } from '../../../src/core/progress';
import { defaultSave, type LevelRecord, type SaveData } from '../../../src/core/save/save';
import type { WorldId } from '../../../src/core/types';
import { mulberry32 } from './commun';

export function progressionFixture() {
  const etoiles = [];
  for (const won of [false, true]) for (let total = 0; total <= 4; total++) for (let sparks = 0; sparks <= total + 1; sparks++) {
    etoiles.push({ won, sparks, total, stars: starsFor(won, sparks, total) });
  }
  const rng = mulberry32(99);
  const records = [];
  for (let i = 0; i < 60; i++) {
    const prev: LevelRecord | undefined = i % 5 === 0 ? undefined : {
      solved: rng() < 0.8, stars: Math.floor(rng() * 4), sparks: Math.floor(rng() * 4), pieces: Math.floor(rng() * 4),
    };
    const stars = Math.floor(rng() * 4);
    const sparks = Math.floor(rng() * 4);
    const pieces = Math.floor(rng() * 4);
    records.push({ prev: prev ?? null, stars, sparks, pieces, result: mergeRecord(prev, stars, sparks, pieces) });
  }
  const sauvegardes = [];
  for (let i = 0; i < 30; i++) {
    const save: SaveData = defaultSave();
    const n = i === 0 ? 0 : i === 29 ? LEVELS.length : Math.floor(rng() * LEVELS.length);
    for (let k = 0; k < n; k++) {
      const id = LEVELS[rng() < 0.85 ? k : Math.floor(rng() * LEVELS.length)]!.id;
      save.levels[id] = { solved: rng() < 0.9, stars: Math.floor(rng() * 4), sparks: 0, pieces: 1 };
    }
    sauvegardes.push({
      levels: save.levels,
      unlocked: LEVELS.map((l) => isUnlocked(save, l.id)),
      continue: continueLevelId(save),
      total: totalStars(save),
      parMonde: (['etabli', 'jardin', 'toits'] as WorldId[]).map((w) => totalStars(save, w)),
    });
  }
  return {
    etoiles, records, sauvegardes,
    suivants: [...LEVELS.map((l) => l.id), 'inconnu'].map((id) => nextLevelId(id) ?? null),
    deverrouilleInconnu: isUnlocked(defaultSave(), 'inconnu'),
  };
}
