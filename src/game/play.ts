/** Une partie : atelier (pose des pièces) puis lancer, verdict et récompense. */
import type { Sfx } from '../audio/sfx';
import { DEFAULT_ANGLE, hitPiece, placeAt, removePiece, rotatePiece, snapInZones, snapped } from '../core/editor';
import { PHYS } from '../core/geometry';
import { freeSpot, nudgePiece } from '../core/keyboard-edit';
import { checkSpot, stockLeft } from '../core/placement';
import { mergeRecord, starsFor } from '../core/progress';
import type { SaveStore } from '../core/save/save';
import type { SimEvent } from '../core/sim/actors';
import { Simulation } from '../core/sim/simulation';
import type { LevelDef, Placement, PieceKind } from '../core/types';
import { toScreen, toWorld } from '../render/camera';
import type { Renderer } from '../render/renderer';
import { Hud } from '../ui/hud';
import { isControl, type Drag } from './drag';
import { keyAction } from './keys';

export type Mode = 'edit' | 'run' | 'done';

export interface PlayCallbacks {
  onExit(): void;
  onNext(levelId: string): void;
  onWin(levelId: string): void;
}

export class Play {
  mode: Mode = 'edit';
  placements: Placement[];
  sim: Simulation;
  selected = -1;
  private drag: Drag | null = null;
  private acc = 0;
  private timeScale = 1;
  private doneTimer = 0;
  private failTimer = 0;
  readonly hud: Hud;
  private readonly off: (() => void)[] = [];

  constructor(
    readonly level: LevelDef,
    private readonly save: SaveStore,
    private readonly sfx: Sfx,
    private readonly renderer: Renderer,
    private readonly canvas: HTMLCanvasElement,
    root: HTMLElement,
    private readonly cb: PlayCallbacks,
  ) {
    this.placements = [...(save.get().drafts[level.id] ?? [])];
    this.sim = new Simulation(level, this.placements);
    renderer.resetEffects();
    this.hud = new Hud(root, level, {
      back: () => cb.onExit(),
      launch: () => this.toggleRun(),
      rotate: (d) => this.rotateSelected(d),
      remove: () => this.removeSelected(),
      clear: () => this.clearAll(),
      startDrag: (kind, e) => this.beginTrayDrag(kind, e),
      placeKind: (kind) => this.placeFromTray(kind),
    });
    this.hud.update(this.view());
    const on = <K extends keyof WindowEventMap>(t: K, fn: (e: WindowEventMap[K]) => void, target: Window | HTMLElement = window): void => {
      target.addEventListener(t, fn as EventListener, { passive: false });
      this.off.push(() => target.removeEventListener(t, fn as EventListener));
    };
    on('pointerdown', (e) => this.onCanvasDown(e), canvas);
    on('pointermove', (e) => this.onMove(e));
    on('pointerup', (e) => this.onUp(e));
    on('pointercancel', (e) => this.onUp(e));
    on('wheel', (e) => this.onWheel(e), canvas);
    on('keydown', (e) => this.onKey(e));
  }

  destroy(): void {
    for (const f of this.off) f();
    this.hud.destroy();
  }

  private view(): Parameters<Hud['update']>[0] {
    return {
      mode: this.mode,
      stock: {
        plank: stockLeft(this.level, this.placements, 'plank'),
        spring: stockLeft(this.level, this.placements, 'spring'),
        fan: stockLeft(this.level, this.placements, 'fan'),
      },
      selected: this.selected >= 0,
      sparks: this.sim.sparks,
      totalSparks: this.sim.totalSparks,
      hasPieces: this.placements.length > 0,
    };
  }

  private rebuild(): void {
    this.sim = new Simulation(this.level, this.placements);
    this.save.update((d) => {
      d.drafts[this.level.id] = this.placements;
    });
    this.hud.update(this.view());
  }

  // ---------- Boucle ----------
  update(dt: number): void {
    if (this.mode === 'run' || this.mode === 'done') this.stepSim(dt);
    if (this.mode === 'done') {
      this.doneTimer -= dt;
      if (this.doneTimer <= 0 && this.doneTimer > -1) {
        this.doneTimer = -2;
        this.showResult();
      }
    }
    if (this.failTimer > 0) {
      this.failTimer -= dt;
      if (this.failTimer <= 0) this.stop();
    }
    this.renderer.frame(dt, {
      level: this.level,
      sim: this.sim,
      editing: this.mode === 'edit',
      selected: this.selected,
      ghost: this.drag?.ghost ? { placement: this.drag.ghost, valid: this.drag.valid } : null,
      hiddenIndex: this.drag && this.drag.index !== null && this.drag.moved ? this.drag.index : -1,
    });
  }

