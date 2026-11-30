/**
 * Écrit les niveaux du jeu web en Kotlin (core/.../domain/levels/*.kt), un fichier par monde.
 * Les valeurs sont celles que le web calcule (rampes, rangées de dominos) : le test de conformité
 * `LevelsConformanceTest` vérifie qu'elles égalent natif/spec/niveaux.json.
 *
 *   npm run natif:niveaux
 */
import { writeFileSync } from 'node:fs';
import { LEVELS, WORLDS } from '../../src/core/levels';
import type { EntityDef, LevelDef, Placement, WorldId } from '../../src/core/types';

const dir = new URL('../core/src/commonMain/kotlin/dev/kevin/kevcascade/domain/levels/', import.meta.url);

const num = (v: number): string => {
  const s = String(v);
  return /[.eE]/.test(s) ? s : `${s}.0`;
};
const str = (s: string): string => `"${s.replace(/\\/g, '\\\\').replace(/"/g, '\\"').replace(/\$/g, '\\$')}"`;

function args(pairs: [string, string | undefined][]): string {
  return pairs.filter(([, v]) => v !== undefined).map(([k, v]) => `${k} = ${v}`).join(', ');
}

const opt = (v: number | undefined): string | undefined => (v === undefined ? undefined : num(v));
const optS = (v: string | undefined): string | undefined => (v === undefined ? undefined : str(v));

function entity(e: EntityDef): string {
  const id = optS(e.id);
  switch (e.type) {
    case 'wall':
      return `Wall(${args([['x', num(e.x)], ['y', num(e.y)], ['w', num(e.w)], ['h', num(e.h)], ['angle', opt(e.angle)], ['id', id]])})`;
    case 'ball':
      return `Ball(${args([['x', num(e.x)], ['y', num(e.y)], ['heldBy', optS(e.heldBy)], ['main', e.main ? 'true' : undefined], ['id', id]])})`;
    case 'domino':
      return `Domino(${args([['x', num(e.x)], ['y', num(e.y)], ['angle', opt(e.angle)], ['id', id]])})`;
    case 'crate':
      return `Crate(${args([['x', num(e.x)], ['y', num(e.y)], ['size', opt(e.size)], ['id', id]])})`;
    case 'weight':
      return `Weight(${args([['x', num(e.x)], ['y', num(e.y)], ['heldBy', optS(e.heldBy)], ['id', id]])})`;
    case 'seesaw':
      return `Seesaw(${args([['x', num(e.x)], ['y', num(e.y)], ['length', num(e.length)], ['angle', opt(e.angle)], ['id', id]])})`;
    case 'spring':
      return `Spring(${args([['x', num(e.x)], ['y', num(e.y)], ['angle', opt(e.angle)], ['id', id]])})`;
    case 'fan':
      return `Fan(${args([['x', num(e.x)], ['y', num(e.y)], ['angle', opt(e.angle)], ['heldBy', optS(e.heldBy)], ['id', id]])})`;
    case 'button':
      return `Button(${args([['id', str(e.id)], ['x', num(e.x)], ['y', num(e.y)], ['angle', opt(e.angle)]])})`;
    case 'gate':
      return `Gate(${args([['x', num(e.x)], ['y', num(e.y)], ['w', num(e.w)], ['h', num(e.h)], ['heldBy', str(e.heldBy)], ['id', id]])})`;
    case 'firecracker':
      return `Firecracker(${args([['id', str(e.id)], ['x', num(e.x)], ['y', num(e.y)], ['heldBy', optS(e.heldBy)]])})`;
    case 'goal':
      return `Goal(${args([['x', num(e.x)], ['y', num(e.y)], ['id', id]])})`;
    case 'spark':
      return `Spark(${args([['x', num(e.x)], ['y', num(e.y)], ['id', id]])})`;
  }
}

const kind = (k: string): string => `PieceKind.${k.toUpperCase()}`;
const put = (p: Placement): string => `Placement(${kind(p.kind)}, ${num(p.x)}, ${num(p.y)}, ${num(p.angle)})`;

function level(l: LevelDef): string {
  const inv = Object.entries(l.inventory).map(([k, n]) => `${kind(k)} to ${n}`).join(', ');
  return [
    '            LevelDef(',
    `                id = ${str(l.id)},`,
    `                world = WorldId.${l.world.toUpperCase()},`,
    `                name = ${str(l.name)},`,
    `                hint = ${l.hint === undefined ? 'null' : str(l.hint)},`,
    '                entities =',
    '                    listOf(',
    ...l.entities.map((e) => `                        ${entity(e)},`),
    '                    ),',
    `                zones = listOf(${l.zones.map((z) => `Zone(${num(z.x)}, ${num(z.y)}, ${num(z.w)}, ${num(z.h)})`).join(', ')}),`,
    `                inventory = mapOf(${inv}),`,
    `                solution = listOf(${l.solution.map(put).join(', ')}),`,
    '            ),',
  ].join('\n');
}

const OBJ: Record<WorldId, string> = { etabli: 'EtabliLevels', jardin: 'JardinLevels', toits: 'ToitsLevels' };

for (const w of WORLDS) {
  const levels = LEVELS.filter((l) => l.world === w.id);
  const src = [
    '// Fichier généré par natif/outils/niveaux-kotlin.ts depuis le jeu web : ne pas modifier à la main.',
    'package dev.kevin.kevcascade.domain.levels',
    '',
    ...[...new Set(levels.flatMap((l) => l.entities.map((e) => e.type)))]
      .map((t) => t[0]!.toUpperCase() + t.slice(1))
      .sort()
      .map((t) => `import dev.kevin.kevcascade.domain.model.EntityDef.${t}`),
    'import dev.kevin.kevcascade.domain.model.LevelDef',
    'import dev.kevin.kevcascade.domain.model.PieceKind',
    'import dev.kevin.kevcascade.domain.model.Placement',
    'import dev.kevin.kevcascade.domain.model.WorldId',
    'import dev.kevin.kevcascade.domain.model.Zone',
    '',
    `/** ${w.name} : ${w.subtitle}. */`,
    '@Suppress("LargeClass", "LongMethod", "MagicNumber")',
    `internal object ${OBJ[w.id]} {`,
    '    val levels: List<LevelDef> =',
    '        listOf(',
    ...levels.map(level),
    '        )',
    '}',
    '',
  ].join('\n');
  writeFileSync(new URL(`${OBJ[w.id]}.kt`, dir), src);
  process.stdout.write(`${OBJ[w.id]}.kt\n`);
}
