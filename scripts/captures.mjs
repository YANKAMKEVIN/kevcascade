// Captures d'écran de présentation : node scripts/captures.mjs [dossier] (serveur preview sur :4173 requis)
import { chromium } from 'playwright';
import { mkdirSync } from 'node:fs';
const out = process.argv[2] ?? 'captures';
mkdirSync(out, { recursive: true });
const b = await chromium.launch({ executablePath: process.env.PW_CHROMIUM_PATH || undefined });
const ctx = await b.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2, isMobile: true, hasTouch: true });
const p = await ctx.newPage();
const cur = () => p.evaluate(() => window.__kevcascade.current());
async function place(pl, i) {
  const box = await p.getByTestId(`piece-${pl.kind}`).boundingBox();
  const t = await p.evaluate(({ x, y }) => window.__kevcascade.screenOf(x, y), pl);
  await p.mouse.move(box.x + box.width / 2, box.y + box.height / 2); await p.mouse.down();
  await p.mouse.move(t.x, t.y, { steps: 8 }); await p.mouse.up();
  for (let k = 0; k < 26; k++) { const c = (await cur()).placements[i]; if (c.angle === pl.angle) break; await p.getByTestId(pl.angle <= 180 ? 'rot-right' : 'rot-left').click(); }
}
async function level(id, shots) {
  await p.evaluate(() => 0);
  const sol = await p.evaluate((i) => window.__kevcascade.solution(i), id);
  for (let i = 0; i < sol.length; i++) await place(sol[i], i);
  await p.mouse.click(5, 300);
  await p.screenshot({ path: `${out}/${shots}_atelier.png` });
  await p.getByTestId('launch').click();
  for (const [ms, name] of [[1600, 'reaction'], [1500, 'cascade']]) { await p.waitForTimeout(ms); await p.screenshot({ path: `${out}/${shots}_${name}.png` }); }
  await p.getByTestId('result').waitFor({ timeout: 30000 });
  await p.waitForTimeout(1200);
  await p.screenshot({ path: `${out}/${shots}_victoire.png` });
}
await p.goto('http://localhost:4173/'); await p.waitForTimeout(1200);
await p.screenshot({ path: `${out}/01_titre.png` });
await p.getByTestId('open-map').click(); await p.waitForTimeout(600);
await p.screenshot({ path: `${out}/02_carte.png` });
await p.getByTestId('level-1-1').click(); await p.waitForTimeout(600);
await level('1-1', '03');
// Débloque tout pour montrer les mondes suivants.
await p.evaluate(() => {
  const ids = window.__kevcascade.levels; const levels = {}; for (const id of ids) levels[id] = { solved: true, stars: 3, sparks: 2, pieces: 1 };
  const payload = JSON.stringify({ version: 2, levels, drafts: {}, settings: { sfx: true, music: true, haptics: true }, stats: { launches: 1, wins: 24 } });
  let h = 0x811c9dc5; for (let i = 0; i < payload.length; i++) { h ^= payload.charCodeAt(i); h = Math.imul(h, 0x01000193); }
  localStorage.setItem('kevcascade.save', JSON.stringify({ payload, sum: (h >>> 0).toString(16).padStart(8, '0') }));
});
for (const [id, n] of [['1-8', '04'], ['2-7', '05'], ['3-2', '06'], ['3-8', '07']]) {
  await p.goto('http://localhost:4173/'); await p.getByTestId('open-map').click(); await p.getByTestId(`level-${id}`).click(); await p.waitForTimeout(500);
  await level(id, n);
}
await b.close();
