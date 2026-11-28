import { expect, type Page } from '@playwright/test';

type Pl = { kind: string; x: number; y: number; angle: number };
type Probe = {
  levels: string[];
  current(): { id: string; mode: string; outcome: string; placements: Pl[]; sparks: number; time: number; selected: number } | null;
  screenOf(x: number, y: number): { x: number; y: number } | null;
  solution(id: string): Pl[];
  save(): { levels: Record<string, { solved: boolean; stars: number }>; settings: Record<string, boolean> };
  paused(): boolean;
  pixelRatio(): number;
  assetsReady(): boolean;
};
declare global {
  interface Window {
    __kevcascade: Probe;
  }
}

export type { Pl };

export async function current(page: Page) {
  return page.evaluate(() => window.__kevcascade.current());
}

/** Glisse une pièce du plateau d'outils vers un point du monde, puis la tourne avec les boutons. */
export async function placePiece(page: Page, p: Pl, index: number): Promise<void> {
  const tray = page.getByTestId(`piece-${p.kind}`);
  const box = (await tray.boundingBox())!;
  const target = (await page.evaluate(({ x, y }) => window.__kevcascade.screenOf(x, y), { x: p.x, y: p.y }))!;
  await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
  await page.mouse.down();
  await page.mouse.move(target.x, target.y - 20, { steps: 6 });
  await page.mouse.move(target.x, target.y, { steps: 4 });
  await page.mouse.up();
  await expect.poll(async () => (await current(page))?.placements.length).toBe(index + 1);
  const dir = p.angle <= 180 ? 'rot-right' : 'rot-left';
  for (let i = 0; i < 26; i++) {
    const cur = (await current(page))!.placements[index]!;
    expect(cur.x).toBeCloseTo(p.x, 5);
    expect(cur.y).toBeCloseTo(p.y, 5);
    if (cur.angle === p.angle) return;
    await page.getByTestId(dir).click();
  }
  throw new Error(`Angle ${p.angle} jamais atteint`);
}

/** Joue un niveau entièrement par l'interface, avec la solution de référence. */
export async function solveCurrentLevel(page: Page): Promise<string> {
  const cur = (await current(page))!;
  if (cur.placements.length) await page.getByTestId('clear').click();
  const sol = await page.evaluate((id) => window.__kevcascade.solution(id), cur.id);
  for (let i = 0; i < sol.length; i++) await placePiece(page, sol[i]!, i);
  await page.getByTestId('launch').click();
  await expect(page.getByTestId('result')).toBeVisible({ timeout: 60_000 });
  await expect(page.locator('[data-testid=result] svg.on')).toHaveCount(3);
  return cur.id;
}
