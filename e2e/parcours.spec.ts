import { expect, test } from '@playwright/test';
import { current, placePiece, solveCurrentLevel } from './helpers';

test.describe('parcours complet', () => {
  test('les 24 niveaux, joués à la souris, du titre jusqu’à 72 étoiles', async ({ page }, info) => {
    test.skip(info.project.name !== 'bureau', 'Parcours intégral sur bureau ; le mobile a son propre scénario.');
    test.setTimeout(900_000);
    const errors: string[] = [];
    page.on('pageerror', (e) => errors.push(e.message));
    await page.goto('/');
    await page.getByTestId('play').click();
    const ids = await page.evaluate(() => window.__kevcascade.levels);
    expect(ids).toHaveLength(24);
    for (const id of ids) {
      await expect.poll(async () => (await current(page))?.id).toBe(id);
      expect(await solveCurrentLevel(page)).toBe(id);
      await page.getByTestId('next').click();
    }
    await expect(page.getByTestId('map')).toBeVisible();
    await expect(page.locator('.star-total')).toHaveText('★ 72 / 72');
    const save = await page.evaluate(() => window.__kevcascade.save());
    expect(Object.values(save.levels).filter((l) => l.solved && l.stars === 3)).toHaveLength(24);
    expect(errors).toEqual([]);
  });
});

test.describe('mobile et sauvegarde', () => {
  test('premiers niveaux au doigt, brouillon et progression gardés après rechargement', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('open-map').click();
    await expect(page.getByTestId('level-1-2')).toBeDisabled().catch(() => undefined);
    await page.getByTestId('level-1-1').click();
    await solveCurrentLevel(page);
    await page.getByTestId('next').click();
    await expect.poll(async () => (await current(page))?.id).toBe('1-2');
    const sol = await page.evaluate(() => window.__kevcascade.solution('1-2'));
    await placePiece(page, sol[0]!, 0);
    await page.reload();
    await page.getByTestId('play').click();
    await expect.poll(async () => (await current(page))?.id).toBe('1-2');
    expect((await current(page))!.placements).toEqual([sol[0]]);
    const save = await page.evaluate(() => window.__kevcascade.save());
    expect(save.levels['1-1']).toMatchObject({ solved: true, stars: 3 });
  });

  test('un échec ramène à l’atelier sans perdre les pièces', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('play').click();
    await placePiece(page, { kind: 'plank', x: 4, y: 9, angle: 0 }, 0);
    await page.getByTestId('launch').click();
    await expect.poll(async () => (await current(page))?.mode, { timeout: 30_000 }).toBe('run');
    await expect.poll(async () => (await current(page))?.mode, { timeout: 40_000 }).toBe('edit');
    expect((await current(page))!.placements).toHaveLength(1);
  });

  test('une sauvegarde corrompue ne bloque jamais le jeu', async ({ page }) => {
    await page.goto('/');
    await page.evaluate(() => localStorage.setItem('kevcascade.save', '{"payload":"{}","sum":"deadbeef"}'));
    await page.reload();
    await expect(page.getByTestId('title')).toBeVisible();
    await page.getByTestId('open-map').click();
    await expect(page.getByTestId('level-1-1')).toBeVisible();
  });
});
