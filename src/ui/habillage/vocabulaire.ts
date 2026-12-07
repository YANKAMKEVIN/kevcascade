/**
 * Vocabulaire du jouet mécanique : les mots de l'interface, pris au monde du jeu.
 * Module pur (sans DOM) : vérifié par les tests unitaires.
 */

/** Le verbe qui remplace « Jouer » : on lance la bille sur la rampe, la réaction en chaîne suit. */
export const VERBE = 'Lancer la bille';

/** Bouton d'action du plateau : en atelier, on lance ; pendant la réaction, on arrête. */
export const ACTION = { lancer: 'Lancer', arreter: 'Arrêter' } as const;

export type EntreeId = 'lancer' | 'dioramas' | 'reglages';

export interface EntreeMenu {
  id: EntreeId;
  /** Texte gravé sur la planchette (et nom accessible du bouton). */
  libelle: string;
  /** Repère du data-testid conservé pour les parcours automatisés (web, Android, iOS). */
  testid?: string;
}

/** Les leviers de l'écran titre, de haut en bas. */
export const ENTREES_TITRE: readonly EntreeMenu[] = [
  { id: 'lancer', libelle: VERBE, testid: 'play' },
  { id: 'dioramas', libelle: 'Les dioramas', testid: 'open-map' },
  { id: 'reglages', libelle: 'Réglages' },
];

/** Petite note gravée sous le verbe : le diorama que la bille va traverser. */
export function noteDeReprise(id: string, nom: string, commence: boolean): string {
  return commence ? `Reprendre au ${id} · ${nom}` : `Premier diorama · ${nom}`;
}

/** Compteur à rouleaux de l'écran titre. */
export function compteur(got: number, max: number): string {
  return `${got} / ${max} étoiles`;
}
