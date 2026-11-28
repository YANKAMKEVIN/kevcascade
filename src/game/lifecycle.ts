/** Pause automatique quand l'onglet est caché (batterie, CPU, son). */

export interface VisibilitySource {
  readonly hidden: boolean;
  addEventListener(type: 'visibilitychange', fn: () => void): void;
  removeEventListener(type: 'visibilitychange', fn: () => void): void;
}

export interface PauseHandlers {
  pause(): void;
  resume(): void;
}

/**
 * Appelle pause() quand la page passe en arrière-plan et resume() à son retour.
 * Les transitions en double (plusieurs événements « hidden ») sont ignorées.
 * Renvoie une fonction de désinscription.
 */
export function watchVisibility(doc: VisibilitySource, h: PauseHandlers): () => void {
  let paused = false;
  const sync = (): void => {
    if (doc.hidden && !paused) {
      paused = true;
      h.pause();
    } else if (!doc.hidden && paused) {
      paused = false;
      h.resume();
    }
  };
  doc.addEventListener('visibilitychange', sync);
  sync();
  return () => doc.removeEventListener('visibilitychange', sync);
}
