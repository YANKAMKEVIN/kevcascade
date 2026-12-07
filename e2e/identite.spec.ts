/**
 * Identité « jouet mécanique » : leviers de l'écran titre (verbe, ordre, accessibilité),
 * lettrage Rye embarqué, réaction en chaîne coupée sous prefers-reduced-motion, levier du plateau.
 */
import { expect, test, type Page } from '@playwright/test';
import { ENTREES_TITRE, VERBE } from '../src/ui/habillage/vocabulaire';
import { current, placePiece } from './helpers';

const animation = (page: Page, sel: string) => page.locator(sel).first().evaluate((el) => getComputedStyle(el).animationName);

test.describe('écran titre : le coffret à leviers', () => {
  test('les leviers portent le verbe du jeu, dans l’ordre, avec un nom accessible', async ({ page }) => {
    await page.goto('/');
    const menu = page.getByRole('navigation', { name: 'Menu principal' });
    await expect(menu).toBeVisible();
    const boutons = menu.getByRole('button');
    await expect(boutons).toHaveCount(ENTREES_TITRE.length);
    for (const [i, e] of ENTREES_TITRE.entries()) await expect(boutons.nth(i)).toHaveAccessibleName(new RegExp(`^${e.libelle}`));
    await expect(page.getByRole('button', { name: VERBE })).toBeVisible();
    await expect(page.getByText('Jouer', { exact: true })).toHaveCount(0);
    // Le mécanisme (bras, pommeau, pivot) et la cascade sont décoratifs.
    for (const m of await page.locator('.levier__mecanisme').all()) await expect(m).toHaveAttribute('aria-hidden', 'true');
    await expect(page.getByTestId('cascade')).toHaveAttribute('aria-hidden', 'true');
    await expect(page.getByRole('heading', { level: 1, name: 'Mécanimo' })).toBeVisible();
  });

  test('cibles tactiles d’au moins 48 px', async ({ page }) => {
    await page.goto('/');
    for (const b of await page.locator('.title-actions .levier').all()) {
      const box = (await b.boundingBox())!;
      expect(box.height).toBeGreaterThanOrEqual(48);
      expect(box.width).toBeGreaterThanOrEqual(48);
    }
  });

  test('au clavier : focus visible et levier qui se prépare', async ({ page }, info) => {
    test.skip(info.project.name !== 'bureau', 'Clavier : bureau.');
    await page.goto('/');
    for (let i = 0; i < 6 && !(await page.getByTestId('play').evaluate((b) => b === document.activeElement)); i++) await page.keyboard.press('Tab');
    const play = page.getByTestId('play');
    await expect(play).toBeFocused();
    const style = await play.evaluate((b) => {
      const s = getComputedStyle(b);
      return { outline: s.outlineStyle, width: parseFloat(s.outlineWidth), bras: getComputedStyle(b.querySelector('.levier__bras')!).transform };
    });
    expect(style.outline).toBe('solid');
    expect(style.width).toBeGreaterThanOrEqual(2);
    // Au focus, le levier se prépare (il n'est plus dans sa position de repos).
    const repos = await page.getByTestId('open-map').evaluate((b) => getComputedStyle(b.querySelector('.levier__bras')!).transform);
    await expect.poll(() => play.evaluate((b) => getComputedStyle(b.querySelector('.levier__bras')!).transform)).not.toBe(repos);
  });

  test('le titre est écrit en Rye, embarquée avec le jeu', async ({ page }) => {
    await page.goto('/');
    await page.evaluate(() => document.fonts.ready);
    expect(await page.locator('.logo').evaluate((el) => getComputedStyle(el).fontFamily)).toMatch(/^"?Rye"?/);
    expect(await page.evaluate(() => document.fonts.check('40px Rye', 'Mécanimo'))).toBe(true);
  });

  test('la réaction en chaîne tourne en boucle au repos', async ({ page }) => {
    await page.goto('/');
    expect(await animation(page, '.cascade__course')).toBe('cascade-course');
    expect(await animation(page, '.cascade__domino')).toBe('cascade-domino');
    expect(await page.locator('.cascade__course').evaluate((el) => getComputedStyle(el).animationIterationCount)).toBe('infinite');
  });
});

test.describe('prefers-reduced-motion', () => {
  test.use({ reducedMotion: 'reduce' });
  test('la bille et les dominos restent immobiles, le menu reste complet', async ({ page }) => {
    await page.goto('/');
    expect(await animation(page, '.cascade__course')).toBe('none');
    expect(await animation(page, '.cascade__domino')).toBe('none');
    expect(await page.locator('.title-actions .levier__pommeau').first().evaluate((el) => getComputedStyle(el, '::after').animationName)).toBe('none');
    await expect(page.locator('.cascade__bille')).toBeVisible();
    await expect(page.getByRole('navigation', { name: 'Menu principal' }).getByRole('button')).toHaveCount(ENTREES_TITRE.length);
  });
});

test('plateau : le levier « Lancer » s’abaisse pendant la réaction et se grave « Arrêter »', async ({ page }) => {
  await page.goto('/');
  await page.getByTestId('play').click();
  await expect.poll(async () => (await current(page))?.id).toBe('1-1');
  const launch = page.getByTestId('launch');
  await expect(launch).toHaveAccessibleName('Lancer');
  await expect(launch).not.toHaveClass(/levier--tire/);
  const sol = await page.evaluate(() => window.__kevcascade.solution('1-1'));
  for (let i = 0; i < sol.length; i++) await placePiece(page, sol[i]!, i);
  await launch.click();
  await expect(launch).toHaveAccessibleName('Arrêter');
  await expect(launch).toHaveClass(/levier--tire/);
  // Réglette à étincelles : un nom qui dit le compte.
  await expect(page.locator('.spark-meter')).toHaveAttribute('aria-label', /^Étincelles : \d sur 2$/);
});

test.describe('téléphone couché : le coffret tient à l’écran', () => {
  test.skip(({ isMobile }) => !isMobile, 'Disposition en paysage : appareil mobile.');
  for (const [w, h] of [[844, 390], [568, 320]] as const) {
    test(`${w} × ${h}`, async ({ page }) => {
      await page.setViewportSize({ width: w, height: h });
      await page.goto('/');
      const r = (await page.locator('.coffret').boundingBox())!;
      expect(r.y).toBeGreaterThanOrEqual(0);
      expect(r.y + r.height).toBeLessThanOrEqual(h);
      expect(r.x + r.width).toBeLessThanOrEqual(w);
      expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);
      for (const b of await page.locator('.title-actions .levier').all()) expect((await b.boundingBox())!.height).toBeGreaterThanOrEqual(48);
    });
  }
});
