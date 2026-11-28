/**
 * Captures de référence du plateau (canvas seul, interface masquée).
 * Le rendu est rendu déterministe : horloge figée (Playwright clock), Math.random à graine fixe,
 * illustrations toutes chargées. Une capture qui change signale une régression visuelle
 * (décor, pièces, zones, Lumi). Après un changement VOULU du visuel :
 *   npx playwright test e2e/captures.spec.ts --update-snapshots
 * puis vérifier les nouvelles images avant de les committer.
 */
import { expect, test, type Page } from '@playwright/test';
import { defaultSave, SAVE_KEY, serialize } from '../src/core/save/save';
import { LEVELS } from '../src/core/levels';
import { current, placePiece } from './helpers';

const T0 = new Date('2026-01-01T12:00:00Z');
/** Tolérance faible (0,2 % des pixels) : une pièce mal dessinée doit suffire à faire échouer la comparaison. */
const SHOT = { maxDiffPixelRatio: 0.002, animations: 'disabled' } as const;

/** Masque l'interface DOM (polices, textes) : seul le dessin du plateau est comparé. La mise en page reste la même. */
async function boardShot(page: Page, name: string): Promise<void> {
  const tag = await page.addStyleTag({ content: '#ui { visibility: hidden !important; }' });
  await expect(page.locator('#board')).toHaveScreenshot(name, SHOT);
  await tag.evaluate((el) => (el as Element).remove());
}

/** Sauvegarde où tous les niveaux sont ouverts, pour aller directement dans chaque monde. */
function allUnlocked(): string {
  const d = defaultSave();
  for (const l of LEVELS) d.levels[l.id] = { solved: true, stars: 3, sparks: 0, pieces: 0 };
  d.settings.music = false;
  d.settings.sfx = false;
  return serialize(d);
}

async function openLevel(page: Page, id: string): Promise<void> {
  await page.addInitScript(
    ({ key, save }) => {
      // Math.random à graine fixe (mulberry32) : particules et secousses reproductibles.
      let a = 0x9e3779b9;
      Math.random = () => {
        a = (a + 0x6d2b79f5) | 0;
        let t = Math.imul(a ^ (a >>> 15), 1 | a);
        t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
        return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
      };
      localStorage.setItem(key, save);
    },
    { key: SAVE_KEY, save: allUnlocked() },
  );
  await page.clock.install({ time: T0 });
  await page.clock.pauseAt(T0);
  await page.goto('/');
  await expect.poll(() => page.evaluate(() => window.__kevcascade.assetsReady())).toBe(true);
  await page.getByTestId('open-map').click();
  await page.getByTestId(`level-${id}`).click();
  await expect.poll(async () => (await current(page))?.id).toBe(id);
  await page.clock.runFor(1000);
}

for (const id of ['1-1', '2-1', '3-1', '3-8']) {
  test(`plateau ${id} à l’ouverture`, async ({ page }) => {
    await openLevel(page, id);
    await boardShot(page, `plateau-${id}.png`);
  });
}

test('pièces posées puis réaction en cours (1-1)', async ({ page }) => {
  await openLevel(page, '1-1');
  const sol = await page.evaluate(() => window.__kevcascade.solution('1-1'));
  for (let i = 0; i < sol.length; i++) await placePiece(page, sol[i]!, i);
  await page.clock.runFor(500);
  await boardShot(page, 'pieces-1-1.png');
  await page.getByTestId('launch').click();
  await page.clock.runFor(1500);
  expect((await current(page))!.mode).not.toBe('edit');
  await boardShot(page, 'reaction-1-1.png');
});
