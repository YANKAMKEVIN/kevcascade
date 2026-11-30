import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { buildFixtures, serialize } from '../natif/outils/fixtures';

/**
 * La version native (Kotlin) se teste contre natif/spec/*.json, tirés de ce jeu web.
 * Si la physique, les niveaux, l'atelier, la progression ou la sauvegarde changent, ce test échoue
 * tant que les fixtures n'ont pas été régénérées (npm run natif:fixtures) : la CI native suit alors.
 */
describe('fixtures de conformité de la version native', () => {
  const built = buildFixtures();
  for (const [name, data] of Object.entries(built)) {
    it(`natif/spec/${name}.json est à jour`, () => {
      const onDisk = readFileSync(new URL(`../natif/spec/${name}.json`, import.meta.url), 'utf8');
      expect(onDisk === serialize(data)).toBe(true);
    });
  }
  it('rejoue des réussites, des échecs et tous les niveaux', () => {
    const s = built.simulations as { runs: { level: string; resultat: string }[] };
    const levels = new Set(s.runs.map((r) => r.level));
    expect(levels.size).toBeGreaterThanOrEqual(24);
    expect(s.runs.some((r) => r.resultat === 'won')).toBe(true);
    expect(s.runs.some((r) => r.resultat === 'failed')).toBe(true);
  });
});
