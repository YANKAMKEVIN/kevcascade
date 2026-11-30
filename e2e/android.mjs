/**
 * Parcours complet de l'appli Android de Mécanimo sur un vrai Android (émulateur de la CI ou
 * téléphone branché en USB) : installation, démarrage, polices embarquées, pont natif, réglages,
 * carte des dioramas, niveau 1-1 résolu au doigt (planche glissée depuis le plateau d'outils puis
 * tournée, « Lancer » jusqu'aux trois étoiles), bouton retour (réglages, niveau, carte, titre),
 * arrière-plan (brouillon gardé, boucle relancée au retour), paysage, cadence d'images, sortie.
 *
 * Lancer : npm run mobile:test -- [chemin/vers/app.apk]
 * (APK de debug par défaut : il autorise l'inspection de la WebView par adb)
 */
import { spawn } from 'node:child_process';
import { createWriteStream, mkdirSync, readFileSync } from 'node:fs';
import { back, check, diag, finish, homeAndBack, inForeground, launch, measureFps, MIN_FPS, rotate, screenPoint, sh, shot, sleep, tapOn, until, VERSION } from './android-kit.mjs';

const APK = process.argv[2] || 'android/app/build/outputs/apk/debug/app-debug.apk';
const T = (id) => `[data-testid="${id}"]`;
const niveau = (page) => page.evaluate(() => window.__kevcascade.current());

// Prédicats exécutés dans la page : ils ne dépendent que de leur argument.
/** Écran `id` (title, map) sans les réglages par-dessus. */
const ecran = (id) => !!document.querySelector(`[data-testid="${id}"]`) && !document.querySelector('.modal[aria-label="Réglages"]');
/** Niveau `id` ouvert. */
const enNiveau = (id) => window.__kevcascade.current()?.id === id;

/** Toucher, puis attente du résultat ; sur l'émulateur lent un toucher se perd parfois : on réessaie. */
async function toucherVers(page, sel, libelle, fn, arg = null) {
  for (let essai = 1; essai <= 3; essai++) {
    if (sel.startsWith('text=') || (await page.evaluate((s) => !!document.querySelector(s), sel))) await tapOn(page, sel);
    if (await page.waitForFunction(fn, arg, { timeout: 8000 }).then(() => true, () => false)) return check(true, libelle);
    console.log(`      essai ${essai} : ${libelle} pas encore là`);
  }
  await diag(libelle);
  return check(false, libelle);
}

/** Bouton retour, puis attente de l'état attendu. */
async function retourVers(page, libelle, fn, arg = null) {
  await back();
  if (await until(page, libelle, fn, 8000, arg)) check(true, libelle);
  else await diag(libelle);
}

/** Glisse au doigt une pièce du plateau d'outils jusqu'au point (x, y) du monde. */
async function glisserPiece(page, kind, x, y, essai = 1) {
  const r = await page.evaluate((k) => { const b = document.querySelector(`[data-testid="piece-${k}"]`).getBoundingClientRect(); return { x: b.x + b.width / 2, y: b.y + b.height / 2 }; }, kind);
  // Au doigt, la pièce tenue flotte 1,1 unité au-dessus du doigt (src/game/play.ts, « lift ») :
  // on lâche donc juste en dessous du point visé.
  const cible = await page.evaluate(([tx, ty]) => window.__kevcascade.screenOf(tx, ty), [x, y + 1.1]);
  const a = await screenPoint(page, r.x, r.y);
  const b = await screenPoint(page, cible.x, cible.y);
  console.log(`      glisser ${kind} de ${a.x},${a.y} à ${b.x},${b.y} px`);
  // Pas à pas jusqu'au point exact (un « input swipe » relâche avant la fin de son dernier pas :
  // la pièce tombait un quart de case à côté), puis un temps d'arrêt avant de lever le doigt.
  const pas = Array.from({ length: 12 }, (_, i) => `input motionevent MOVE ${Math.round(a.x + ((b.x - a.x) * (i + 1)) / 12)} ${Math.round(a.y + ((b.y - a.y) * (i + 1)) / 12)}`);
  if (essai === 3) return sh(`input swipe ${a.x} ${a.y} ${b.x} ${b.y} 1200`); // dernier recours
  await sh([`input motionevent DOWN ${a.x} ${a.y}`, ...pas, `input motionevent MOVE ${b.x} ${b.y}`, 'sleep 0.3', `input motionevent UP ${b.x} ${b.y}`].join('; '));
}

