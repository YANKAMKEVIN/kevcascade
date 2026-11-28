import { describe, expect, it } from 'vitest';
import { BACKUP_KEY, SAVE_KEY, SaveStore, parse, serialize, defaultSave, type KeyValueStore } from '../src/core/save/save';
import { pickStorage } from '../src/core/save/storage';

/** Stockage en mémoire avec un quota en caractères, comme localStorage (QuotaExceededError). */
class Quota implements KeyValueStore {
  m = new Map<string, string>();
  writes = 0;
  constructor(public limit = Infinity) {}
  private size(): number {
    let n = 0;
    for (const [k, v] of this.m) n += k.length + v.length;
    return n;
  }
  getItem(k: string) { return this.m.get(k) ?? null; }
  setItem(k: string, v: string) {
    const old = this.m.get(k);
    const next = this.size() - (old === undefined ? 0 : k.length + old.length) + k.length + v.length;
    if (next > this.limit) throw new DOMException('plein', 'QuotaExceededError');
    this.m.set(k, v);
    this.writes++;
  }
  removeItem(k: string) { this.m.delete(k); }
}

describe('choix du stockage', () => {
  it('garde un stockage qui fonctionne', () => {
    const kv = new Quota();
    expect(pickStorage(() => kv)).toBe(kv);
    expect(kv.m.size).toBe(0);
  });
  it('renvoie null si le stockage est absent ou interdit', () => {
    expect(pickStorage(() => undefined)).toBeNull();
    expect(pickStorage(() => { throw new Error('SecurityError'); })).toBeNull();
    const bad: KeyValueStore = { getItem: () => { throw new Error('interdit'); }, setItem: () => undefined, removeItem: () => undefined };
    expect(pickStorage(() => bad)).toBeNull();
  });
  it('garde un stockage PLEIN : la progression existante reste lisible', () => {
    const kv = new Quota();
    const s = new SaveStore(kv);
    s.update((d) => { d.levels['1-1'] = { solved: true, stars: 3, sparks: 2, pieces: 1 }; });
    kv.limit = 0; // plus aucune écriture possible
    const picked = pickStorage(() => kv);
    expect(picked).toBe(kv);
    expect(new SaveStore(picked).get().levels['1-1']?.stars).toBe(3);
  });
});

describe('sauvegarde et stockage plein', () => {
  it('sacrifie la copie de secours pour écrire la sauvegarde principale', () => {
    const kv = new Quota();
    const s = new SaveStore(kv);
    s.update((d) => { d.stats.wins = 1; });
    s.update((d) => { d.stats.wins = 2; });
    expect(kv.getItem(BACKUP_KEY)).not.toBeNull();
    // Juste assez de place pour une seule sauvegarde (et un peu de marge).
    kv.limit = SAVE_KEY.length + serialize(s.get()).length + 40;
    kv.m.set(BACKUP_KEY, kv.getItem(BACKUP_KEY)!);
    s.update((d) => { d.stats.wins = 3; });
    expect(s.lastWriteOk).toBe(true);
    expect(parse(kv.getItem(SAVE_KEY))?.stats.wins).toBe(3);
    expect(new SaveStore(kv).get().stats.wins).toBe(3);
  });
  it('continue en mémoire si rien ne peut être écrit, sans abîmer l’ancienne sauvegarde', () => {
    const kv = new Quota();
    const s = new SaveStore(kv);
    s.update((d) => { d.stats.wins = 5; });
    kv.limit = 0;
    s.update((d) => { d.stats.wins = 6; });
    expect(s.lastWriteOk).toBe(false);
    expect(s.get().stats.wins).toBe(6);
    expect(new SaveStore(kv).get().stats.wins).toBe(5);
  });
  it('signale l’absence de stockage', () => {
    const s = new SaveStore(null);
    s.update((d) => { d.stats.wins = 1; });
    expect(s.lastWriteOk).toBe(false);
  });
  it('une sauvegarde tronquée (écriture interrompue) bascule sur la copie de secours', () => {
    const kv = new Quota();
    const s = new SaveStore(kv);
    s.update((d) => { d.stats.wins = 1; });
    s.update((d) => { d.stats.wins = 2; });
    const full = kv.getItem(SAVE_KEY)!;
    kv.m.set(SAVE_KEY, full.slice(0, Math.floor(full.length / 2)));
    const r = new SaveStore(kv);
    expect(r.recovered).toBe(true);
    expect(r.get().stats.wins).toBe(1);
  });
  it('une sauvegarde valide mais d’un type inattendu repart proprement', () => {
    for (const bad of ['[]', '42', 'true', '{"payload":42,"sum":"x"}', JSON.stringify({ payload: '[1,2]', sum: '0' })]) {
      const kv = new Quota();
      kv.m.set(SAVE_KEY, bad);
      expect(new SaveStore(kv).get()).toEqual(defaultSave());
    }
  });
});

describe('prévenir le joueur quand la sauvegarde échoue', () => {
  it('signale le passage en échec puis le retour à la normale, une seule fois chacun', () => {
    const kv = new Quota();
    const s = new SaveStore(kv);
    const seen: boolean[] = [];
    s.onWriteStatus = (ok) => seen.push(ok);
    s.update((d) => { d.stats.wins = 1; });
    expect(seen).toEqual([]); // tout va bien : aucun message
    kv.limit = 0;
    s.update((d) => { d.stats.wins = 2; });
    s.update((d) => { d.stats.wins = 3; });
    expect(seen).toEqual([false]); // pas de répétition à chaque écriture ratée
    kv.limit = Infinity;
    s.update((d) => { d.stats.wins = 4; });
    expect(seen).toEqual([false, true]);
    expect(parse(kv.getItem(SAVE_KEY))?.stats.wins).toBe(4);
  });
  it('sans stockage du tout, la première écriture prévient', () => {
    const s = new SaveStore(null);
    const seen: boolean[] = [];
    s.onWriteStatus = (ok) => seen.push(ok);
    s.update((d) => { d.stats.wins = 1; });
    s.reset();
    expect(seen).toEqual([false]);
  });
  it('un stockage plein rattrapé en sacrifiant la copie de secours ne déclenche pas d’alerte', () => {
    const kv = new Quota();
    const s = new SaveStore(kv);
    s.update((d) => { d.stats.wins = 1; });
    s.update((d) => { d.stats.wins = 2; });
    kv.limit = SAVE_KEY.length + serialize(s.get()).length + 40;
    const seen: boolean[] = [];
    s.onWriteStatus = (ok) => seen.push(ok);
    s.update((d) => { d.stats.wins = 3; });
    expect(seen).toEqual([]);
    expect(s.lastWriteOk).toBe(true);
  });
});
