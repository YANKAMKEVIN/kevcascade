/**
 * Schéma des niveaux de Kevcascade.
 * Repère : x vers la droite, y vers le BAS (comme l'écran), unités en mètres.
 * Le plateau mesure WORLD_W × WORLD_H. Les angles sont en degrés, sens horaire.
 */

export const WORLD_W = 10;
export const WORLD_H = 16;

export type Vec = { readonly x: number; readonly y: number };

/** Types de pièces que le joueur peut poser. */
export type PieceKind = 'plank' | 'spring' | 'fan';
export const PIECE_KINDS: readonly PieceKind[] = ['plank', 'spring', 'fan'];

interface Base {
  /** Identifiant unique dans le niveau (nécessaire pour les déclencheurs). */
  readonly id?: string;
}

export interface WallDef extends Base {
  readonly type: 'wall';
  readonly x: number;
  readonly y: number;
  readonly w: number;
  readonly h: number;
  readonly angle?: number;
}

export interface BallDef extends Base {
  readonly type: 'ball';
  readonly x: number;
  readonly y: number;
  /** Si présent, la bille reste suspendue jusqu'à ce que ce déclencheur s'active. */
  readonly heldBy?: string;
  /** Bille principale (Lumi) : c'est elle que l'on lance. Par défaut la première bille. */
  readonly main?: boolean;
}

export interface DominoDef extends Base {
  readonly type: 'domino';
  /** Centre de la base du domino. */
  readonly x: number;
  readonly y: number;
  readonly angle?: number;
}

export interface CrateDef extends Base {
  readonly type: 'crate';
  readonly x: number;
  readonly y: number;
  readonly size?: number;
}

export interface WeightDef extends Base {
  readonly type: 'weight';
  readonly x: number;
  readonly y: number;
  readonly heldBy?: string;
}

export interface SeesawDef extends Base {
  readonly type: 'seesaw';
  /** Pivot. */
  readonly x: number;
  readonly y: number;
  readonly length: number;
  readonly angle?: number;
}

export interface SpringDef extends Base {
  readonly type: 'spring';
  readonly x: number;
  readonly y: number;
  readonly angle?: number;
}

export interface FanDef extends Base {
  readonly type: 'fan';
  readonly x: number;
  readonly y: number;
  readonly angle?: number;
  /** Éteint jusqu'au déclencheur indiqué. */
  readonly heldBy?: string;
}

export interface ButtonDef extends Base {
  readonly type: 'button';
  readonly id: string;
  readonly x: number;
  readonly y: number;
  readonly angle?: number;
}

export interface GateDef extends Base {
  readonly type: 'gate';
  readonly x: number;
  readonly y: number;
  readonly w: number;
  readonly h: number;
  /** Déclencheur qui ouvre la porte. */
  readonly heldBy: string;
}

export interface FirecrackerDef extends Base {
  readonly type: 'firecracker';
  readonly id: string;
  readonly x: number;
  readonly y: number;
  /** Explose aussi quand ce déclencheur s'active. */
  readonly heldBy?: string;
}

export interface GoalDef extends Base {
  readonly type: 'goal';
  readonly x: number;
  readonly y: number;
}

export interface SparkDef extends Base {
  readonly type: 'spark';
  readonly x: number;
  readonly y: number;
}

export type EntityDef =
  | WallDef
  | BallDef
  | DominoDef
  | CrateDef
  | WeightDef
  | SeesawDef
  | SpringDef
  | FanDef
  | ButtonDef
  | GateDef
  | FirecrackerDef
  | GoalDef
  | SparkDef;

export type EntityType = EntityDef['type'];

/** Zone rectangulaire où le joueur a le droit de poser des pièces. */
export interface Zone {
  readonly x: number;
  readonly y: number;
  readonly w: number;
  readonly h: number;
}

export interface Placement {
  readonly kind: PieceKind;
  readonly x: number;
  readonly y: number;
  readonly angle: number;
}

export type WorldId = 'etabli' | 'jardin' | 'toits';

export interface LevelDef {
  readonly id: string;
  readonly world: WorldId;
  readonly name: string;
  /** Petite phrase d'aide affichée au début (tutoriel). */
  readonly hint?: string;
  readonly entities: readonly EntityDef[];
  readonly zones: readonly Zone[];
  readonly inventory: Partial<Record<PieceKind, number>>;
  /** Solution de référence : vérifiée par les tests et le parcours automatisé. */
  readonly solution: readonly Placement[];
}
