/** Interface de la partie : barre du haut, plateau d'outils, bulles, fenêtre de résultat. */
import type { LevelDef, PieceKind } from '../core/types';
import { PIECE_KINDS } from '../core/types';
import { WORLDS } from '../core/levels';
import { h, iconButton, STAR_SVG } from './dom';

export interface HudActions {
  back(): void;
  launch(): void;
  rotate(dir: 1 | -1): void;
  remove(): void;
  clear(): void;
  startDrag(kind: PieceKind, e: PointerEvent): void;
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
    this.meter = h('div', { class: 'spark-meter', 'aria-label': 'Étincelles' });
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
        { class: 'piece', role: 'button', 'aria-label': PIECE_LABEL[k], title: `${PIECE_LABEL[k]} — glisse-la sur le plateau`, 'data-testid': `piece-${k}` },
        h('img', { src: `assets/${PIECE_IMG[k]}.webp`, alt: '', draggable: 'false' }),
        count,
      );
      el.addEventListener('pointerdown', (e) => act.startDrag(k, e));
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
    this.launchBtn = h('button', { class: 'btn go', 'data-testid': 'launch', onclick: () => act.launch() }, 'Lancer');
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
      el.classList.toggle('empty', v.stock[k] <= 0 || v.mode !== 'edit');
    }
    this.tools.hidden = !(v.selected && v.mode === 'edit');
    this.clearBtn.hidden = v.selected || !v.hasPieces || v.mode !== 'edit';
    this.launchBtn.textContent = v.mode === 'edit' ? 'Lancer' : 'Arrêter';
    this.launchBtn.className = v.mode === 'edit' ? 'btn go' : 'btn stop';
    this.launchBtn.disabled = v.mode === 'done';
    this.meter.replaceChildren(...Array.from({ length: Math.max(v.totalSparks, 0) }, (_, i) => h('i', { class: i < v.sparks ? 'on' : '' })));
    this.meter.hidden = v.totalSparks === 0;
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
        { class: 'modal', role: 'dialog', 'aria-label': 'Niveau réussi', 'data-testid': 'result' },
        h('h2', {}, titles[stars] ?? 'Bravo !'),
        starsEl,
        h('p', { class: 'small' }, total > 0 ? `Étincelles : ${sparks} / ${total}` : 'Niveau réussi'),
        h(
          'div',
          { class: 'row' },
          h('button', { class: 'btn secondary', onclick: a.retry, 'data-testid': 'retry' }, 'Rejouer'),
          h('button', { class: 'btn', onclick: a.next, 'data-testid': 'next' }, 'Suivant'),
        ),
        h('div', { class: 'row' }, h('button', { class: 'btn secondary', onclick: a.map }, 'Carte')),
      ),
    );
    this.root.append(this.modal);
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
