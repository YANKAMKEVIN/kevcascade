/** Outils partagés par les générateurs de fixtures. */

/** Générateur pseudo-aléatoire reproductible (mulberry32), identique en Kotlin. */
export function mulberry32(seed: number): () => number {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const view = new DataView(new ArrayBuffer(8));

/**
 * Empreinte FNV-1a 32 bits d'une suite de nombres, octet par octet (petit-boutiste) sur leur
 * représentation IEEE 754. `+ 0` ramène −0 à +0 : seules les vraies différences de valeur comptent.
 */
export class Empreinte {
  private h = 0x811c9dc5;

  ajoute(v: number): void {
    view.setFloat64(0, v + 0, true);
    for (let i = 0; i < 8; i++) {
      this.h ^= view.getUint8(i);
      this.h = Math.imul(this.h, 0x01000193);
    }
  }

  get hex(): string {
    return (this.h >>> 0).toString(16).padStart(8, '0');
  }
}

/** Représentation exacte d'un double : ses 64 bits en hexadécimal. */
export function bits(v: number): string {
  view.setFloat64(0, v);
  return view.getBigUint64(0).toString(16).padStart(16, '0');
}
