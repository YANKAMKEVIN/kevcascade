/** Lecture seule de l'état du jeu pour le parcours automatisé (Playwright). Aucune triche possible : les tests jouent via l'interface. */
import { LEVELS } from '../core/levels';
import type { App } from './app';

export interface KevcascadeProbe {
  levels: string[];
  current(): { id: string; mode: string; outcome: string; placements: { kind: string; x: number; y: number; angle: number }[]; sparks: number; time: number; selected: number } | null;
  paused(): boolean;
  pixelRatio(): number;
  assetsReady(): boolean;
  screenOf(x: number, y: number): { x: number; y: number } | null;
  solution(id: string): { kind: string; x: number; y: number; angle: number }[];
  save(): unknown;
}

export function installTestHooks(app: App): void {
  const probe: KevcascadeProbe = {
    levels: LEVELS.map((l) => l.id),
    current: () =>
      app.play
        ? { id: app.play.level.id, mode: app.play.mode, outcome: app.play.sim.outcome, placements: app.play.placements.map((p) => ({ ...p })), sparks: app.play.sim.sparks, time: app.play.sim.time, selected: app.play.selected }
        : null,
    screenOf: (x, y) => app.play?.screenOf(x, y) ?? null,
    solution: (id) => [...(LEVELS.find((l) => l.id === id)?.solution ?? [])],
    save: () => app.save.get(),
    paused: () => app.isPaused,
    pixelRatio: () => app.renderer.pixelRatio,
    assetsReady: () => app.assets.ready,
  };
  (globalThis as unknown as { __kevcascade: KevcascadeProbe }).__kevcascade = probe;
}
