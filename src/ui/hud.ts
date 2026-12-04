/** Interface de la partie : barre du haut, plateau d'outils, bulles, fenêtre de résultat. */
import type { LevelDef, PieceKind } from '../core/types';
import { PIECE_KINDS } from '../core/types';
import { WORLDS } from '../core/levels';
import { KEY_HELP } from '../game/keys';
import { h, iconButton, STAR_SVG } from './dom';
import { graver, levier } from './habillage/levier';
import { ACTION } from './habillage/vocabulaire';

export interface HudActions {
  back(): void;
  launch(): void;
  rotate(dir: 1 | -1): void;
  remove(): void;
  clear(): void;
  startDrag(kind: PieceKind, e: PointerEvent): void;
  /** Pose au clavier (Entrée ou Espace sur la pièce du plateau d'outils). */
  placeKind(kind: PieceKind): void;
}

export interface HudView {
  mode: 'edit' | 'run' | 'done';
  stock: Record<PieceKind, number>;
  selected: boolean;
  sparks: number;
  totalSparks: number;
  hasPieces: boolean;
}

const PIECE_IMG: Record<PieceKind, string> = { plank: 'planche', spring: 'ressort', fan: 'ventilateur' };
const PIECE_LABEL: Record<PieceKind, string> = { plank: 'Planche', spring: 'Ressort', fan: 'Ventilateur' };

const PIECE_SVG: Record<PieceKind, string> = {
  plank: '<svg viewBox="0 0 52 52"><rect x="4" y="21" width="44" height="10" rx="3" fill="#e6b070" stroke="#8a5f3a" stroke-width="2" transform="rotate(-20 26 26)"/></svg>',
  spring: '<svg viewBox="0 0 52 52"><rect x="10" y="12" width="32" height="8" rx="3" fill="#ff6b5b"/><path d="M16 22 L36 26 L16 30 L36 34 L16 38 L36 42" fill="none" stroke="#d9a441" stroke-width="3"/></svg>',
  fan: '<svg viewBox="0 0 52 52"><circle cx="20" cy="26" r="13" fill="#d9a441" stroke="#8a5f3a" stroke-width="2"/><path d="M34 20h12M34 26h14M34 32h12" stroke="#4fd1c5" stroke-width="3" stroke-linecap="round"/></svg>',
};

/** Illustration de la pièce, avec un repli vectoriel si l'image n'est pas disponible. */
function pieceIcon(k: PieceKind): HTMLElement {
  const img = h('img', { src: `assets/${PIECE_IMG[k]}.webp`, alt: '', draggable: 'false' });
  img.addEventListener('error', () => img.replaceWith(h('span', { class: 'piece-svg', html: PIECE_SVG[k] })));
  return img;
}

export class Hud {
  private readonly els: HTMLElement[] = [];
  private readonly pieceEls = new Map<PieceKind, { el: HTMLElement; count: HTMLElement }>();
  private readonly meter: HTMLElement;
  private readonly tools: HTMLElement;
  private readonly launchBtn: HTMLButtonElement;
  private readonly clearBtn: HTMLButtonElement;
  private readonly tray: HTMLElement;
  private hint: HTMLElement | null = null;
  private modal: HTMLElement | null = null;
  private toastEl: HTMLElement | null = null;
  private toastTimer: ReturnType<typeof setTimeout> | null = null;

  constructor(
    private readonly root: HTMLElement,
    level: LevelDef,
    act: HudActions,
  ) {
    const world = WORLDS.find((w) => w.id === level.world);
    this.meter = h('div', { class: 'spark-meter', role: 'img', 'aria-label': 'Étincelles' });
    const top = h(
      'div',
      { class: 'hud-top' },
      iconButton('back', 'Retour à la carte', () => act.back(), 'back'),
      h('div', { class: 'level-title' }, h('b', {}, `${level.id} · ${level.name}`), h('span', {}, world?.name ?? '')),
      this.meter,
    );
    const pieces = h('div', { class: 'pieces' });
    for (const k of PIECE_KINDS) {
      if (!level.inventory[k]) continue;
      const count = h('span', { class: 'count' });
      const el = h(
        'div',
        {
          class: 'piece',
          role: 'button',
          tabindex: 0,
          'aria-label': PIECE_LABEL[k],
          'aria-keyshortcuts': 'Enter Space',
          title: `${PIECE_LABEL[k]} — glisse-la sur le plateau. Clavier : ${KEY_HELP}`,
          'data-testid': `piece-${k}`,
        },
        pieceIcon(k),
        count,
      );
      el.addEventListener('pointerdown', (e) => act.startDrag(k, e));
      el.addEventListener('keydown', (e) => {
        if ((e.key !== 'Enter' && e.key !== ' ') || e.repeat) return;
        e.preventDefault();
        act.placeKind(k);
      });
      pieces.append(el);
      this.pieceEls.set(k, { el, count });
    }
    this.tools = h(
      'div',
      { class: 'sel-tools', hidden: true },
      iconButton('rotL', 'Tourner à gauche', () => act.rotate(-1), 'rot-left'),
      iconButton('rotR', 'Tourner à droite', () => act.rotate(1), 'rot-right'),
      iconButton('trash', 'Retirer la pièce', () => act.remove(), 'remove'),
    );
    this.clearBtn = iconButton('reset', 'Tout retirer', () => act.clear(), 'clear');
    this.launchBtn = levier(ACTION.lancer, { teinte: 'laque', compact: true, testid: 'launch', onclick: () => act.launch() });
    this.launchBtn.classList.add('levier--plateau');
    this.tray = h('div', { class: 'tray' }, pieces, this.tools, this.clearBtn, this.launchBtn);
    this.els.push(top, this.tray);
    root.append(top, this.tray);
    if (level.hint) {
      this.hint = h('div', { class: 'hint', role: 'status', onclick: () => this.hideHint() }, level.hint);
      root.append(this.hint);
      this.els.push(this.hint);
    }
  }

