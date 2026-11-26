import type { Body } from 'planck';
import type { EntityType, PieceKind } from '../types';

/** Ce que voit le rendu : un objet du niveau dans son état courant. */
export type ActorKind = EntityType | PieceKind;

export interface Actor {
  readonly uid: number;
  readonly kind: ActorKind;
  readonly id: string | undefined;
  /** Vient-il de l'inventaire du joueur ? */
  readonly placed: boolean;
  readonly w: number;
  readonly h: number;
  readonly r: number;
  x: number;
  y: number;
  angle: number;
  body: Body | null;
  /** Déclencheur attendu (bille suspendue, porte, ventilateur éteint...). */
  heldBy: string | undefined;
  /** Bouton enfoncé, porte ouverte, pétard explosé, étincelle ramassée, lanterne allumée, ventilateur actif. */
  on: boolean;
  /** Objet retiré du monde (bille sortie, étincelle ramassée, pétard explosé). */
  gone: boolean;
  /** Bille principale. */
  main: boolean;
  /** Seesaw : pivot fixe. */
  pivotX?: number;
  pivotY?: number;
}

export type SimEvent =
  | { type: 'launch' }
  | { type: 'impact'; x: number; y: number; speed: number; kind: ActorKind; other: ActorKind }
  | { type: 'domino'; x: number; y: number; index: number }
  | { type: 'button'; x: number; y: number; id: string }
  | { type: 'trigger'; id: string }
  | { type: 'gate'; x: number; y: number }
  | { type: 'release'; x: number; y: number }
  | { type: 'explode'; x: number; y: number }
  | { type: 'spring'; x: number; y: number }
  | { type: 'spark'; x: number; y: number; count: number }
  | { type: 'goal'; x: number; y: number }
  | { type: 'lost'; x: number; y: number };

export type Outcome = 'running' | 'won' | 'failed';
