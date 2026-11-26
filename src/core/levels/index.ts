import type { LevelDef, WorldId } from '../types';
import { ETABLI } from './data/etabli';
import { JARDIN } from './data/jardin';
import { TOITS } from './data/toits';

export const LEVELS: readonly LevelDef[] = [...ETABLI, ...JARDIN, ...TOITS];

export const WORLDS: readonly { id: WorldId; name: string; subtitle: string }[] = [
  { id: 'etabli', name: "L'Établi", subtitle: 'Planches, dominos et trappes' },
  { id: 'jardin', name: "Le Jardin d'horlogerie", subtitle: 'Ressorts et ventilateurs' },
  { id: 'toits', name: 'Les Toits de lune', subtitle: 'Pétards et grandes cascades' },
];

export function levelById(id: string): LevelDef | undefined {
  return LEVELS.find((l) => l.id === id);
}

export function levelsOf(world: WorldId): LevelDef[] {
  return LEVELS.filter((l) => l.world === world);
}