  private stepSim(dt: number): void {
    const m = this.sim.mainBall();
    const goal = this.sim.actors.find((a) => a.kind === 'goal');
    const near = m && goal && !m.gone && this.sim.outcome === 'running' && Math.hypot(m.x - goal.x, m.y - goal.y) < 1.8;
    const target = near ? 0.4 : this.mode === 'done' ? 0.6 : 1;
    this.timeScale += (target - this.timeScale) * Math.min(1, dt * 8);
    this.acc += Math.min(dt, 0.1) * this.timeScale;
    let n = 0;
    while (this.acc >= PHYS.dt && n < 6) {
      this.acc -= PHYS.dt;
      n++;
      const events = this.sim.step();
      if (events.length) this.handleEvents(events);
    }
    if (this.mode === 'run' && this.sim.outcome !== 'running' && this.failTimer <= 0) this.onOutcome();
  }

  private handleEvents(events: readonly SimEvent[]): void {
    this.renderer.onEvents(events);
    this.sfx.play(events);
    for (const e of events) {
      if (e.type === 'spark') this.hud.update(this.view());
      if (e.type === 'explode' || e.type === 'goal') this.vibrate(e.type === 'goal' ? [20, 40, 30] : 35);
    }
  }

  private onOutcome(): void {
    if (this.sim.outcome === 'won') {
      this.mode = 'done';
      this.doneTimer = 1.3;
      const stars = starsFor(true, this.sim.sparks, this.sim.totalSparks);
      this.save.update((d) => {
        d.levels[this.level.id] = mergeRecord(d.levels[this.level.id], stars, this.sim.sparks, this.placements.length);
        d.stats.wins++;
      });
      this.cb.onWin(this.level.id);
    } else {
      this.hud.toast('Lumi s’est arrêtée… Ajuste tes pièces !');
      this.failTimer = 1.4;
    }
    this.hud.update(this.view());
  }

  private showResult(): void {
    const stars = starsFor(true, this.sim.sparks, this.sim.totalSparks);
    this.hud.result(stars, this.sim.sparks, this.sim.totalSparks, {
      next: () => this.cb.onNext(this.level.id),
      retry: () => {
        this.hud.closeModal();
        this.stop();
      },
      map: () => this.cb.onExit(),
    });
  }

  // ---------- Actions ----------
  toggleRun(): void {
    if (this.mode === 'edit') this.launch();
    else this.stop();
  }

  launch(): void {
    if (this.mode !== 'edit') return;
    // Une pièce encore tenue (Espace pendant un glisser) ne doit pas être posée pendant la réaction.
    this.drag = null;
    this.selected = -1;
    this.sim = new Simulation(this.level, this.placements);
    this.renderer.resetEffects();
    this.sim.launch();
    this.mode = 'run';
    this.acc = 0;
    this.timeScale = 1;
    this.failTimer = 0;
    this.sfx.ui('launch');
    this.save.update((d) => {
      d.stats.launches++;
    });
    this.hud.hideHint();
    this.hud.update(this.view());
  }

  stop(): void {
    this.mode = 'edit';
    this.failTimer = 0;
    this.doneTimer = 0;
    this.renderer.resetEffects();
    this.sim = new Simulation(this.level, this.placements);
    this.hud.update(this.view());
  }

  rotateSelected(dir: 1 | -1): void {
    if (this.mode !== 'edit' || this.selected < 0) return;
    const r = rotatePiece(this.level, this.placements, this.selected, dir);
    if (r.error) return this.sfx.ui('error');
    this.placements = r.placements;
    this.sfx.ui('rotate');
    this.rebuild();
  }

  removeSelected(): void {
    if (this.mode !== 'edit' || this.selected < 0) return;
    this.placements = removePiece(this.placements, this.selected);
    this.selected = -1;
    this.sfx.ui('remove');
    this.rebuild();
  }

  clearAll(): void {
    if (this.mode !== 'edit') return;
    this.placements = [];
    this.selected = -1;
    this.sfx.ui('remove');
    this.rebuild();
  }

  // ---------- Entrées ----------
  private world(e: PointerEvent | WheelEvent): { x: number; y: number } {
    const r = this.canvas.getBoundingClientRect();
    return toWorld(this.renderer.cam, e.clientX - r.left, e.clientY - r.top);
  }

  private beginTrayDrag(kind: PieceKind, e: PointerEvent): void {
    if (this.drag || this.mode !== 'edit' || stockLeft(this.level, this.placements, kind) <= 0) return;
    e.preventDefault();
    this.sfx.unlock();
    this.selected = -1;
    this.drag = { kind, index: null, pointerId: e.pointerId, lift: e.pointerType === 'touch' ? 1.1 : 0, grabX: 0, grabY: 0, angle: DEFAULT_ANGLE[kind], ghost: null, valid: false, moved: true, startX: e.clientX, startY: e.clientY };
    this.updateGhost(e);
  }

