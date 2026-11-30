import { expect, test, type Page } from '@playwright/test';
import { current } from './helpers';
import { Finger } from './touch';

/** Téléphone couché : l'interface passe sur les côtés et le plateau prend toute la hauteur. */
type Rect = { left: number; top: number; right: number; bottom: number };

async function screenOf(page: Page, x: number, y: number) {
  return (await page.evaluate(({ x, y }) => window.__kevcascade.screenOf(x, y), { x, y }))!;
}

/** Rectangle du plateau à l'écran (coins du monde 10 × 16). */
async function board(page: Page): Promise<Rect> {
  const a = await screenOf(page, 0, 0);
  const b = await screenOf(page, 10, 16);
  return { left: a.x, top: a.y, right: b.x, bottom: b.y };
}

async function rectOf(page: Page, sel: string): Promise<Rect | null> {
  return page.evaluate((s) => {
    const el = document.querySelector(s);
    if (!el || (el as HTMLElement).hidden) return null;
    const r = el.getBoundingClientRect();
    return { left: r.left, top: r.top, right: r.right, bottom: r.bottom };
  }, sel);
}

const overlaps = (a: Rect, b: Rect) => a.left < b.right - 1 && b.left < a.right - 1 && a.top < b.bottom - 1 && b.top < a.bottom - 1;

/** Aucun bouton visible ne recouvre le plateau, tous restent à l'écran et assez grands pour le doigt. */
async function expectClearOfBoard(page: Page, w: number, h: number): Promise<void> {
  const r = await board(page);
  for (const sel of ['.hud-top [data-testid=back]', '.spark-meter', '.level-title', '.tray', '.hint']) {
    const box = await rectOf(page, sel);
    if (box) expect(overlaps(box, r), `${sel} recouvre le plateau`).toBe(false);
  }
  const buttons = await page.$$eval('.hud-top button, .tray button, .tray .piece', (els) =>
    els
      .filter((e) => !(e as HTMLElement).closest('[hidden]'))
      .map((e) => {
        const b = e.getBoundingClientRect();
        return { id: (e as HTMLElement).dataset.testid ?? e.className, l: b.left, t: b.top, r: b.right, b: b.bottom, w: b.width, h: b.height };
      }),
  );
  for (const b of buttons) {
    expect(b.w, b.id).toBeGreaterThanOrEqual(44);
    expect(b.h, b.id).toBeGreaterThanOrEqual(44);
    expect(b.l, b.id).toBeGreaterThanOrEqual(0);
    expect(b.t, b.id).toBeGreaterThanOrEqual(0);
    expect(b.r, b.id).toBeLessThanOrEqual(w);
    expect(b.b, b.id).toBeLessThanOrEqual(h);
  }
}

/** La fenêtre et tous ses boutons sont entièrement à l'écran, sans défilement. */
async function expectInside(page: Page, sel: string, h: number): Promise<void> {
  const r = await page.evaluate((s) => {
    const el = document.querySelector(s)!;
    const b = el.getBoundingClientRect();
    return { top: b.top, bottom: b.bottom, scroll: el.scrollHeight - el.clientHeight };
  }, sel);
  expect(r.top).toBeGreaterThanOrEqual(0);
  expect(r.bottom).toBeLessThanOrEqual(h);
  expect(r.scroll).toBeLessThanOrEqual(1);
  for (const b of await page.locator(`${sel} button`).all()) {
    const box = (await b.boundingBox())!;
    expect(box.y).toBeGreaterThanOrEqual(0);
    expect(box.y + box.height).toBeLessThanOrEqual(h);
    expect(box.height).toBeGreaterThanOrEqual(44);
  }
}