// Journal d'Android en continu dans un fichier : il reste lisible même si l'émulateur s'arrête net.
mkdirSync('e2e/out', { recursive: true });
const journal = createWriteStream('e2e/out/logcat-continu.txt');
const logcat = spawn('adb', ['logcat', '-v', 'time'], { stdio: ['ignore', 'pipe', 'ignore'] });
logcat.stdout.pipe(journal);
const finJournal = () => {
  logcat.kill();
  const lignes = readFileSync('e2e/out/logcat-continu.txt', 'utf8').split('\n');
  const utiles = lignes.filter((l) => /chromium|WebView|renderer|lowmem|lmkd|kill|crash|SIGSEGV|OOM|ActivityManager|Capacitor|AndroidRuntime|DEBUG|libc|GL/i.test(l));
  console.log(`      journal continu (${lignes.length} lignes), dernières lignes utiles :\n${utiles.slice(-60).map((l) => '      | ' + l.trim()).join('\n')}`);
};

let error = null;
try {
  const t0 = Date.now();
  const page = await launch(APK);
  await until(page, 'le jeu démarre', () => !!window.__kevcascade && !!document.querySelector('[data-testid="play"]'), 120000);
  check(true, `appli ouverte et écran titre affiché en ${((Date.now() - t0) / 1000).toFixed(1)} s`);
  // Charge les polices depuis les fichiers de l'appli (elles ne sont lues qu'à leur premier usage).
  await page.evaluate(() => Promise.all(['800 20px Fraunces', '800 20px Nunito'].map((f) => document.fonts.load(f))).then(() => document.fonts.ready)).catch(() => {});
  check(
    await page.evaluate(() => ['Fraunces', 'Nunito'].every((n) => [...document.fonts].some((f) => f.family.replace(/"/g, '') === n && f.status === 'loaded'))),
    'polices embarquées chargées (hors ligne)',
  );
  check(await page.evaluate(() => window.Capacitor?.isNativePlatform() && document.documentElement.classList.contains('natif')), 'pont natif Capacitor actif');
  check((await sh('logcat -d -s Capacitor/Console:*')).includes(`KEVCASCADE natif prêt v${VERSION}`), `plugin App branché (journal : « natif prêt v${VERSION} »)`);
  check(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1), 'portrait : aucun débordement horizontal');
  await until(page, 'illustrations chargées', () => window.__kevcascade.assetsReady(), 30000);
  await shot('1-titre');

  // Réglages au doigt ; le retour les referme (on reste au titre).
  await toucherVers(page, 'text=Réglages', 'réglages au toucher', () => !!document.querySelector('.modal[aria-label="Réglages"]'));
  await retourVers(page, 'retour sur les réglages : ils se ferment (on reste au titre)', ecran, 'title');

  // Carte des dioramas ; le retour ramène au titre.
  await toucherVers(page, T('open-map'), 'carte des dioramas au toucher', ecran, 'map');
  await shot('2-carte');
  await retourVers(page, 'retour sur la carte : titre', ecran, 'title');
  await toucherVers(page, T('open-map'), 'de nouveau sur la carte', ecran, 'map');

  // Niveau 1-1 : la planche glissée au doigt, tournée avec le bouton, puis « Lancer ».
  await toucherVers(page, T('level-1-1'), 'niveau 1-1 ouvert au toucher', enNiveau, '1-1');
  await sleep(1500);
  const sol = await page.evaluate(() => window.__kevcascade.solution('1-1'));
  const p = sol[0];
  for (let essai = 1; essai <= 3 && (await niveau(page)).placements.length === 0; essai++) {
    await glisserPiece(page, p.kind, p.x, p.y, essai);
    await sleep(1500);
  }
  const pose = (await niveau(page)).placements[0];
  if (!check(!!pose && Math.abs(pose.x - p.x) < 1e-6 && Math.abs(pose.y - p.y) < 1e-6, `planche posée au doigt (${JSON.stringify(pose)})`)) await diag('pose');
  const dir = p.angle <= 180 ? 'rot-right' : 'rot-left';
  for (let i = 0; i < 26 && (await niveau(page)).placements[0]?.angle !== p.angle; i++) {
    const avant = (await niveau(page)).placements[0]?.angle;
    await tapOn(page, T(dir));
    await page.waitForFunction((a) => window.__kevcascade.current().placements[0]?.angle !== a, avant, { timeout: 4000 }).catch(() => {});
  }
  check((await niveau(page)).placements[0]?.angle === p.angle, `planche tournée au doigt (${p.angle}°)`);
  await shot('3-niveau');

  const fps = await measureFps(page);
  check(fps >= MIN_FPS, `cadence dans l'atelier : ${fps.toFixed(0)} images/s (minimum ${MIN_FPS} sur l'émulateur)`);

  // Arrière-plan (bouton accueil) : le brouillon est gardé et la boucle repart au retour.
  await homeAndBack();
  await sleep(1500);
  const brouillon = await page.evaluate(() => (window.__kevcascade.save().drafts['1-1'] || []).length);
  const actif = await page.evaluate(() => !window.__kevcascade.paused());
  if (!check(brouillon === 1 && actif, `après un passage en arrière-plan : brouillon gardé (${brouillon} pièce) et partie relancée (${actif})`)) await diag('après accueil');

  // Paysage (téléphone tenu à l'horizontale) : la planche reste au même endroit du monde, plateau d'outils entier.
  await rotate(page, 1);
  const land = await page.evaluate(() => {
    const inside = (el) => { const b = el?.getBoundingClientRect(); return !!b && b.width > 0 && b.left >= -1 && b.right <= innerWidth + 1 && b.top >= -1 && b.bottom <= innerHeight + 1; };
    return { w: innerWidth, h: innerHeight, landscape: innerWidth > innerHeight, overflow: document.documentElement.scrollWidth > innerWidth + 1, lancer: inside(document.querySelector('[data-testid="launch"]')) };
  });
  check(land.landscape && !land.overflow && land.lancer, `paysage : bouton Lancer à l'écran, sans débordement (${JSON.stringify(land)})`);
  await shot('4-paysage');
  await rotate(page, 0);
  await sleep(1500);

  // « Lancer » : la réaction en chaîne rallume la lanterne, trois étoiles.
  await toucherVers(page, T('launch'), 'réaction lancée au doigt', () => window.__kevcascade.current()?.mode !== 'edit');
  if (!(await until(page, 'niveau réussi', () => !!document.querySelector('[data-testid="result"]'), 90000))) await diag('résultat');
  await sleep(2500);
  const etoiles = await page.evaluate(() => document.querySelectorAll('[data-testid="result"] svg.on').length);
  check(etoiles === 3, `niveau 1-1 réussi au doigt : ${etoiles} étoiles sur 3`);
  await shot('5-reussi');

  // Retour sur le niveau réussi : la carte ; retour : le titre ; retour : l'appli se ferme.
  await retourVers(page, 'retour sur le niveau : carte des dioramas', ecran, 'map');
  check(await page.evaluate(() => (window.__kevcascade.save().levels['1-1']?.stars ?? 0) === 3), 'progression enregistrée : 1-1 à trois étoiles');
  await retourVers(page, 'retour sur la carte : titre', ecran, 'title');
  await sleep(800);
  await back();
  await sleep(2500);
  if (!check(!(await inForeground()), "retour depuis le titre : l'appli se ferme")) await diag('retour au titre');
  logcat.kill();
} catch (err) {
  error = err;
  finJournal();
}
await finish(error);