  update(v: HudView): void {
    for (const [k, { el, count }] of this.pieceEls) {
      count.textContent = String(v.stock[k]);
      const off = v.stock[k] <= 0 || v.mode !== 'edit';
      el.classList.toggle('empty', off);
      el.setAttribute('aria-label', `${PIECE_LABEL[k]} : ${v.stock[k]} en réserve`);
      el.setAttribute('aria-disabled', String(off));
    }
    this.tools.hidden = !(v.selected && v.mode === 'edit');
    this.clearBtn.hidden = v.selected || !v.hasPieces || v.mode !== 'edit';
    graver(this.launchBtn, v.mode === 'edit' ? ACTION.lancer : ACTION.arreter);
    // Pendant la réaction, le levier reste abaissé : on le relève pour arrêter.
    this.launchBtn.classList.toggle('levier--tire', v.mode !== 'edit');
    this.launchBtn.disabled = v.mode === 'done';
    this.meter.replaceChildren(...Array.from({ length: Math.max(v.totalSparks, 0) }, (_, i) => h('i', { class: i < v.sparks ? 'on' : '' })));
    this.meter.hidden = v.totalSparks === 0;
    this.meter.setAttribute('aria-label', `Étincelles : ${v.sparks} sur ${v.totalSparks}`);
  }

  hideHint(): void {
    this.hint?.remove();
    this.hint = null;
  }

  toast(text: string): void {
    this.toastEl?.remove();
    if (this.toastTimer) clearTimeout(this.toastTimer);
    this.toastEl = h('div', { class: 'toast', role: 'status' }, text);
    this.root.append(this.toastEl);
    this.toastTimer = setTimeout(() => this.toastEl?.remove(), 1600);
  }

  flashTray(): void {
    this.tray.animate([{ transform: 'translateX(0)' }, { transform: 'translateX(-8px)' }, { transform: 'translateX(8px)' }, { transform: 'translateX(0)' }], { duration: 220 });
  }

  result(stars: number, sparks: number, total: number, a: { next(): void; retry(): void; map(): void }): void {
    this.closeModal();
    const starsEl = h('div', { class: 'big-stars' });
    for (let i = 0; i < 3; i++) {
      const s = h('span', { html: STAR_SVG });
      const svg = s.firstElementChild as SVGElement;
      if (i < stars) {
        svg.classList.add('on');
        svg.style.animationDelay = `${0.15 + i * 0.22}s`;
      }
      starsEl.append(svg);
    }
    const titles = ['', 'Lanterne allumée !', 'Joli coup !', 'Réaction parfaite !'];
    this.modal = h(
      'div',
      { class: 'modal-back' },
      h(
        'div',
        { class: 'modal panneau-laque', role: 'dialog', 'aria-modal': 'true', tabindex: -1, 'aria-label': 'Niveau réussi', 'data-testid': 'result' },
        h('h2', {}, titles[stars] ?? 'Bravo !'),
        starsEl,
        h('p', { class: 'small' }, total > 0 ? `Étincelles : ${sparks} / ${total}` : 'Niveau réussi'),
        h(
          'div',
          { class: 'row' },
          levier('Rejouer', { compact: true, testid: 'retry', onclick: a.retry }),
          levier('Suivant', { teinte: 'laque', compact: true, testid: 'next', onclick: a.next }),
          levier('Carte', { compact: true, onclick: a.map }),
        ),
      ),
    );
    this.root.append(this.modal);
    // Le focus entre dans la fenêtre (lue par les lecteurs d'écran) sans viser un bouton : un
    // Espace ou une Entrée réflexe ne doit rien déclencher. Tab mène à Rejouer, Suivant, Carte.
    (this.modal.querySelector('[role=dialog]') as HTMLElement | null)?.focus({ preventScroll: true });
  }

  closeModal(): void {
    this.modal?.remove();
    this.modal = null;
  }

  destroy(): void {
    if (this.toastTimer) clearTimeout(this.toastTimer);
    for (const e of this.els) e.remove();
    this.toastEl?.remove();
    this.closeModal();
  }
}
