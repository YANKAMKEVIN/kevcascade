import { describe, expect, it } from 'vitest';
import { BACKUP_KEY, SAVE_KEY, SAVE_VERSION, SaveStore, checksum, defaultSave, normalize, parse, serialize, type KeyValueStore } from '../src/core/save/save';

class Mem implements KeyValueStore {
  m = new Map<string, string>();
  getItem(k: string) { return this.m.get(k) ?? null; }
  setItem(k: string, v: string) { this.m.set(k, v); }
  removeItem(k: string) { this.m.delete(k); }
}

describe('sauvegarde', () => {
  it('part d’une sauvegarde vide et versionnée', () => {
    const s = new SaveStore(new Mem());
    expect(s.get().version).toBe(SAVE_VERSION);
    expect(s.get().levels).toEqual({});
    expect(s.recovered).toBe(false);
  });
  it('fait un aller-retour complet', () => {
    const kv = new Mem();
    const s = new SaveStore(kv);
    s.update((d) => {
      d.levels['1-1'] = { solved: true, stars: 3, sparks: 2, pieces: 1 };
      d.drafts['1-1'] = [{ kind: 'plank', x: 5.5, y: 7, angle: 345 }];
      d.settings.music = false;
    });
    const again = new SaveStore(kv);
    expect(again.get().levels['1-1']).toEqual({ solved: true, stars: 3, sparks: 2, pieces: 1 });
    expect(again.get().drafts['1-1']).toHaveLength(1);
    expect(again.get().settings.music).toBe(false);
  });
  it('détecte une altération et repart de la copie de secours', () => {
    const kv = new Mem();
    const s = new SaveStore(kv);
    s.update((d) => { d.levels['1-1'] = { solved: true, stars: 1, sparks: 0, pieces: 1 }; });
    s.update((d) => { d.levels['1-2'] = { solved: true, stars: 2, sparks: 1, pieces: 2 }; });
    const env = JSON.parse(kv.getItem(SAVE_KEY)!);
    env.payload = env.payload.replace('"stars":2', '"stars":3');
    kv.setItem(SAVE_KEY, JSON.stringify(env));
    const r = new SaveStore(kv);
    expect(r.recovered).toBe(true);
    expect(r.get().levels['1-1']?.solved).toBe(true);
    expect(r.get().levels['1-2']).toBeUndefined();
  });
  it('survit à du JSON illisible', () => {
    const kv = new Mem();
    kv.setItem(SAVE_KEY, '{oups');
    const s = new SaveStore(kv);
    expect(s.get()).toEqual(defaultSave());
    expect(s.recovered).toBe(true);
    expect(parse('null')).toBeNull();
    expect(parse('"texte"')).toBeNull();
    expect(parse(null)).toBeNull();
  });
  it('migre la version 1 du prototype', () => {
    const kv = new Mem();
    kv.setItem(SAVE_KEY, JSON.stringify({ v: 1, done: ['1-1', '1-2', 'inconnu'], stars: { '1-1': 2 }, sound: false }));
    const s = new SaveStore(kv);
    expect(s.get().levels['1-1']).toMatchObject({ solved: true, stars: 2 });
    expect(s.get().levels['1-2']).toMatchObject({ solved: true, stars: 1 });
    expect(s.get().levels['inconnu']).toBeUndefined();
    expect(s.get().settings).toEqual({ sfx: false, music: false, haptics: true });
  });
  it('ignore une version future inconnue', () => {
    expect(normalize({ version: 99, levels: { '1-1': { solved: true } } })).toEqual(defaultSave());
    expect(normalize({ version: 0 })).toEqual(defaultSave());
  });
  it('nettoie les valeurs absurdes', () => {
    const d = normalize({
      version: 2,
      levels: { '1-1': { solved: 'oui', stars: 42, sparks: -3, pieces: 2.6 }, '9-9': { solved: true }, '1-2': 'x' },
      drafts: { '1-1': [{ kind: 'plank', x: 5.5, y: 7, angle: 345 }], '1-2': [{ kind: 'canon', x: 1, y: 1, angle: 0 }], '1-3': [{ kind: 'plank', x: 0, y: 0, angle: 0 }], '1-4': 'x' },
      settings: { sfx: 'non', music: false },
      stats: { launches: -5, wins: 'beaucoup' },
    });
    expect(d.levels['1-1']).toEqual({ solved: false, stars: 3, sparks: 0, pieces: 3 });
    expect(Object.keys(d.levels)).toEqual(['1-1']);
    expect(Object.keys(d.drafts)).toEqual(['1-1']);
    expect(d.settings).toEqual({ sfx: true, music: false, haptics: true });
    expect(d.stats).toEqual({ launches: 0, wins: 0 });
  });
  it('fonctionne sans stockage (navigation privée)', () => {
    const s = new SaveStore(null);
    s.update((d) => { d.stats.wins = 3; });
    expect(s.get().stats.wins).toBe(3);
  });
  it('ne plante pas si le stockage lève des erreurs', () => {
    const bad: KeyValueStore = { getItem: () => { throw new Error('x'); }, setItem: () => { throw new Error('plein'); }, removeItem: () => undefined };
    const s = new SaveStore(bad);
    expect(() => s.update((d) => { d.stats.launches = 1; })).not.toThrow();
    expect(s.get().stats.launches).toBe(1);
  });
  it('garde une copie de secours de la sauvegarde précédente', () => {
    const kv = new Mem();
    const s = new SaveStore(kv);
    s.update((d) => { d.stats.wins = 1; });
    s.update((d) => { d.stats.wins = 2; });
    expect(parse(kv.getItem(BACKUP_KEY))?.stats.wins).toBe(1);
    s.reset();
    expect(new SaveStore(kv).get().stats.wins).toBe(0);
  });
  it('somme de contrôle stable et sensible', () => {
    expect(checksum('abc')).toBe(checksum('abc'));
    expect(checksum('abc')).not.toBe(checksum('abd'));
    expect(checksum('')).toHaveLength(8);
    expect(parse(serialize(defaultSave()))).toEqual(defaultSave());
  });
  it('réécrit une sauvegarde v1 au format courant dès la première écriture', () => {
    const kv = new Mem();
    kv.setItem(SAVE_KEY, JSON.stringify({ v: 1, done: ['1-1'], stars: { '1-1': 3 }, sound: true }));
    const s = new SaveStore(kv);
    s.update((d) => { d.stats.launches = 1; });
    const env = JSON.parse(kv.getItem(SAVE_KEY)!);
    expect(env.sum).toBe(checksum(env.payload));
    expect(JSON.parse(env.payload)).toMatchObject({ version: SAVE_VERSION, levels: { '1-1': { solved: true, stars: 3 } } });
  });
  it('migre aussi une v1 enveloppée avec somme de contrôle', () => {
    const payload = JSON.stringify({ v: 1, done: ['1-1'], stars: {}, sound: false });
    const d = parse(JSON.stringify({ payload, sum: checksum(payload) }));
    expect(d?.version).toBe(SAVE_VERSION);
    expect(d?.levels['1-1']?.solved).toBe(true);
    expect(d?.settings.music).toBe(false);
  });
});
