import { existsSync, readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { DOMINOS } from '../src/ui/habillage/cascade';
import { ACTION, compteur, ENTREES_TITRE, noteDeReprise, VERBE } from '../src/ui/habillage/vocabulaire';

const lire = (chemin: string) => readFileSync(new URL(`../src/${chemin}`, import.meta.url), 'utf8');

describe('identité « jouet mécanique » : vocabulaire', () => {
  it('le verbe du jeu remplace « Jouer »', () => {
    expect(VERBE).toBe('Lancer la bille');
    expect(ENTREES_TITRE.map((e) => e.libelle)).not.toContain('Jouer');
  });

  it('les leviers du titre, dans l’ordre, gardent les repères des parcours automatisés', () => {
    expect(ENTREES_TITRE.map((e) => [e.id, e.libelle, e.testid])).toEqual([
      ['lancer', 'Lancer la bille', 'play'],
      ['dioramas', 'Les dioramas', 'open-map'],
      // Le parcours Android touche « text=Réglages » : le libellé doit commencer ainsi.
      ['reglages', 'Réglages', undefined],
    ]);
  });

  it('note de reprise et compteur à rouleaux', () => {
    expect(noteDeReprise('1-1', 'Premier élan', false)).toBe('Premier diorama · Premier élan');
    expect(noteDeReprise('2-3', 'Grand saut', true)).toBe('Reprendre au 2-3 · Grand saut');
    expect(compteur(3, 72)).toBe('3 / 72 étoiles');
  });

  it('le bouton du plateau garde « Lancer » (la consigne du niveau 1-1 le nomme) et « Arrêter »', () => {
    expect(ACTION).toEqual({ lancer: 'Lancer', arreter: 'Arrêter' });
  });
});

describe('identité « jouet mécanique » : lettrage et mouvement', () => {
  it('Rye est embarquée (latin + latin-ext en woff2) avec sa licence OFL', () => {
    const css = lire('fonts/rye/rye.css');
    for (const f of ['rye-latin-400-normal.woff2', 'rye-latin-ext-400-normal.woff2']) {
      expect(css).toContain(`url(./${f}) format('woff2')`);
      expect(existsSync(new URL(`../src/fonts/rye/${f}`, import.meta.url))).toBe(true);
    }
    expect(css).not.toMatch(/googleapis|\.woff\)/);
    expect(lire('fonts/rye/LICENSE')).toContain('SIL Open Font License');
    expect(lire('styles.css')).toMatch(/--font-title: 'Rye'/);
  });

  it('la réaction en chaîne est coupée sous prefers-reduced-motion', () => {
    const css = lire('styles/cascade.css');
    const bloc = css.slice(css.indexOf('@media (prefers-reduced-motion: reduce)'));
    expect(bloc).toContain('.cascade__course');
    expect(bloc).toContain('.cascade__domino');
    expect(bloc).toContain('.title-actions .levier__pommeau::after');
    expect(bloc).toContain('animation: none');
    expect(DOMINOS).toBeGreaterThanOrEqual(3);
  });

  it('les animations du mouvement signature n’animent que transform et opacity', () => {
    const css = lire('styles/cascade.css');
    const images = [...css.matchAll(/@keyframes [\w-]+ \{([\s\S]*?)\n\}/g)].map((m) => m[1] ?? '');
    expect(images.length).toBe(3);
    for (const k of images) {
      const props = [...k.matchAll(/([a-z-]+):/g)].map((m) => m[1]);
      for (const p of props) expect(['transform', 'opacity']).toContain(p);
    }
  });

  it('plus de bouton doré arrondi ni de bulle de consigne à ampoule', () => {
    const tout = ['styles.css', 'styles/hud.css', 'styles/fenetres.css', 'styles/titre.css', 'styles/carte.css'].map(lire).join('\n');
    expect(tout).not.toMatch(/\.btn\b/);
    expect(tout).not.toContain('💡');
  });
});
