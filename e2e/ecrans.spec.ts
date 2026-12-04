import { expect, test, type Page } from '@playwright/test';
import { current, placePiece, solveCurrentLevel } from './helpers';
import { Finger } from './touch';

async function screenOf(page: Page, x: number, y: number) {
  return (await page.evaluate(({ x, y }) => window.__kevcascade.screenOf(x, y), { x, y }))!;
}

test.describe('traversée des écrans', () => {
  test('titre → mondes → niveau → victoire → carte → titre, avec réglages', async ({ page }) => {
    const errors: string[] = [];
    page.on('pageerror', (e) => errors.push(e.message));
    await page.goto('/');
    await expect(page.getByTestId('title')).toBeVisible();
    await expect(page.getByTestId('play').locator('.levier__libelle')).toHaveText('Lancer la bille');
    await expect(page.getByTestId('play').locator('.levier__note')).toHaveText('Premier diorama · Premier élan');
    await expect(page.locator('.credit')).toContainText('0 / 72');

    // Réglages : les choix sont sauvegardés.
    await page.getByRole('button', { name: 'Réglages' }).click();
    const dialog = page.getByRole('dialog', { name: 'Réglages' });
    await expect(dialog).toBeVisible();
    await dialog.getByLabel('Musique').uncheck();
    await dialog.getByRole('button', { name: 'Fermer' }).click();
    await expect(dialog).toBeHidden();
    expect((await page.evaluate(() => window.__kevcascade.save())).settings.music).toBe(false);

    // Carte des mondes : 3 mondes, 24 niveaux, seul le premier est ouvert.
    await page.getByTestId('open-map').click();
    await expect(page.getByTestId('map')).toBeVisible();
    await expect(page.locator('.world')).toHaveCount(3);
    await expect(page.locator('.level-btn')).toHaveCount(24);
    await expect(page.locator('.level-btn.locked')).toHaveCount(23);
    // Un niveau verrouillé ne réagit pas (même si l'événement clic l'atteint).
    await page.getByTestId('level-1-2').dispatchEvent('click');
    await expect(page.getByTestId('map')).toBeVisible();
    expect(await current(page)).toBeNull();

    // Niveau, victoire, retour à la carte.
    await page.getByTestId('level-1-1').click();
    await expect.poll(async () => (await current(page))?.id).toBe('1-1');
    await solveCurrentLevel(page);
    await page.getByTestId('result').getByRole('button', { name: 'Carte', exact: true }).click();
    await expect(page.getByTestId('map')).toBeVisible();
    await expect(page.locator('.star-total')).toHaveText('★ 3 / 72');
    await expect(page.locator('.level-btn.locked')).toHaveCount(22);
    await expect(page.getByTestId('level-1-2')).toHaveClass(/current/);

    // Retour au titre : le levier principal reprend au niveau suivant.
    await page.getByRole('button', { name: 'Retour', exact: true }).click();
    await expect(page.getByTestId('play').locator('.levier__libelle')).toHaveText('Lancer la bille');
    await expect(page.getByTestId('play').locator('.levier__note')).toHaveText('Reprendre au 1-2 · Zigzag');
    await page.getByTestId('play').click();
    await expect.poll(async () => (await current(page))?.id).toBe('1-2');
    await page.getByTestId('back').click();
    await expect(page.getByTestId('map')).toBeVisible();
    expect(errors).toEqual([]);
  });

  test('Entrée/Espace sur la fenêtre de victoire n’arrêtent pas la partie derrière', async ({ page }, info) => {
    test.skip(info.project.name !== 'bureau', 'Clavier : scénario bureau.');
    await page.goto('/');
    await page.getByTestId('play').click();
    await solveCurrentLevel(page);
    await page.keyboard.press('Space');
    await page.keyboard.press('Enter');
    await expect(page.getByTestId('result')).toBeVisible();
    expect((await current(page))!.mode).toBe('done');
    // Le clavier fonctionne normalement dans l'atelier : Rejouer, puis Espace lance.
    await page.getByTestId('retry').click();
    await expect.poll(async () => (await current(page))?.mode).toBe('edit');
    await page.locator('body').focus();
    await page.keyboard.press('Space');
    await expect.poll(async () => (await current(page))?.mode).not.toBe('edit');
  });
});

