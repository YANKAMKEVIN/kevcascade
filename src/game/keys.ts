/** Raccourcis clavier de l'atelier : traduction d'une touche en action (logique pure, testée). */

export type KeyAction =
  | { type: 'toggleRun' }
  | { type: 'rotate'; dir: 1 | -1 }
  | { type: 'remove' }
  | { type: 'exit' }
  | { type: 'nudge'; dx: number; dy: number }
  | { type: 'cycle'; dir: 1 | -1 };

/** Ce dont la traduction a besoin d'un événement clavier (KeyboardEvent en convient). */
export interface KeyLike {
  key: string;
  repeat?: boolean;
  shiftKey?: boolean;
  ctrlKey?: boolean;
  metaKey?: boolean;
  altKey?: boolean;
}

const NUDGE: Record<string, [number, number]> = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] };

/** Texte d'aide affiché sur les pièces du plateau d'outils. */
export const KEY_HELP = 'Entrée : poser · flèches : déplacer · R / Q : tourner · N : pièce suivante · Suppr : retirer · Espace : lancer';

/**
 * `onControl` : la touche vise un bouton ou une case qui a le focus ; Entrée et Espace lui
 * appartiennent alors (sinon elles relanceraient la partie derrière une fenêtre).
 */
export function keyAction(e: KeyLike, onControl: boolean): KeyAction | null {
  // Raccourcis du navigateur (Ctrl+R, Cmd+Q...) : jamais interceptés.
  if (e.ctrlKey || e.metaKey || e.altKey) return null;
  const nudge = NUDGE[e.key];
  if (nudge) return { type: 'nudge', dx: nudge[0], dy: nudge[1] };
  if (e.key === ' ' || e.key === 'Enter') return e.repeat || onControl ? null : { type: 'toggleRun' };
  switch (e.key.toLowerCase()) {
    case 'r':
    case 'e':
      return { type: 'rotate', dir: 1 };
    case 'q':
      return { type: 'rotate', dir: -1 };
    case 'n':
      return { type: 'cycle', dir: e.shiftKey ? -1 : 1 };
    case 'delete':
    case 'backspace':
      return { type: 'remove' };
    case 'escape':
      return { type: 'exit' };
    default:
      return null;
  }
}
