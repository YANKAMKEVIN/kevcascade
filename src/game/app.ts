/** Application : navigation entre écrans, boucle d'animation, sauvegarde et audio. */
import { Sfx } from '../audio/sfx';
import { levelById } from '../core/levels';
import { continueLevelId, nextLevelId } from '../core/progress';
import { SaveStore } from '../core/save/save';
import { browserStorage } from '../core/save/storage';
import { Assets, BACKGROUNDS, SPRITES } from '../render/assets';
import { Renderer } from '../render/renderer';
import { SaveAlert } from '../ui/save-alert';
import { mapScreen, settingsModal, titleScreen } from '../ui/screens';
import { watchVisibility } from './lifecycle';
import { Play } from './play';

const MUSIC_ROOT: Record<string, number> = { etabli: 220, jardin: 196, toits: 174.61 };

export class App {
  readonly save = new SaveStore(browserStorage());
  readonly sfx = new Sfx();
  readonly assets = new Assets();
  readonly renderer: Renderer;
  play: Play | null = null;
  private screen: HTMLElement | null = null;
  private last = 0;
  private paused = false;

  /** Boucle en pause (onglet caché) : lu par le parcours automatisé. */
  get isPaused(): boolean {
    return this.paused;
  }

  constructor(
    private readonly canvas: HTMLCanvasElement,
    private readonly ui: HTMLElement,
  ) {
    this.renderer = new Renderer(canvas, this.assets);
    const alert = new SaveAlert(ui);
    this.save.onWriteStatus = (ok) => alert.update(ok);
    const st = this.save.get().settings;
    this.sfx.sfxOn = st.sfx;
    this.sfx.setMusic(st.music);
    void this.assets.load([...SPRITES, ...BACKGROUNDS]);
    window.addEventListener('resize', () => this.resize());
    window.visualViewport?.addEventListener('resize', () => this.resize());
    watchVisibility(document, {
      pause: () => {
        this.paused = true;
        this.sfx.suspend();
      },
      resume: () => {
        this.paused = false;
        this.last = 0;
        this.sfx.resume();
      },
    });
    requestAnimationFrame((t) => this.loop(t));
  }

  start(): void {
    this.showTitle();
  }

  private loop(t: number): void {
    const dt = this.last ? Math.min(0.05, (t - this.last) / 1000) : 1 / 60;
    this.last = t;
    // Onglet caché : ni simulation ni rendu (certains navigateurs continuent d'appeler rAF à bas régime).
    if (this.play && !this.paused) {
      this.play.update(dt);
      this.renderer.monitor(dt);
    }
    requestAnimationFrame((n) => this.loop(n));
  }

  private resize(): void {
    const w = window.innerWidth;
    const hgt = window.innerHeight;
    const top = (this.ui.querySelector('.hud-top') as HTMLElement | null)?.getBoundingClientRect().bottom ?? 0;
    const tray = (this.ui.querySelector('.tray') as HTMLElement | null)?.getBoundingClientRect();
    const bottom = tray ? hgt - tray.top : 0;
    this.renderer.resize(w, hgt, top + 4, Math.max(0, bottom - 6));
  }

  private setScreen(el: HTMLElement | null): void {
    this.screen?.remove();
    this.screen = el;
    if (el) this.ui.append(el);
  }

  private endPlay(): void {
    this.play?.destroy();
    this.play = null;
    this.canvas.style.visibility = 'hidden';
  }

  showTitle(): void {
    this.endPlay();
    this.setScreen(
      titleScreen(this.save.get(), {
        play: () => this.openLevel(continueLevelId(this.save.get())),
        map: () => this.showMap(),
        settings: () => this.showSettings(),
      }),
    );
  }

  showMap(): void {
    this.sfx.unlock();
    this.endPlay();
    this.setScreen(mapScreen(this.save.get(), { back: () => this.showTitle(), open: (id) => this.openLevel(id) }));
  }

  showSettings(): void {
    const modal = settingsModal(this.save.get().settings, {
      change: (s) => {
        this.save.update((d) => {
          d.settings = s;
        });
        this.sfx.sfxOn = s.sfx;
        this.sfx.setMusic(s.music);
      },
      reset: () => {
        this.save.reset();
        modal.remove();
        this.showTitle();
      },
      close: () => modal.remove(),
    });
    this.ui.append(modal);
  }

  openLevel(id: string): void {
    const level = levelById(id);
    if (!level) return this.showMap();
    this.sfx.unlock();
    this.sfx.musicRoot = MUSIC_ROOT[level.world] ?? 220;
    this.endPlay();
    this.setScreen(null);
    this.canvas.style.visibility = 'visible';
    this.play = new Play(level, this.save, this.sfx, this.renderer, this.canvas, this.ui, {
      onExit: () => this.showMap(),
      onNext: (cur) => {
        const n = nextLevelId(cur);
        if (n) this.openLevel(n);
        else this.showMap();
      },
      onWin: () => undefined,
    });
    this.resize();
  }
}
