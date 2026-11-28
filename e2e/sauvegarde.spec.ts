import { expect, test, type Page } from '@playwright/test';
import { current, solveCurrentLevel } from './helpers';

/** Simule un stockage plein : toute écriture lève QuotaExceededError, comme un vrai navigateur. */
async function storageFull(page: Page, full: boolean): Promise<void> {
  await page.evaluate((f) => {
    const w = window as unknown as { __realSetItem?: Storage['setItem'] };
    w.__realSetItem ??= Storage.prototype.setItem;
    Storage.prototype.setItem = f
      ? function () {
          throw new DOMException('plein', 'QuotaExceededError');
        }
      : w.__realSetItem;
  }, full);
}

async function toggleMusic(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Réglages' }).click();
  const dialog = page.getByRole('dialog', { name: 'Réglages' });
  await dialog.getByLabel('Musique').click();
  await dialog.getByRole('button', { name: 'Fermer' }).click();
}

test.describe('alerte quand la sauvegarde échoue', () => {
  test('stockage plein : alerte visible, fermable, puis disparaît quand la sauvegarde refonctionne', async ({ page }) => {
    const errors: string[] = [];
    page.on('pageerror', (e) => errors.push(e.message));
    await page.goto('/');
    const alert = page.getByTestId('save-alert');
    // Rien à signaler tant que tout va bien.
    await toggleMusic(page);
    await expect(alert).toHaveCount(0);

    await storageFull(page, true);
    await toggleMusic(page);
    await expect(alert).toBeVisible();
    await expect(alert).toHaveAttribute('role', 'alert');
    await expect(alert).toContainText('Sauvegarde impossible');
    // Le bandeau tient dans l'écran (mobile compris) et laisse le jeu utilisable.
    const box = (await alert.boundingBox())!;
    expect(box.x).toBeGreaterThanOrEqual(0);
    expect(box.x + box.width).toBeLessThanOrEqual(page.viewportSize()!.width);

    // Fermée par le joueur : elle ne revient pas à chaque écriture ratée.
    await page.getByTestId('save-alert-close').click();
    await expect(alert).toHaveCount(0);
    await toggleMusic(page);
    await expect(alert).toHaveCount(0);

    // La partie continue en mémoire : on gagne un niveau, les étoiles sont comptées.
    await page.getByTestId('play').click();
    await expect.poll(async () => (await current(page))?.id).toBe('1-1');
    await solveCurrentLevel(page);
    expect((await page.evaluate(() => window.__kevcascade.save())).levels['1-1']?.stars).toBe(3);
    await page.getByTestId('result').getByRole('button', { name: 'Carte', exact: true }).click();

    // Le stockage se libère : la sauvegarde suivante réussit et contient la victoire.
    await storageFull(page, false);
    await page.getByRole('button', { name: 'Retour', exact: true }).click();
    await toggleMusic(page);
    await expect(alert).toHaveCount(0);
    const stored = await page.evaluate(() => localStorage.getItem('kevcascade.save'));
    expect(stored).toContain('1-1');

    // Nouvel échec plus tard : l'alerte réapparaît (le « Compris » ne valait que pour l'épisode précédent).
    await storageFull(page, true);
    await toggleMusic(page);
    await expect(alert).toBeVisible();
    expect(errors).toEqual([]);
  });

  test('stockage interdit dès le chargement : alerte à la première sauvegarde', async ({ page }) => {
    await page.addInitScript(() => {
      Object.defineProperty(window, 'localStorage', {
        configurable: true,
        get() {
          throw new DOMException('interdit', 'SecurityError');
        },
      });
    });
    await page.goto('/');
    await expect(page.getByTestId('title')).toBeVisible();
    await expect(page.getByTestId('save-alert')).toHaveCount(0);
    await toggleMusic(page);
    await expect(page.getByTestId('save-alert')).toBeVisible();
    await page.getByTestId('save-alert-close').focus();
    await page.keyboard.press('Enter');
    await expect(page.getByTestId('save-alert')).toHaveCount(0);
  });
});
