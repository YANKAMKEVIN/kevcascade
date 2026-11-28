/**
 * Sauvegarde versionnée et robuste.
 * - format enveloppé { payload, sum } avec somme de contrôle (FNV-1a) ;
 * - copie de secours de la dernière sauvegarde saine ;
 * - migrations des anciennes versions ;
 * - nettoyage défensif de toute donnée inattendue (jamais de plantage au chargement).
 */
import { LEVELS } from '../levels';
import { validatePlacements } from '../placement';
import { PIECE_KINDS, type Placement, type PieceKind } from '../types';

export const SAVE_VERSION = 2;
// Clés héritées du nom de travail « Kevcascade » : conservées pour garder les sauvegardes existantes.
export const SAVE_KEY = 'kevcascade.save';
export const BACKUP_KEY = 'kevcascade.save.bak';

export interface LevelRecord {
  solved: boolean;
  stars: number;
  sparks: number;
  /** Nombre de pièces de la meilleure réussite. */
  pieces: number;
}

export interface Settings {
  sfx: boolean;
  music: boolean;
  haptics: boolean;
}

export interface SaveData {
  version: typeof SAVE_VERSION;
  levels: Record<string, LevelRecord>;
  drafts: Record<string, Placement[]>;
  settings: Settings;
  stats: { launches: number; wins: number };
}

export interface KeyValueStore {
  getItem(key: string): string | null;
  setItem(key: string, value: string): void;
  removeItem(key: string): void;
}

export function defaultSave(): SaveData {
  return {
    version: SAVE_VERSION,
    levels: {},
    drafts: {},
    settings: { sfx: true, music: true, haptics: true },
    stats: { launches: 0, wins: 0 },
  };
}

export function checksum(text: string): string {
  let h = 0x811c9dc5;
  for (let i = 0; i < text.length; i++) {
    h ^= text.charCodeAt(i);
    h = Math.imul(h, 0x01000193);
  }
  return (h >>> 0).toString(16).padStart(8, '0');
}

export function serialize(data: SaveData): string {
  const payload = JSON.stringify(data);
  return JSON.stringify({ payload, sum: checksum(payload) });
}

const isObj = (v: unknown): v is Record<string, unknown> => typeof v === 'object' && v !== null && !Array.isArray(v);
const num = (v: unknown, min: number, max: number, dflt: number): number =>
  typeof v === 'number' && Number.isFinite(v) ? Math.min(max, Math.max(min, Math.round(v))) : dflt;
const bool = (v: unknown, dflt: boolean): boolean => (typeof v === 'boolean' ? v : dflt);

/** Version 1 (prototype) : { v: 1, done: string[], stars: Record<string, number>, sound: boolean } */
function migrateV1(raw: Record<string, unknown>): Record<string, unknown> {
  const levels: Record<string, unknown> = {};
  const done = Array.isArray(raw.done) ? raw.done : [];
  const stars = isObj(raw.stars) ? raw.stars : {};
  for (const id of done) {
    if (typeof id === 'string') levels[id] = { solved: true, stars: stars[id] ?? 1, sparks: 0, pieces: 0 };
  }
  const sound = bool(raw.sound, true);
  return { version: 2, levels, drafts: {}, settings: { sfx: sound, music: sound, haptics: true }, stats: { launches: 0, wins: 0 } };
}

const MIGRATIONS: Record<number, (raw: Record<string, unknown>) => Record<string, unknown>> = { 1: migrateV1 };

function sanitizeDraft(levelId: string, v: unknown): Placement[] | null {
  const level = LEVELS.find((l) => l.id === levelId);
  if (!level || !Array.isArray(v)) return null;
  const out: Placement[] = [];
  for (const p of v) {
    if (!isObj(p) || !PIECE_KINDS.includes(p.kind as PieceKind)) return null;
    if (![p.x, p.y, p.angle].every((n) => typeof n === 'number' && Number.isFinite(n))) return null;
    out.push({ kind: p.kind as PieceKind, x: p.x as number, y: p.y as number, angle: p.angle as number });
  }
  return validatePlacements(level, out).ok ? out : null;
}

