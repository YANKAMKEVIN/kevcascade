/**
 * Réaction en chaîne miniature qui traverse le haut du coffret : une bille de verre roule sur une
 * rampe de laiton et fait basculer une file de dominos de bois, puis tout se remet en place, en boucle.
 * Purement décoratif (aria-hidden) ; coupé sous prefers-reduced-motion (voir styles/cascade.css).
 */
import { h } from '../dom';

export const DOMINOS = 4;

export function cascade(): HTMLElement {
  const dominos = h('span', { class: 'cascade__dominos' }, ...Array.from({ length: DOMINOS }, (_, i) => {
    const d = h('span', { class: 'cascade__domino' });
    d.style.setProperty('--i', String(i));
    return d;
  }));
  return h(
    'div',
    { class: 'cascade', 'aria-hidden': 'true', 'data-testid': 'cascade' },
    h('span', { class: 'cascade__rampe' }, h('span', { class: 'cascade__course' }, h('span', { class: 'cascade__bille' }))),
    dominos,
  );
}
