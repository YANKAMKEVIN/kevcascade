/**
 * Fixtures de conformité : le jeu web (TypeScript) est la référence exécutable.
 * Ce script en tire des cas figés que la version native Kotlin doit reproduire à l'identique
 * (au bit près pour la physique). Un test Vitest (`natif-fixtures.test.ts`) vérifie que les
 * fichiers commités sont à jour : toute évolution du jeu web casse la CI tant que les fixtures
 * (et donc la version native) ne suivent pas.
 *
 *   npm run natif:fixtures      # régénère natif/spec/*.json
 */
import { atelierFixture } from './atelier';
import { mathsFixture } from './maths';
import { niveauxFixture } from './niveaux';
import { physiqueFixture } from './physique';
import { progressionFixture } from './progression';
import { sauvegardeFixture } from './sauvegarde';
import { simulationsFixture } from './simulations';

export function buildFixtures(): Record<string, unknown> {
  return {
    maths: mathsFixture(),
    physique: physiqueFixture(),
    niveaux: niveauxFixture(),
    simulations: simulationsFixture(),
    atelier: atelierFixture(),
    progression: progressionFixture(),
    sauvegarde: sauvegardeFixture(),
  };
}

export const serialize = (x: unknown): string => JSON.stringify(x) + '\n';