test.describe('mobile : doigt, densité de pixels, pause', () => {
  test('poser, déplacer et tourner une pièce au doigt, puis gagner', async ({ page }, info) => {
    test.skip(info.project.name !== 'mobile', 'Gestes tactiles : appareil mobile.');
    await page.goto('/');
    await page.getByTestId('play').click();
    await expect.poll(async () => (await current(page))?.id).toBe('1-1');
    const finger = await Finger.on(page);
    const target = (await page.evaluate(() => window.__kevcascade.solution('1-1')))[0]!;

    // 1) Poser depuis le plateau d'outils : au doigt, la pièce flotte 1,1 m au-dessus du doigt
    //    pour rester visible ; on vise d'abord un point décalé de 1 m à gauche.
    const tray = (await page.getByTestId('piece-plank').boundingBox())!;
    const drop = await screenOf(page, target.x - 1, target.y + 1.1);
    await finger.drag(tray.x + tray.width / 2, tray.y + tray.height / 2, drop.x, drop.y, 14);
    await expect.poll(async () => (await current(page))?.placements.length).toBe(1);
    const placed = (await current(page))!.placements[0]!;
    expect(placed).toMatchObject({ kind: 'plank', x: target.x - 1, y: target.y, angle: 0 });

    // 2) Déplacer en saisissant la pièce hors de son centre : elle garde son décalage sous le doigt.
    const grab = await screenOf(page, placed.x + 0.6, placed.y);
    const to = await screenOf(page, placed.x + 1.6, placed.y);
    await finger.drag(grab.x, grab.y, to.x, to.y, 10);
    await expect.poll(async () => (await current(page))?.placements[0]?.x).toBe(target.x);
    expect((await current(page))!.placements[0]!.y).toBe(target.y);

    // 3) Tourner avec les boutons, au doigt.
    const centre = await screenOf(page, target.x, target.y);
    await finger.tap(centre.x, centre.y);
    await expect.poll(async () => (await current(page))?.selected).toBe(0);
    const dir = target.angle <= 180 ? 'rot-right' : 'rot-left';
    for (let i = 0; i < 24 && (await current(page))!.placements[0]!.angle !== target.angle; i++) await page.getByTestId(dir).tap();
    expect((await current(page))!.placements).toEqual([target]);

    // 4) Lancer au doigt : victoire 3 étoiles.
    await page.getByTestId('launch').tap();
    await expect(page.getByTestId('result')).toBeVisible({ timeout: 60_000 });
    await expect(page.locator('[data-testid=result] svg.on')).toHaveCount(3);
  });

  test('densité de pixels plafonnée à 2 sur un écran plus dense', async ({ page }, info) => {
    test.skip(info.project.name !== 'mobile', 'Écran dense : appareil mobile.');
    await page.goto('/');
    await page.getByTestId('play').click();
    await expect.poll(async () => (await current(page))?.id).toBe('1-1');
    const r = await page.evaluate(() => {
      const c = document.getElementById('board') as HTMLCanvasElement;
      return { device: devicePixelRatio, used: window.__kevcascade.pixelRatio(), ratio: c.width / c.clientWidth };
    });
    expect(r.device).toBeGreaterThan(2);
    expect(r.used).toBeLessThanOrEqual(2);
    expect(r.ratio).toBeLessThanOrEqual(2.01);
  });

  test('la partie se met en pause quand l’onglet est caché', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('play').click();
    await placePiece(page, (await page.evaluate(() => window.__kevcascade.solution('1-1')))[0]!, 0);
    await page.getByTestId('launch').click();
    await expect.poll(async () => (await current(page))?.time).toBeGreaterThan(0.3);
    const setHidden = (hidden: boolean) =>
      page.evaluate((h) => {
        Object.defineProperty(document, 'hidden', { configurable: true, get: () => h });
        Object.defineProperty(document, 'visibilityState', { configurable: true, get: () => (h ? 'hidden' : 'visible') });
        document.dispatchEvent(new Event('visibilitychange'));
      }, hidden);
    await setHidden(true);
    expect(await page.evaluate(() => window.__kevcascade.paused())).toBe(true);
    const t0 = (await current(page))!.time;
    await page.waitForTimeout(600);
    expect((await current(page))!.time).toBe(t0);
    await setHidden(false);
    expect(await page.evaluate(() => window.__kevcascade.paused())).toBe(false);
    await expect.poll(async () => (await current(page))!.time).toBeGreaterThan(t0);
  });
});
