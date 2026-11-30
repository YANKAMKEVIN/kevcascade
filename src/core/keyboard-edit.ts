/**
 * Atelier au clavier (logique pure) : poser une pièce sans glisser et la déplacer case par case.
 * Mêmes règles que la pose au doigt (`checkSpot`) : on ne fait que choisir des cases de la grille.
 */
import { DEFAULT_ANGLE, type EditResult } from './editor';
import { SNAP, snap } from './geometry';
import { checkSpot, stockLeft } from './placement';
import type { LevelDef, Placement, PieceKind } from './types';

/** Nombre maximal de cases sautées pour franchir un obstacle ou l'espace entre deux zones. */
const MAX_HOP = 64;

/**
 * Première case libre où poser une pièce du plateau d'outils : zones dans l'ordre du niveau,
 * et dans chaque zone la case la plus proche de son centre. null si le stock est vide ou si
 * aucune case ne convient.
 */
export function freeSpot(level: LevelDef, placements: readonly Placement[], kind: PieceKind): Placement | null {
  if (stockLeft(level, placements, kind) <= 0) return null;
  const g = SNAP.grid;
  const angle = DEFAULT_ANGLE[kind];
  for (const z of level.zones) {
    const x0 = Math.ceil((z.x - 1e-6) / g);
    const x1 = Math.floor((z.x + z.w + 1e-6) / g);
    const y0 = Math.ceil((z.y - 1e-6) / g);
    const y1 = Math.floor((z.y + z.h + 1e-6) / g);
    const cx = z.x + z.w / 2;
    const cy = z.y + z.h / 2;
    const cells: Placement[] = [];
    for (let i = x0; i <= x1; i++) for (let j = y0; j <= y1; j++) cells.push({ kind, x: snap(i * g, g), y: snap(j * g, g), angle });
    cells.sort((a, b) => Math.hypot(a.x - cx, a.y - cy) - Math.hypot(b.x - cx, b.y - cy) || a.y - b.y || a.x - b.x);
    for (const c of cells) if (!checkSpot(level, c, placements)) return c;
  }
  return null;
}

/**
 * Déplace la pièce `index` d'une case dans la direction (dx, dy) ∈ {-1, 0, 1}². Si la case
 * voisine est interdite (obstacle, autre pièce, hors zone), la pièce saute jusqu'à la
 * prochaine case permise dans cette direction. S'il n'y en a aucune en ligne droite (zones
 * décalées l'une de l'autre), elle passe à la case permise la plus proche de ce côté-là.
 * Rien ne change si aucune ne l'est.
 */
export function nudgePiece(level: LevelDef, placements: readonly Placement[], index: number, dx: number, dy: number): EditResult {
  const p = placements[index];
  if (!p || (dx === 0 && dy === 0)) return { placements: [...placements], error: null };
  const others = placements.filter((_, i) => i !== index);
  const g = SNAP.grid;
  for (let k = 1; k <= MAX_HOP; k++) {
    const cand: Placement = { ...p, x: snap(p.x + dx * k * g, g), y: snap(p.y + dy * k * g, g) };
    if (!checkSpot(level, cand, others)) {
      const next = [...placements];
      next[index] = cand;
      return { placements: next, error: null };
    }
  }
  const side = nearestOnSide(level, p, others, dx, dy);
  if (side) {
    const next = [...placements];
    next[index] = side;
    return { placements: next, error: null };
  }
  return { placements: [...placements], error: 'zone' };
}

/** Case permise la plus proche strictement du côté (dx, dy), en privilégiant l'axe demandé. */
function nearestOnSide(level: LevelDef, p: Placement, others: readonly Placement[], dx: number, dy: number): Placement | null {
  const g = SNAP.grid;
  let best: Placement | null = null;
  let bestScore = Infinity;
  for (const z of level.zones) {
    for (let i = Math.ceil((z.x - 1e-6) / g); i <= Math.floor((z.x + z.w + 1e-6) / g); i++) {
      for (let j = Math.ceil((z.y - 1e-6) / g); j <= Math.floor((z.y + z.h + 1e-6) / g); j++) {
        const x = snap(i * g, g);
        const y = snap(j * g, g);
        const along = (x - p.x) * dx + (y - p.y) * dy;
        if (along <= 1e-9) continue;
        const lateral = dx !== 0 && dy !== 0 ? Math.abs((x - p.x) * dy - (y - p.y) * dx) : Math.abs(dx !== 0 ? y - p.y : x - p.x);
        const score = along + 2 * lateral;
        if (score >= bestScore - 1e-9) continue;
        const cand: Placement = { ...p, x, y };
        if (!checkSpot(level, cand, others)) {
          best = cand;
          bestScore = score;
        }
      }
    }
  }
  return best;
}
