/** Chargement des illustrations (avec repli procédural tant qu'elles ne sont pas prêtes). */
export const SPRITES = [
  'bille', 'domino', 'caisse', 'planche', 'ressort', 'ventilateur', 'lanterne_off', 'lanterne_on',
  'bouton', 'petard', 'etincelle', 'poids', 'engrenage', 'porte',
] as const;
export const BACKGROUNDS = ['fond_etabli', 'fond_jardin', 'fond_toits', 'fond_titre'] as const;
export type AssetName = (typeof SPRITES)[number] | (typeof BACKGROUNDS)[number];

export class Assets {
  private images = new Map<AssetName, HTMLImageElement>();
  private loaded = new Set<AssetName>();
  private requested = 0;
  private settled = 0;

  /** Toutes les illustrations demandées ont fini de charger (ou échoué) : lu par les captures de référence. */
  get ready(): boolean {
    return this.settled === this.requested;
  }

  constructor(private readonly base = 'assets/') {}

  load(names: readonly AssetName[]): Promise<void> {
    if (typeof Image === 'undefined') return Promise.resolve();
    this.requested += names.length;
    return Promise.all(
      names.map(
        (n) =>
          new Promise<void>((resolve) => {
            const img = new Image();
            img.decoding = 'async';
            img.onload = () => {
              this.loaded.add(n);
              this.settled++;
              resolve();
            };
            img.onerror = () => {
              this.settled++;
              resolve();
            };
            img.src = `${this.base}${n}.webp`;
            this.images.set(n, img);
          }),
      ),
    ).then(() => undefined);
  }

  get(name: AssetName): HTMLImageElement | null {
    return this.loaded.has(name) ? (this.images.get(name) ?? null) : null;
  }

  url(name: AssetName): string {
    return `${this.base}${name}.webp`;
  }
}
