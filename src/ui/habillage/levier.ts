/**
 * Bouton-levier : une planchette de bois verni montée sur un levier de laiton à pommeau laqué.
 * Au repos le levier est levé ; survolé ou atteint au clavier il se prépare ; pressé, il s'abaisse.
 * Le mécanisme est décoratif (aria-hidden) : le nom accessible est le texte gravé.
 */
import { h } from '../dom';

export type Teinte = 'laque' | 'bois';

export interface OptionsLevier {
  /** laque : planchette rouge laqué (action principale) ; bois : bois clair verni. */
  teinte?: Teinte;
  note?: string;
  testid?: string;
  /** Rang dans le menu : décale le passage de la réaction en chaîne d'un levier au suivant. */
  rang?: number;
  compact?: boolean;
  onclick?: () => void;
}

/** Le mécanisme seul (bras, pommeau, pivot), réutilisé par le bouton du plateau. */
export function mecanisme(): HTMLElement {
  return h(
    'span',
    { class: 'levier__mecanisme', 'aria-hidden': 'true' },
    h('span', { class: 'levier__socle' }),
    h('span', { class: 'levier__bras' }, h('span', { class: 'levier__pommeau' })),
    h('span', { class: 'levier__pivot' }),
  );
}

export function levier(libelle: string, o: OptionsLevier = {}): HTMLButtonElement {
  const cls = ['levier', `levier--${o.teinte ?? 'bois'}`, o.compact ? 'levier--compact' : ''].filter(Boolean).join(' ');
  const texte = h('span', { class: 'levier__texte' }, h('span', { class: 'levier__libelle' }, libelle), o.note ? h('span', { class: 'levier__note' }, o.note) : null);
  const b = h('button', { type: 'button', class: cls, 'data-testid': o.testid, onclick: o.onclick }, mecanisme(), texte);
  if (o.rang !== undefined) b.style.setProperty('--rang', String(o.rang));
  return b;
}

/** Change le libellé gravé sans reconstruire le bouton (Lancer / Arrêter). */
export function graver(b: HTMLButtonElement, libelle: string): void {
  const l = b.querySelector('.levier__libelle');
  if (l) l.textContent = libelle;
}
