/**
 * Sons 100 % synthétisés (WebAudio) : aucun fichier à charger, idéal sur mobile.
 * Les dominos jouent une gamme pentatonique montante : la réaction en chaîne devient une mélodie.
 */
import type { SimEvent } from '../core/sim/actors';

const PENTA = [0, 2, 4, 7, 9];

export function noteFreq(base: number, step: number): number {
  const oct = Math.floor(step / PENTA.length);
  const deg = PENTA[((step % PENTA.length) + PENTA.length) % PENTA.length]!;
  return base * Math.pow(2, oct + deg / 12);
}

export class Sfx {
  private ac: AudioContext | null = null;
  private master: GainNode | null = null;
  private musicGain: GainNode | null = null;
  private noise: AudioBuffer | null = null;
  private musicTimer: ReturnType<typeof setInterval> | null = null;
  private musicStep = 0;
  private lastImpact = 0;
  sfxOn = true;
  musicOn = true;
  musicRoot = 220;

  /** À appeler sur un geste utilisateur (contrainte des navigateurs mobiles). */
  unlock(): void {
    if (this.ac) {
      void this.ac.resume();
      return;
    }
    const AC = globalThis.AudioContext ?? (globalThis as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
    if (!AC) return;
    this.ac = new AC();
    this.master = this.ac.createGain();
    this.master.gain.value = 0.7;
    const comp = this.ac.createDynamicsCompressor();
    this.master.connect(comp).connect(this.ac.destination);
    this.musicGain = this.ac.createGain();
    this.musicGain.gain.value = this.musicOn ? 0.16 : 0;
    this.musicGain.connect(this.master);
    const len = this.ac.sampleRate * 0.5;
    this.noise = this.ac.createBuffer(1, len, this.ac.sampleRate);
    const d = this.noise.getChannelData(0);
    for (let i = 0; i < len; i++) d[i] = Math.random() * 2 - 1;
    this.startMusic();
  }

  /** Onglet caché : on coupe l'horloge audio (la musique et les sons s'arrêtent net). */
  suspend(): void {
    if (this.ac && this.ac.state === 'running') void this.ac.suspend();
  }

  /** Retour au premier plan : on reprend seulement si l'audio avait déjà été débloqué. */
  resume(): void {
    if (this.ac && this.ac.state === 'suspended') void this.ac.resume();
  }

  setMusic(on: boolean): void {
    this.musicOn = on;
    if (this.musicGain && this.ac) this.musicGain.gain.setTargetAtTime(on ? 0.16 : 0, this.ac.currentTime, 0.3);
  }

  private tone(freq: number, dur: number, opts: { type?: OscillatorType; vol?: number; slide?: number; delay?: number; out?: AudioNode } = {}): void {
    if (!this.ac || !this.master) return;
    const t = this.ac.currentTime + (opts.delay ?? 0);
    const o = this.ac.createOscillator();
    const g = this.ac.createGain();
    o.type = opts.type ?? 'sine';
    o.frequency.setValueAtTime(freq, t);
    if (opts.slide) o.frequency.exponentialRampToValueAtTime(Math.max(30, freq * opts.slide), t + dur);
    g.gain.setValueAtTime(0.0001, t);
    g.gain.exponentialRampToValueAtTime(opts.vol ?? 0.2, t + 0.008);
    g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
    o.connect(g).connect(opts.out ?? this.master);
    o.start(t);
    o.stop(t + dur + 0.05);
  }

  private burst(dur: number, freq: number, q: number, vol: number, type: BiquadFilterType = 'bandpass'): void {
    if (!this.ac || !this.master || !this.noise) return;
    const t = this.ac.currentTime;
    const src = this.ac.createBufferSource();
    src.buffer = this.noise;
    const f = this.ac.createBiquadFilter();
    f.type = type;
    f.frequency.value = freq;
    f.Q.value = q;
    const g = this.ac.createGain();
    g.gain.setValueAtTime(vol, t);
    g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
    src.connect(f).connect(g).connect(this.master);
    src.start(t);
    src.stop(t + dur + 0.05);
  }

  ui(kind: 'tap' | 'place' | 'rotate' | 'remove' | 'error' | 'launch'): void {
    if (!this.sfxOn) return;
    switch (kind) {
      case 'tap':
        return this.tone(880, 0.08, { type: 'triangle', vol: 0.08 });
      case 'place':
        this.burst(0.06, 1800, 3, 0.25);
        return this.tone(330, 0.12, { type: 'triangle', vol: 0.12 });
      case 'rotate':
        return this.burst(0.04, 3200, 6, 0.18);
      case 'remove':
        return this.tone(500, 0.15, { type: 'triangle', vol: 0.1, slide: 0.5 });
      case 'error':
        return this.tone(160, 0.18, { type: 'square', vol: 0.06, slide: 0.8 });
      case 'launch':
        this.tone(noteFreq(this.musicRoot, 5), 0.25, { type: 'triangle', vol: 0.12 });
        return this.tone(noteFreq(this.musicRoot, 7), 0.3, { type: 'triangle', vol: 0.12, delay: 0.08 });
    }
  }

  play(events: readonly SimEvent[]): void {
    if (!this.sfxOn || !this.ac) return;
    for (const e of events) {
      switch (e.type) {
        case 'impact': {
          const now = this.ac.currentTime;
          if (now - this.lastImpact < 0.04) break;
          this.lastImpact = now;
          const v = Math.min(0.5, e.speed / 18);
          this.burst(0.07, e.other === 'wall' || e.other === 'plank' ? 900 : 1500, 2.5, v);
          break;
        }
        case 'domino':
          this.burst(0.05, 2400, 4, 0.25);
          this.tone(noteFreq(this.musicRoot * 2, e.index), 0.35, { type: 'triangle', vol: 0.13 });
          break;
        case 'button':
          this.tone(660, 0.07, { type: 'square', vol: 0.06 });
          this.tone(990, 0.12, { type: 'square', vol: 0.06, delay: 0.07 });
          break;
        case 'gate':
          this.tone(110, 0.4, { type: 'sawtooth', vol: 0.08, slide: 0.6 });
          this.burst(0.25, 400, 1, 0.2);
          break;
        case 'release':
          this.tone(noteFreq(this.musicRoot, 9), 0.4, { type: 'sine', vol: 0.15 });
          break;
        case 'explode':
          this.burst(0.7, 180, 0.7, 0.9, 'lowpass');
          this.tone(70, 0.6, { type: 'sine', vol: 0.5, slide: 0.4 });
          break;
        case 'spring':
          this.tone(220, 0.35, { type: 'sine', vol: 0.22, slide: 2.6 });
          break;
        case 'spark':
          this.tone(noteFreq(this.musicRoot * 4, e.count * 2), 0.6, { type: 'sine', vol: 0.16 });
          this.tone(noteFreq(this.musicRoot * 4, e.count * 2 + 2), 0.6, { type: 'sine', vol: 0.1, delay: 0.06 });
          break;
        case 'goal':
          [0, 2, 4, 5, 7].forEach((s, i) => this.tone(noteFreq(this.musicRoot * 2, s), 0.9, { type: 'triangle', vol: 0.14, delay: i * 0.09 }));
          break;
        case 'lost':
          this.tone(300, 0.5, { type: 'sine', vol: 0.1, slide: 0.4 });
          break;
        default:
          break;
      }
    }
  }

  /** Petite boîte à musique générative, douce, dans la gamme du monde. */
  private startMusic(): void {
    if (this.musicTimer) return;
    const pattern = [0, 4, 7, 9, 7, 4, 2, 5, 9, 7, 5, 2];
    this.musicTimer = setInterval(() => {
      if (!this.ac || !this.musicGain || !this.musicOn || this.ac.state !== 'running') return;
      const i = this.musicStep++;
      const step = pattern[i % pattern.length]!;
      const phrase = Math.floor(i / pattern.length) % 4;
      this.tone(noteFreq(this.musicRoot, step + (phrase === 2 ? 2 : 0)), 1.6, { type: 'sine', vol: 0.5, out: this.musicGain });
      if (i % 6 === 0) this.tone(noteFreq(this.musicRoot / 2, phrase), 3.4, { type: 'triangle', vol: 0.35, out: this.musicGain });
    }, 420);
  }
}
