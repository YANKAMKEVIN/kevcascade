import { LEVELS } from './levels';
import type { LevelRecord, SaveData } from './save/save';
import type { WorldId } from './types';

/** 1 étoile pour la lanterne, puis les étincelles font le reste. */
export function starsFor(won: boolean, sparks: number, total: number): number {
  if (!won) return 0;
  if (total <= 0) return 3;
  if (sparks >= total) return 3;
  return sparks * 2 >= total ? 2 : 1;
}

/** Fusionne un nouveau résultat avec le meilleur enregistré. */
export function mergeRecord(prev: LevelRecord | undefined, stars: number, sparks: number, pieces: number): LevelRecord {
  if (!prev || !prev.solved) return { solved: true, stars, sparks, pieces };
  return {
    solved: true,
    stars: Math.max(prev.stars, stars),
    sparks: Math.max(prev.sparks, sparks),
    pieces: prev.pieces === 0 ? pieces : Math.min(prev.pieces, pieces),
  };
}

/** Déblocage linéaire : un niveau s'ouvre quand le précédent est réussi. */
export function isUnlocked(save: SaveData, levelId: string): boolean {
  const i = LEVELS.findIndex((l) => l.id === levelId);
  if (i <= 0) return i === 0;
  const prev = LEVELS[i - 1];
  return !!prev && !!save.levels[prev.id]?.solved;
}

export function nextLevelId(levelId: string): string | undefined {
  const i = LEVELS.findIndex((l) => l.id === levelId);
  return i >= 0 ? LEVELS[i + 1]?.id : undefined;
}

export function totalStars(save: SaveData, world?: WorldId): { got: number; max: number } {
  const ls = LEVELS.filter((l) => !world || l.world === world);
  return { got: ls.reduce((s, l) => s + (save.levels[l.id]?.stars ?? 0), 0), max: ls.length * 3 };
}

/** Premier niveau débloqué et non résolu (pour le bouton « Continuer »). */
export function continueLevelId(save: SaveData): string {
  const first = LEVELS.find((l) => !save.levels[l.id]?.solved && isUnlocked(save, l.id));
  return (first ?? LEVELS[LEVELS.length - 1])!.id;
}
