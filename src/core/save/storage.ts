/** Accès défensif au stockage du navigateur (localStorage), testable sans navigateur. */
import type { KeyValueStore } from './save';

const PROBE_KEY = '__kevcascade_probe';

/**
 * Choisit le stockage à utiliser.
 * - stockage interdit (navigation privée stricte, iframe bloquée) : null, le jeu tourne en mémoire ;
 * - stockage PLEIN : on le garde quand même, car il reste lisible. Auparavant la sonde d'écriture
 *   échouait et le jeu ignorait toute la sauvegarde existante : la progression semblait effacée.
 */
export function pickStorage(get: () => KeyValueStore | null | undefined): KeyValueStore | null {
  let s: KeyValueStore | null | undefined;
  try {
    s = get();
    if (!s) return null;
    s.getItem(PROBE_KEY);
  } catch {
    return null;
  }
  try {
    s.setItem(PROBE_KEY, '1');
    s.removeItem(PROBE_KEY);
  } catch {
    // Plein : lecture seule de fait, SaveStore gère les écritures qui échouent.
  }
  return s;
}

/** Stockage du navigateur courant, ou null. */
export function browserStorage(): KeyValueStore | null {
  return pickStorage(() => globalThis.localStorage);
}
