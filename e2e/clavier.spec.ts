import { expect, test, type Page } from '@playwright/test';
import { current, solveCurrentLevel, type Pl } from './helpers';

/** Scénarios clavier : bureau seulement. */
const bureau = (): void => test.skip(test.info().project.name !== 'bureau', 'Clavier : scénarios bureau.');

/** Amène la pièce sélectionnée sur la cible avec R et les flèches, comme au clavier. */
async function steer(page: Page, index: number, p: Pl): Promise<void> {
  for (let i = 0; i < 26 && (await current(page))!.placements[index]!.angle !== p.angle; i++) await page.keyboard.press(p.angle <= 180 ? 'r' : 'q');
  for (let i = 0; i < 120; i++) {
    const c = (await current(page))!.placements[index]!;
    if (Math.abs(c.x - p.x) < 1e-6 && Math.abs(c.y - p.y) < 1e-6) break;
    const dx = Math.round((p.x - c.x) * 4);
    const dy = Math.round((p.y - c.y) * 4);
    await page.keyboard.press(dx > 0 ? 'ArrowRight' : dx < 0 ? 'ArrowLeft' : dy > 0 ? 'ArrowDown' : 'ArrowUp');
  }
  expect((await current(page))!.placements[index]).toEqual(p);
}

test('niveau 1-1 joué entièrement au clavier, du titre au niveau suivant', async ({ page }) => {
  bureau();
  const errors: string[] = [];
  page.on('pageerror', (e) => errors.push(e.message));
  await page.goto('/');
  await expect(page.getByTestId('title')).toBeVisible();
  // Tab jusqu'à « Jouer », Entrée.
  for (let i = 0; i < 6 && !(await page.getByTestId('play').evaluate((b) => b === document.activeElement)); i++) await page.keyboard.press('Tab');
  await page.keyboard.press('Enter');
  await expect.poll(async () => (await current(page))?.id).toBe('1-1');

  const sol = await page.evaluate(() => window.__kevcascade.solution('1-1'));
  for (let i = 0; i < sol.length; i++) {
    const piece = page.getByTestId(`piece-${sol[i]!.kind}`);
    // La pièce du plateau d'outils se rejoint au clavier (Tab) et se pose avec Entrée.
    for (let t = 0; t < 12 && !(await piece.evaluate((el) => el === document.activeElement)); t++) await page.keyboard.press('Tab');
    await expect(piece).toBeFocused();
    await page.keyboard.press('Enter');
    await expect.poll(async () => (await current(page))?.placements.length).toBe(i + 1);
    expect((await current(page))!.selected).toBe(i);
    await steer(page, i, sol[i]!);
  }
  await expect(page.getByTestId('piece-plank')).toHaveAttribute('aria-label', /0 en réserve/);

  // Entrée sur la pièce épuisée ne pose rien.
  await page.getByTestId('piece-plank').focus();
  await page.keyboard.press('Enter');
  expect((await current(page))!.placements).toHaveLength(sol.length);

  await page.getByTestId('launch').focus();
  await page.keyboard.press('Enter');
  await expect(page.getByTestId('result')).toBeVisible({ timeout: 60_000 });
  await expect(page.locator('[data-testid=result] svg.on')).toHaveCount(3);
  // Le focus entre dans la fenêtre ; Tab mène à Rejouer puis Suivant.
  await expect(page.getByTestId('result')).toBeFocused();
  await page.keyboard.press('Tab');
  await expect(page.getByTestId('retry')).toBeFocused();
  await page.keyboard.press('Tab');
  await expect(page.getByTestId('next')).toBeFocused();
  await page.keyboard.press('Enter');
  await expect.poll(async () => (await current(page))?.id).toBe('1-2');
  expect(errors).toEqual([]);
});

test('N change de pièce sélectionnée, Suppr la retire, flèches sans sélection inertes', async ({ page }) => {
  bureau();
  await page.goto('/');
  await page.getByTestId('play').click();
  await expect.poll(async () => (await current(page))?.id).toBe('1-1');
  await solveCurrentLevel(page);
  await page.getByTestId('next').click();
  await expect.poll(async () => (await current(page))?.id).toBe('1-2');
  await page.getByTestId('piece-plank').focus();
  await page.keyboard.press('Enter');
  await page.keyboard.press('Enter');
  await expect.poll(async () => (await current(page))?.placements.length).toBe(2);
  const before = (await current(page))!.placements;
  expect(before[0]).not.toEqual(before[1]);
  expect((await current(page))!.selected).toBe(1);
  await page.keyboard.press('n');
  expect((await current(page))!.selected).toBe(0);
  await page.keyboard.press('Shift+N');
  expect((await current(page))!.selected).toBe(1);
  await page.keyboard.press('ArrowDown');
  expect((await current(page))!.placements[1]!.y).toBeGreaterThan(before[1]!.y);
  await page.keyboard.press('Delete');
  expect((await current(page))!.placements).toHaveLength(1);
  expect((await current(page))!.selected).toBe(-1);
  const left = (await current(page))!.placements;
  await page.keyboard.press('ArrowLeft');
  expect((await current(page))!.placements).toEqual(left);
  // Le brouillon posé au clavier est sauvegardé comme un autre.
  await page.reload();
  await page.getByTestId('play').click();
  await expect.poll(async () => (await current(page))?.id).toBe('1-2');
  await expect.poll(async () => (await current(page))?.placements).toEqual(left);
});

test('Espace pendant un glisser : la réaction part sans poser la pièce tenue', async ({ page }) => {
  bureau();
  await page.goto('/');
  await page.getByTestId('play').click();
  await expect.poll(async () => (await current(page))?.id).toBe('1-1');
  const sol = await page.evaluate(() => window.__kevcascade.solution('1-1'));
  const box = (await page.getByTestId('piece-plank').boundingBox())!;
  const target = (await page.evaluate(({ x, y }) => window.__kevcascade.screenOf(x, y), sol[0]!))!;
  await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
  await page.mouse.down();
  await page.mouse.move(target.x, target.y, { steps: 8 });
  await page.locator('body').press(' ');
  await expect.poll(async () => (await current(page))?.mode).toBe('run');
  await page.mouse.up();
  // Avant la correction, la planche était posée pendant la réaction et la partie remise à zéro.
  const after = (await current(page))!;
  expect(after.placements).toEqual([]);
  expect(after.mode).not.toBe('edit');
});

test('Réglages : le focus entre dans la fenêtre et Échap la ferme', async ({ page }) => {
  bureau();
  await page.goto('/');
  await page.getByRole('button', { name: 'Réglages' }).click();
  const dialog = page.getByRole('dialog', { name: 'Réglages' });
  await expect(dialog.getByLabel('Effets sonores')).toBeFocused();
  await page.keyboard.press('Space');
  expect((await page.evaluate(() => window.__kevcascade.save())).settings.sfx).toBe(false);
  await page.keyboard.press('Escape');
  await expect(dialog).toBeHidden();
  await expect(page.getByTestId('title')).toBeVisible();
});
