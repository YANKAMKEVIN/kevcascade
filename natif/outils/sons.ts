/**
 * Banque de sons des versions natives, rendue hors ligne depuis le synthé du jeu web (src/audio/sfx.ts) :
 * mêmes oscillateurs, mêmes bruits filtrés, même boîte à musique dans la gamme de chaque monde.
 * Les applis natives jouent ces fichiers avec les lecteurs du système (SoundPool, AVAudioEngine) :
 * aucune synthèse pendant la partie, donc aucun coût processeur.
 *
 *   npm run natif:sons      # régénère natif/composeApp/src/commonMain/composeResources/files/sons/*.wav (déterministe)
 *
 * Les sons qui dépendent de la note de base du monde (lancer, dominos, étincelles, lanterne...) existent
 * en une variante par monde ; les noms sont lus par `SoundBank` côté Kotlin (vérifié par un test).
 */
import { mkdirSync, readdirSync, rmSync, writeFileSync } from 'node:fs';
import { OfflineAudioContext } from 'node-web-audio-api';
import { Sfx } from '../../src/audio/sfx';
import type { SimEvent } from '../../src/core/sim/actors';
import { mulberry32 } from './fixtures/commun';

const RATE = 22050;
const OUT = new URL('../composeApp/src/commonMain/composeResources/files/sons/', import.meta.url);

/** Note de base de la musique de chaque monde (comme `MUSIC_ROOT` de src/game/app.ts). */
export const WORLD_ROOTS: Record<string, number> = { etabli: 220, jardin: 196, toits: 174.61 };
/** Variantes de domino (le n-ième domino tombé monte la gamme ; au-delà, la dernière note). */
export const DOMINO_VARIANTS = 10;
/** Variantes d'étincelle (nombre déjà ramassé, de 1 à 3). */
export const SPARK_VARIANTS = 3;

interface Internals {
  ac: unknown;
  master: unknown;
  musicGain: unknown;
  noise: unknown;
  tone(freq: number, dur: number, opts?: { type?: string; vol?: number; slide?: number; delay?: number; out?: unknown }): void;
}

/** Monte le graphe du jeu web (volume général, compresseur, bus de musique) sur un contexte hors ligne. */
function rig(seconds: number, root: number): { sfx: Sfx; i: Internals; ctx: OfflineAudioContext } {
  const ctx = new OfflineAudioContext(1, Math.ceil(seconds * RATE), RATE);
  const sfx = new Sfx();
  sfx.musicRoot = root;
  const i = sfx as unknown as Internals;
  const master = ctx.createGain();
  master.gain.value = 0.7;
  const comp = ctx.createDynamicsCompressor();
  master.connect(comp).connect(ctx.destination);
  const musicGain = ctx.createGain();
  musicGain.gain.value = 0.16;
  musicGain.connect(master);
  const len = RATE * 0.5;
  const noise = ctx.createBuffer(1, len, RATE);
  const d = noise.getChannelData(0);
  const r = mulberry32(42);
  for (let k = 0; k < len; k++) d[k] = r() * 2 - 1;
  // lastImpact : le premier choc ne doit pas être pris pour un doublon (horloge à 0).
  Object.assign(i, { ac: ctx, master, musicGain, noise, lastImpact: -1 });
  return { sfx, i, ctx };
}

function wav(samples: Float32Array): Buffer {
  const buf = Buffer.alloc(44 + samples.length * 2);
  buf.write('RIFF', 0);
  buf.writeUInt32LE(36 + samples.length * 2, 4);
  buf.write('WAVEfmt ', 8);
  buf.writeUInt32LE(16, 16);
  buf.writeUInt16LE(1, 20);
  buf.writeUInt16LE(1, 22);
  buf.writeUInt32LE(RATE, 24);
  buf.writeUInt32LE(RATE * 2, 28);
  buf.writeUInt16LE(2, 32);
  buf.writeUInt16LE(16, 34);
  buf.write('data', 36);
  buf.writeUInt32LE(samples.length * 2, 40);
  samples.forEach((v, k) => buf.writeInt16LE(Math.round(Math.max(-1, Math.min(1, v)) * 32767), 44 + k * 2));
  return buf;
}

/** Retire le silence final (seuil -66 dB) pour des fichiers courts. */
function trim(s: Float32Array): Float32Array {
  let end = s.length;
  while (end > 1 && Math.abs(s[end - 1] ?? 0) < 0.0005) end--;
  return s.slice(0, Math.min(s.length, end + Math.round(RATE * 0.01)));
}

