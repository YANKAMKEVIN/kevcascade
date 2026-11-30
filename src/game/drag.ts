/** Glisser d'une pièce (souris ou doigt) et détection des éléments qui gèrent eux-mêmes leurs touches. */
import type { Placement, PieceKind } from '../core/types';

/** Élément interactif qui gère lui-même Entrée/Espace (bouton, case à cocher...). */
export function isControl(t: EventTarget | null): boolean {
  return typeof HTMLElement !== 'undefined' && t instanceof HTMLElement && !!t.closest('button, input, select, textarea, [role=button]');
}

export interface Drag {
  kind: PieceKind;
  index: number | null;
  pointerId: number;
  lift: number;
  /** Décalage entre le doigt et le centre de la pièce saisie : elle ne « saute » pas sous le doigt. */
  grabX: number;
  grabY: number;
  angle: number;
  ghost: Placement | null;
  valid: boolean;
  moved: boolean;
  startX: number;
  startY: number;
}