test.describe('téléphone couché', () => {
  test.skip(({ isMobile }) => !isMobile, 'Disposition en paysage : appareil mobile.');

  for (const [w, h] of [[863, 360], [568, 320]] as const) {
    test(`${w} × ${h} : plateau sur toute la hauteur, interface sur les côtés`, async ({ page }) => {
      await page.setViewportSize({ width: w, height: h });
      await page.goto('/');
      await page.getByTestId('open-map').click();
      await page.getByTestId('level-1-1').click();
      await expect.poll(async () => (await current(page))?.id).toBe('1-1');
      const r = await board(page);
      // Avant : ≈ 55 % de la hauteur (titre en haut, pièces en bas).
      expect(r.bottom - r.top).toBeGreaterThanOrEqual(h * 0.9);
      await expect(page.locator('.hint')).toBeVisible();
      await expectClearOfBoard(page, w, h);

      // Choisir une pièce fait apparaître ses boutons sans déplacer le plateau.
      await page.getByTestId('piece-plank').focus();
      await page.keyboard.press('Enter');
      await expect(page.getByTestId('rot-right')).toBeVisible();
      expect(await board(page)).toEqual(r);
      await expectClearOfBoard(page, w, h);
    });
  }

  test('niveau 1-1 gagné au doigt sur le plus petit téléphone couché, fenêtre de victoire entière', async ({ page }) => {
    await page.setViewportSize({ width: 568, height: 320 });
    await page.goto('/');
    await page.getByTestId('play').click();
    await expect.poll(async () => (await current(page))?.id).toBe('1-1');
    const finger = await Finger.on(page);
    const target = (await page.evaluate(() => window.__kevcascade.solution('1-1')))[0]!;
    // Au doigt, la pièce flotte 1,1 m au-dessus du doigt pour rester visible.
    const tray = (await page.getByTestId('piece-plank').boundingBox())!;
    const drop = await screenOf(page, target.x, target.y + 1.1);
    await finger.drag(tray.x + tray.width / 2, tray.y + tray.height / 2, drop.x, drop.y, 14);
    await expect.poll(async () => (await current(page))?.placements.length).toBe(1);
    expect((await current(page))!.placements[0]).toMatchObject({ kind: 'plank', x: target.x, y: target.y });
    const centre = await screenOf(page, target.x, target.y);
    await finger.tap(centre.x, centre.y);
    await expect.poll(async () => (await current(page))?.selected).toBe(0);
    const dir = target.angle <= 180 ? 'rot-right' : 'rot-left';
    for (let i = 0; i < 24 && (await current(page))!.placements[0]!.angle !== target.angle; i++) await page.getByTestId(dir).tap();
    expect((await current(page))!.placements).toEqual([target]);
    await page.getByTestId('launch').tap();
    await expect(page.getByTestId('result')).toBeVisible({ timeout: 60_000 });
    await expect(page.locator('[data-testid=result] svg.on')).toHaveCount(3);
    await page.waitForTimeout(600); // fin de l'animation d'arrivée
    // Avant : fenêtre de 338 px de haut, coupée en bas sur un écran de 320 px.
    await expectInside(page, '[data-testid=result]', 320);
    await page.getByTestId('next').tap();
    await expect.poll(async () => (await current(page))?.id).toBe('1-2');
  });

  test('réglages entiers et utilisables sur le plus petit téléphone couché', async ({ page }) => {
    await page.setViewportSize({ width: 568, height: 320 });
    await page.goto('/');
    await page.getByRole('button', { name: 'Réglages' }).tap();
    await expect(page.getByRole('dialog', { name: 'Réglages' })).toBeVisible();
    await page.waitForTimeout(600);
    await expectInside(page, '[role=dialog]', 320);
    const music = page.getByRole('checkbox', { name: 'Musique' });
    const was = await music.isChecked();
    await music.tap();
    expect(await music.isChecked()).toBe(!was);
    await page.getByRole('button', { name: 'Fermer' }).tap();
    await expect(page.getByRole('dialog')).toHaveCount(0);
  });

  test('tourner le téléphone en pleine partie garde les pièces et recadre le plateau', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('play').click();
    await expect.poll(async () => (await current(page))?.id).toBe('1-1');
    await page.getByTestId('piece-plank').focus();
    await page.keyboard.press('Enter');
    await expect.poll(async () => (await current(page))?.placements.length).toBe(1);
    const before = (await current(page))!.placements;
    const portrait = await board(page);

    await page.setViewportSize({ width: 863, height: 360 });
    await expect.poll(async () => (await board(page)).bottom - (await board(page)).top).toBeGreaterThanOrEqual(324);
    expect((await current(page))!.placements).toEqual(before);
    await expectClearOfBoard(page, 863, 360);

    await page.setViewportSize({ width: 412, height: 839 });
    await expect.poll(async () => board(page)).toEqual(portrait);
    expect((await current(page))!.placements).toEqual(before);
  });
});