async function render(name: string, seconds: number, root: number, play: (sfx: Sfx) => void): Promise<void> {
  const { sfx, ctx } = rig(seconds, root);
  play(sfx);
  const out = await ctx.startRendering();
  writeFileSync(new URL(`${name}.wav`, OUT), wav(trim(out.getChannelData(0))));
}

const at = { x: 0, y: 0 };

/** Un évènement de simulation, joué seul. */
function event(e: Record<string, unknown>): (sfx: Sfx) => void {
  return (sfx) => sfx.play([{ ...at, ...e } as unknown as SimEvent]);
}

/**
 * Boîte à musique : la phrase de 12 notes revient avec une variation toutes les 4 phrases (48 pas de 420 ms),
 * soit une boucle de 20,16 s. Les résonances qui dépassent la fin sont rabattues au début : bouclage sans couture.
 */
async function music(world: string, root: number): Promise<void> {
  const steps = 48;
  const stepS = 0.42;
  const loopLen = Math.round(steps * stepS * RATE);
  const tail = Math.round(3.6 * RATE);
  const { i, ctx } = rig((loopLen + tail) / RATE, root);
  const pattern = [0, 4, 7, 9, 7, 4, 2, 5, 9, 7, 5, 2];
  const { noteFreq } = await import('../../src/audio/sfx');
  for (let k = 0; k < steps; k++) {
    const step = pattern[k % pattern.length]!;
    const phrase = Math.floor(k / pattern.length) % 4;
    i.tone(noteFreq(root, step + (phrase === 2 ? 2 : 0)), 1.6, { type: 'sine', vol: 0.5, out: i.musicGain, delay: k * stepS });
    if (k % 6 === 0) i.tone(noteFreq(root / 2, phrase), 3.4, { type: 'triangle', vol: 0.35, out: i.musicGain, delay: k * stepS });
  }
  const out = (await ctx.startRendering()).getChannelData(0);
  const loop = out.slice(0, loopLen);
  for (let k = 0; k < tail && loopLen + k < out.length; k++) loop[k % loopLen] = (loop[k % loopLen] ?? 0) + (out[loopLen + k] ?? 0);
  writeFileSync(new URL(`musique_${world}.wav`, OUT), wav(loop));
}

async function main(): Promise<void> {
  mkdirSync(OUT, { recursive: true });
  for (const f of readdirSync(OUT)) if (f.endsWith('.wav')) rmSync(new URL(f, OUT));
  const base = WORLD_ROOTS.etabli!;
  for (const ui of ['tap', 'place', 'rotate', 'remove', 'error'] as const) await render(`ui_${ui}`, 0.4, base, (s) => s.ui(ui));
  // Choc à plein volume (0,5) : l'appli le rejoue moins fort selon la vitesse, comme le web.
  await render('choc_bois', 0.2, base, event({ type: 'impact', speed: 9, kind: 'ball', other: 'wall' }));
  await render('choc_dur', 0.2, base, event({ type: 'impact', speed: 9, kind: 'ball', other: 'domino' }));
  await render('bouton', 0.35, base, event({ type: 'button', id: 'b' }));
  await render('porte', 0.6, base, event({ type: 'gate' }));
  await render('explosion', 1.0, base, event({ type: 'explode' }));
  await render('ressort', 0.5, base, event({ type: 'spring' }));
  await render('perdu', 0.7, base, event({ type: 'lost' }));
  for (const [world, root] of Object.entries(WORLD_ROOTS)) {
    await render(`ui_launch_${world}`, 0.6, root, (s) => s.ui('launch'));
    await render(`liberation_${world}`, 0.6, root, event({ type: 'release' }));
    await render(`lanterne_${world}`, 1.6, root, event({ type: 'goal' }));
    for (let k = 0; k < DOMINO_VARIANTS; k++) await render(`domino_${world}_${k}`, 0.5, root, event({ type: 'domino', index: k }));
    for (let k = 1; k <= SPARK_VARIANTS; k++) await render(`etincelle_${world}_${k}`, 0.8, root, event({ type: 'spark', count: k }));
    await music(world, root);
  }
  process.stdout.write('sons rendus dans composeApp/src/commonMain/composeResources/files/sons\n');
}

void main();