  private onCanvasDown(e: PointerEvent): void {
    this.sfx.unlock();
    // Un second doigt ne doit pas voler la pièce déjà tenue par le premier.
    if (this.mode !== 'edit' || this.drag) return;
    const w = this.world(e);
    const i = hitPiece(this.placements, w.x, w.y, e.pointerType === 'touch' ? 0.4 : 0.2);
    if (i < 0) {
      if (this.selected >= 0) {
        this.selected = -1;
        this.hud.update(this.view());
      }
      return;
    }
    e.preventDefault();
    const p = this.placements[i]!;
    this.selected = i;
    this.drag = { kind: p.kind, index: i, pointerId: e.pointerId, lift: 0, grabX: p.x - w.x, grabY: p.y - w.y, angle: p.angle, ghost: null, valid: true, moved: false, startX: e.clientX, startY: e.clientY };
    this.sfx.ui('tap');
    this.hud.update(this.view());
  }

  private updateGhost(e: PointerEvent): void {
    const d = this.drag;
    if (!d) return;
    const w = this.world(e);
    const c = snapInZones(this.level, w.x + d.grabX, w.y - d.lift + d.grabY);
    const cand = snapped(d.kind, c.x, c.y, d.angle);
    const others = this.placements.filter((_, i) => i !== d.index);
    d.ghost = cand;
    d.valid = !checkSpot(this.level, cand, others);
  }

  private onMove(e: PointerEvent): void {
    const d = this.drag;
    if (!d || e.pointerId !== d.pointerId) return;
    if (!d.moved && Math.hypot(e.clientX - d.startX, e.clientY - d.startY) < 8) return;
    d.moved = true;
    this.updateGhost(e);
  }

  private onUp(e: PointerEvent): void {
    const d = this.drag;
    if (!d || e.pointerId !== d.pointerId) return;
    this.drag = null;
    if (!d.moved || !d.ghost || this.mode !== 'edit') return;
    const r = placeAt(this.level, this.placements, d.index, d.ghost);
    if (r.error) return this.refuse();
    this.placements = r.placements;
    this.selected = d.index ?? this.placements.length - 1;
    this.sfx.ui('place');
    this.vibrate(10);
    this.rebuild();
  }

  private onWheel(e: WheelEvent): void {
    if (this.selected < 0) return;
    e.preventDefault();
    this.rotateSelected(e.deltaY > 0 ? 1 : -1);
  }

  private onKey(e: KeyboardEvent): void {
    // Pendant la victoire (fenêtre de résultat), seules les touches de la fenêtre comptent.
    const a = keyAction(e, this.mode === 'done' || isControl(e.target));
    if (!a) return;
    if (a.type === 'toggleRun') {
      e.preventDefault();
      this.toggleRun();
    } else if (a.type === 'rotate') this.rotateSelected(a.dir);
    else if (a.type === 'remove') this.removeSelected();
    else if (a.type === 'exit') this.cb.onExit();
    else if (a.type === 'cycle') this.cycleSelected(a.dir);
    else if (this.mode === 'edit' && this.selected >= 0) {
      e.preventDefault();
      this.nudgeSelected(a.dx, a.dy);
    }
  }

  // ---------- Atelier au clavier ----------
  /** Pose une pièce du plateau d'outils sur la première case libre (Entrée sur la pièce). */
  placeFromTray(kind: PieceKind): void {
    if (this.mode !== 'edit' || this.drag) return;
    this.sfx.unlock();
    const spot = freeSpot(this.level, this.placements, kind);
    const r = spot ? placeAt(this.level, this.placements, null, spot) : null;
    if (!r || r.error) return this.refuse();
    this.placements = r.placements;
    this.selected = this.placements.length - 1;
    this.sfx.ui('place');
    this.hud.hideHint();
    this.rebuild();
  }

  nudgeSelected(dx: number, dy: number): void {
    if (this.mode !== 'edit' || this.selected < 0 || this.drag) return;
    const r = nudgePiece(this.level, this.placements, this.selected, dx, dy);
    if (r.error) return this.refuse();
    this.placements = r.placements;
    this.sfx.ui('tap');
    this.rebuild();
  }

  /** Sélectionne la pièce posée suivante (ou précédente) pour la tourner ou la déplacer. */
  cycleSelected(dir: 1 | -1): void {
    const n = this.placements.length;
    if (this.mode !== 'edit' || n === 0 || this.drag) return;
    this.selected = this.selected < 0 ? (dir > 0 ? 0 : n - 1) : (this.selected + dir + n) % n;
    this.sfx.ui('tap');
    this.hud.update(this.view());
  }

  private readonly refuse = (): void => {
    this.sfx.ui('error');
    this.hud.flashTray();
  };

  private vibrate(p: number | number[]): void {
    if (this.save.get().settings.haptics && typeof navigator !== 'undefined' && 'vibrate' in navigator) navigator.vibrate?.(p);
  }

  /** Coordonnées écran d'un point du monde (outillage de test et tutoriel). */
  screenOf(x: number, y: number): { x: number; y: number } {
    const r = this.canvas.getBoundingClientRect();
    const p = toScreen(this.renderer.cam, x, y);
    return { x: p.x + r.left, y: p.y + r.top };
  }
}
