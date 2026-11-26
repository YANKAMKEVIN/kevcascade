/** Système de particules sans allocation en régime établi (pool fixe) : pensé pour le mobile. */
export interface Particle {
  alive: boolean;
  x: number;
  y: number;
  vx: number;
  vy: number;
  life: number;
  max: number;
  size: number;
  color: string;
  gravity: number;
  kind: 'dot' | 'spark' | 'ring' | 'smoke';
}

export class Particles {
  readonly pool: Particle[];
  private cursor = 0;
  private rnd: () => number;

  constructor(capacity = 600, rnd: () => number = Math.random) {
    this.rnd = rnd;
    this.pool = Array.from({ length: capacity }, () => ({
      alive: false, x: 0, y: 0, vx: 0, vy: 0, life: 0, max: 1, size: 1, color: '#fff', gravity: 0, kind: 'dot' as const,
    }));
  }

  get count(): number {
    let n = 0;
    for (const p of this.pool) if (p.alive) n++;
    return n;
  }

  emit(x: number, y: number, opts: { n: number; speed: number; life: number; size: number; color: string; gravity?: number; kind?: Particle['kind']; spread?: number; dir?: number }): void {
    const spread = opts.spread ?? Math.PI * 2;
    const dir = opts.dir ?? 0;
    for (let i = 0; i < opts.n; i++) {
      const p = this.pool[this.cursor]!;
      this.cursor = (this.cursor + 1) % this.pool.length;
      const a = dir + (this.rnd() - 0.5) * spread;
      const s = opts.speed * (0.35 + this.rnd() * 0.65);
      p.alive = true;
      p.x = x;
      p.y = y;
      p.vx = Math.cos(a) * s;
      p.vy = Math.sin(a) * s;
      p.max = opts.life * (0.6 + this.rnd() * 0.4);
      p.life = p.max;
      p.size = opts.size * (0.6 + this.rnd() * 0.6);
      p.color = opts.color;
      p.gravity = opts.gravity ?? 0;
      p.kind = opts.kind ?? 'dot';
    }
  }

  update(dt: number): void {
    for (const p of this.pool) {
      if (!p.alive) continue;
      p.life -= dt;
      if (p.life <= 0) {
        p.alive = false;
        continue;
      }
      p.vy += p.gravity * dt;
      const drag = p.kind === 'smoke' ? 0.9 : 0.98;
      p.vx *= drag;
      p.vy *= drag;
      p.x += p.vx * dt;
      p.y += p.vy * dt;
    }
  }

  clear(): void {
    for (const p of this.pool) p.alive = false;
  }
}
