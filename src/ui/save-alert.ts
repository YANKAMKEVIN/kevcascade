/**
 * Bandeau d'alerte « sauvegarde impossible » (stockage plein, bloqué ou navigation privée).
 * Le jeu continue en mémoire : le joueur doit savoir que sa progression sera perdue s'il ferme la page.
 */
import { h } from './dom';
import { levier } from './habillage/levier';

export const SAVE_ALERT_TEXT = 'Sauvegarde impossible : la mémoire du navigateur est pleine ou bloquée. Ta progression reste gardée tant que cette page est ouverte.';

export class SaveAlert {
  private el: HTMLElement | null = null;
  /** Le joueur a fermé le bandeau : on ne le remontre pas tant que les écritures échouent encore. */
  private dismissed = false;

  constructor(private readonly root: HTMLElement) {}

  get visible(): boolean {
    return this.el !== null;
  }

  /** À brancher sur `SaveStore.onWriteStatus`. */
  update(ok: boolean): void {
    if (ok) {
      this.dismissed = false;
      this.hide();
      return;
    }
    if (this.el || this.dismissed) return;
    const close = levier('Compris', { compact: true, testid: 'save-alert-close', onclick: () => this.dismiss() });
    this.el = h('div', { class: 'save-alert', role: 'alert', 'data-testid': 'save-alert' }, h('p', {}, SAVE_ALERT_TEXT), close);
    this.root.append(this.el);
  }

  private dismiss(): void {
    this.dismissed = true;
    this.hide();
  }

  private hide(): void {
    this.el?.remove();
    this.el = null;
  }
}
