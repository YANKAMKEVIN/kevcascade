/** Les niveaux et les mondes, tels que le jeu web les résout (rampes calculées, rangées de dominos...). */
import { LEVELS, WORLDS } from '../../../src/core/levels';

export function niveauxFixture() {
  return { worlds: WORLDS, levels: LEVELS };
}
