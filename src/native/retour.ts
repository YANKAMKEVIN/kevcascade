/** Bouton retour d'Android : ce qu'il fait selon l'écran (logique pure, testée). */

export type ActionRetour = 'quitter' | 'fermer' | 'titre' | 'carte';

export interface EtatRetour {
  /** Écran affiché : titre, carte des dioramas ou niveau. */
  ecran: 'titre' | 'carte' | 'niveau';
  /** Fenêtre des réglages ouverte par-dessus. */
  reglages: boolean;
}

/**
 * Comme Échap : les réglages se referment, un niveau revient à la carte (le brouillon des pièces
 * posées est gardé), la carte revient au titre, et le titre quitte l'appli.
 */
export function actionRetour(e: EtatRetour): ActionRetour {
  if (e.reglages) return 'fermer';
  if (e.ecran === 'niveau') return 'carte';
  if (e.ecran === 'carte') return 'titre';
  return 'quitter';
}