/** Transforme n'importe quelle donnée en SaveData valide (migrations comprises). */
export function normalize(input: unknown): SaveData {
  if (!isObj(input)) return defaultSave();
  let raw = input;
  let version = typeof raw.version === 'number' ? raw.version : typeof raw.v === 'number' ? raw.v : SAVE_VERSION;
  while (version < SAVE_VERSION) {
    const m = MIGRATIONS[version];
    if (!m) return defaultSave();
    raw = m(raw);
    version++;
  }
  if (version > SAVE_VERSION) return defaultSave();
  const out = defaultSave();
  const ids = new Set(LEVELS.map((l) => l.id));
  if (isObj(raw.levels)) {
    for (const [id, rec] of Object.entries(raw.levels)) {
      if (!ids.has(id) || !isObj(rec)) continue;
      out.levels[id] = {
        solved: bool(rec.solved, false),
        stars: num(rec.stars, 0, 3, 0),
        sparks: num(rec.sparks, 0, 99, 0),
        pieces: num(rec.pieces, 0, 99, 0),
      };
    }
  }
  if (isObj(raw.drafts)) {
    for (const [id, d] of Object.entries(raw.drafts)) {
      const clean = sanitizeDraft(id, d);
      if (clean) out.drafts[id] = clean;
    }
  }
  if (isObj(raw.settings)) {
    out.settings = {
      sfx: bool(raw.settings.sfx, true),
      music: bool(raw.settings.music, true),
      haptics: bool(raw.settings.haptics, true),
    };
  }
  if (isObj(raw.stats)) {
    out.stats = { launches: num(raw.stats.launches, 0, 1e9, 0), wins: num(raw.stats.wins, 0, 1e9, 0) };
  }
  return out;
}

/** Lit une chaîne stockée ; null si illisible ou corrompue. */
export function parse(text: string | null): SaveData | null {
  if (!text) return null;
  try {
    const env: unknown = JSON.parse(text);
    if (isObj(env) && typeof env.payload === 'string' && typeof env.sum === 'string') {
      if (checksum(env.payload) !== env.sum) return null;
      return normalize(JSON.parse(env.payload));
    }
    // Ancien format non enveloppé (v1).
    if (isObj(env) && (typeof env.v === 'number' || typeof env.version === 'number')) return normalize(env);
    return null;
  } catch {
    return null;
  }
}

export class SaveStore {
  private data: SaveData;
  /** Indique si la sauvegarde principale était abîmée au démarrage. */
  readonly recovered: boolean;
  /** La dernière écriture a-t-elle atteint le stockage ? (false : partie gardée en mémoire seulement) */
  lastWriteOk = true;
  /** Appelé quand l'écriture passe d'un état à l'autre (réussie ↔ échouée), pour prévenir le joueur. */
  onWriteStatus: ((ok: boolean) => void) | null = null;

  constructor(private readonly kv: KeyValueStore | null) {
    const main = this.read(SAVE_KEY);
    if (main) {
      this.data = main;
      this.recovered = false;
      return;
    }
    const hadMain = this.raw(SAVE_KEY) !== null;
    this.data = this.read(BACKUP_KEY) ?? defaultSave();
    this.recovered = hadMain;
  }

  get(): Readonly<SaveData> {
    return this.data;
  }

  update(fn: (d: SaveData) => void): void {
    const next = normalize(JSON.parse(JSON.stringify(this.data)));
    fn(next);
    this.data = normalize(next);
    this.persist();
  }

  reset(): void {
    this.data = defaultSave();
    this.persist();
  }

  private raw(key: string): string | null {
    try {
      return this.kv?.getItem(key) ?? null;
    } catch {
      return null;
    }
  }

  private read(key: string): SaveData | null {
    return parse(this.raw(key));
  }

  private persist(): void {
    const before = this.lastWriteOk;
    this.lastWriteOk = this.tryPersist();
    if (this.lastWriteOk !== before) this.onWriteStatus?.(this.lastWriteOk);
  }

  private tryPersist(): boolean {
    if (!this.kv) return false;
    const text = serialize(this.data);
    try {
      const prev = this.kv.getItem(SAVE_KEY);
      if (prev && prev !== text && parse(prev)) this.kv.setItem(BACKUP_KEY, prev);
    } catch {
      // La copie de secours est un bonus : son échec ne doit pas empêcher la sauvegarde principale.
    }
    if (this.write(SAVE_KEY, text)) return true;
    // Stockage plein : on sacrifie la copie de secours pour garder la sauvegarde principale à jour.
    try {
      this.kv.removeItem(BACKUP_KEY);
    } catch {
      // ignoré
    }
    return this.write(SAVE_KEY, text);
  }

  private write(key: string, text: string): boolean {
    try {
      this.kv?.setItem(key, text);
      return true;
    } catch {
      // Stockage plein ou interdit (navigation privée) : le jeu continue en mémoire.
      return false;
    }
  }
}
