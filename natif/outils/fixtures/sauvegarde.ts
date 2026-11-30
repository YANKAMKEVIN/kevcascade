/**
 * Format de sauvegarde (v2, enveloppe { payload, sum } FNV-1a, migration v1, nettoyage) et
 * comportement du magasin (copie de secours, reprise, stockage plein). La version native relit
 * les sauvegardes web telles quelles et écrit exactement les mêmes chaînes.
 */
import { LEVELS } from '../../../src/core/levels';
import { BACKUP_KEY, SAVE_KEY, SaveStore, checksum, defaultSave, normalize, parse, serialize, type KeyValueStore } from '../../../src/core/save/save';

class Memoire implements KeyValueStore {
  constructor(public data: Record<string, string> = {}, public plein = false, public lecturesCassees = false) {}
  getItem(k: string): string | null {
    if (this.lecturesCassees) throw new Error('lecture');
    return this.data[k] ?? null;
  }
  setItem(k: string, v: string): void {
    if (this.plein && (k === SAVE_KEY ? Object.keys(this.data).includes(BACKUP_KEY) : true)) throw new Error('plein');
    this.data[k] = v;
  }
  removeItem(k: string): void {
    delete this.data[k];
  }
}

export function sauvegardeFixture() {
  const sol = LEVELS[0]!.solution;
  const pleine = defaultSave();
  pleine.levels['1-1'] = { solved: true, stars: 3, sparks: 2, pieces: 1 };
  pleine.levels['1-2'] = { solved: true, stars: 1, sparks: 0, pieces: 2 };
  pleine.drafts['1-1'] = [...sol];
  pleine.settings = { sfx: false, music: true, haptics: false };
  pleine.stats = { launches: 42, wins: 7 };
  const entrees: unknown[] = [
    null, 'texte', 42, [], {}, { version: 2 }, { version: 3, levels: {} }, { version: 0 },
    { v: 1, done: ['1-1', '1-2', 'zz', 5], stars: { '1-1': 2 }, sound: false },
    { v: 1, done: 'rien' },
    {
      version: 2,
      levels: { '1-1': { solved: true, stars: 7, sparks: -3, pieces: 2.6 }, 'x-9': { solved: true }, '1-2': 'non', '1-3': { solved: 'oui', stars: '2' } },
      drafts: { '1-1': sol, '1-2': [{ kind: 'plank', x: 0, y: 0, angle: 0 }], 'x-1': sol, '1-3': 'rien', '1-4': [{ kind: 'canon', x: 1, y: 1, angle: 0 }], '1-5': [{ kind: 'plank', x: 'a', y: 1, angle: 0 }] },
      settings: { sfx: 0, music: false, haptics: null },
      stats: { launches: 1e12, wins: -4 },
    },
    { version: 2, levels: [], drafts: [], settings: [], stats: 'x' },
    { version: 2, stats: { launches: 3.5, wins: Number.MAX_VALUE } },
    pleine,
  ];
  const normalises = entrees.map((input) => ({ input, output: normalize(input), text: serialize(normalize(input)) }));
  const textes: (string | null)[] = [
    null, '', 'pas du json', '{"payload":"{}","sum":"00000000"}', serialize(pleine), serialize(defaultSave()),
    JSON.stringify({ v: 1, done: ['1-1'], stars: { '1-1': 3 }, sound: true }), JSON.stringify({ version: 2, levels: { '1-1': { solved: true, stars: 2, sparks: 1, pieces: 1 } } }),
    JSON.stringify({ payload: 5, sum: 'a' }), JSON.stringify({ payload: '{"version":2}', sum: checksum('{"version":2}') }), '[1,2]', '"chaine"',
    JSON.stringify({ payload: 'pas json', sum: checksum('pas json') }),
  ];
  const lectures = textes.map((text) => ({ text, result: parse(text) }));
  const sommes = ['', 'a', 'Mécanimo', '{"version":2}', serialize(pleine), 'éèà — ✓ 漢字 😀'].map((t) => ({ text: t, sum: checksum(t) }));

  // Scénarios du magasin : état initial du stockage, opérations, état final et indicateurs.
  const scenarios = [];
  const ops = (store: SaveStore): void => {
    store.update((d) => {
      d.stats.launches += 1;
      d.levels['1-1'] = { solved: true, stars: 2, sparks: 1, pieces: 1 };
    });
    store.update((d) => {
      d.drafts['1-2'] = [...LEVELS[1]!.solution];
      d.settings.music = false;
    });
  };
  const departs: [string, Memoire | null][] = [
    ['vide', new Memoire()],
    ['sain', new Memoire({ [SAVE_KEY]: serialize(pleine) })],
    ['abime-avec-secours', new Memoire({ [SAVE_KEY]: '{"payload":"x","sum":"1"}', [BACKUP_KEY]: serialize(pleine) })],
    ['abime-sans-secours', new Memoire({ [SAVE_KEY]: 'cassé' })],
    ['ancien-v1', new Memoire({ [SAVE_KEY]: JSON.stringify({ v: 1, done: ['1-1', '1-2'], stars: { '1-2': 3 }, sound: false }) })],
    ['plein', new Memoire({ [SAVE_KEY]: serialize(pleine), [BACKUP_KEY]: serialize(defaultSave()) }, true)],
    ['lectures-cassees', new Memoire({}, false, true)],
    ['sans-stockage', null],
  ];
  for (const [nom, kv] of departs) {
    const avant = kv ? { ...kv.data } : null;
    const store = new SaveStore(kv);
    const statuts: boolean[] = [];
    store.onWriteStatus = (ok) => statuts.push(ok);
    const initial = JSON.parse(JSON.stringify(store.get()));
    const recovered = store.recovered;
    ops(store);
    const apres = store.get();
    const ecritureOk = store.lastWriteOk;
    store.reset();
    scenarios.push({
      nom, avant, plein: kv?.plein ?? false, lecturesCassees: kv?.lecturesCassees ?? false,
      initial, recovered, apres, ecritureOk, statuts, final: kv ? kv.data : null, apresReset: store.get(),
    });
  }
  return { cles: { save: SAVE_KEY, backup: BACKUP_KEY }, defaut: defaultSave(), normalises, lectures, sommes, scenarios };
}
