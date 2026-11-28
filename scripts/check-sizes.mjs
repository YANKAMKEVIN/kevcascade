#!/usr/bin/env node
/**
 * Garde-fou de taille : aucun fichier source ne dépasse MAX lignes (lignes brutes, commentaires compris).
 * Évite le retour des « fichiers-dieu ». Usage : node scripts/check-sizes.mjs [max]
 */
import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join, relative } from 'node:path';

const MAX = Number(process.argv[2] ?? 400);
const ROOTS = ['src', 'e2e', 'scripts'];
const EXT = /\.(ts|mjs|js|css)$/;

function* walk(dir) {
  for (const name of readdirSync(dir)) {
    const p = join(dir, name);
    if (statSync(p).isDirectory()) yield* walk(p);
    else if (EXT.test(name)) yield p;
  }
}

const rows = [];
for (const root of ROOTS) for (const f of walk(root)) rows.push([relative('.', f), readFileSync(f, 'utf8').split('\n').length]);
rows.sort((a, b) => b[1] - a[1]);
const over = rows.filter(([, n]) => n > MAX);
const [top] = rows;
console.log(`${rows.length} fichiers vérifiés, le plus gros : ${top?.[0]} (${top?.[1]} lignes), limite ${MAX}.`);
for (const [f, n] of over) console.error(`  trop long : ${f} (${n} > ${MAX})`);
process.exit(over.length ? 1 : 0);
