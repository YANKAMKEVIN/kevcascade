import { Vec2, type Body, type Contact, type World } from 'planck';
import { DEG, DIM, PHYS, rotate } from '../geometry';
import { buildWorld, DYNAMIC_KINDS } from '../physics/builder';
import type { LevelDef, Placement } from '../types';
import { WORLD_H, WORLD_W } from '../types';
import type { Actor, Outcome, SimEvent } from './actors';

const NO_EVENTS: readonly SimEvent[] = Object.freeze([]);

function speedOf(a: Actor): number {
  const v = a.body?.getLinearVelocity();
  return v ? Math.hypot(v.x, v.y) : 0;
}

export interface SimOptions {
  /** Petite perturbation de la gravité (tests de robustesse). */
  gravityScale?: number;
}

/**
 * Une tentative : le monde physique, les déclencheurs et le verdict.
 * Pur (aucun accès au DOM), déterministe à entrées égales, pas fixe de 1/60 s.
 */
export class Simulation {
  readonly world: World;
  readonly actors: Actor[];
  readonly level: LevelDef;
  outcome: Outcome = 'running';
  launched = false;
  time = 0;
  sparks = 0;
  readonly totalSparks: number;
  private events: SimEvent[] = [];
  private pending: (() => void)[] = [];
  private timers: { at: number; fn: () => void }[] = [];
  private fired = new Set<string>();
  private restTime = 0;
  private dominoHits = 0;
  private toppled = new Set<number>();

  constructor(level: LevelDef, placements: readonly Placement[], opts: SimOptions = {}) {
    this.level = level;
    const built = buildWorld(level, placements);
    this.world = built.world;
    this.actors = built.actors;
    this.totalSparks = this.actors.filter((a) => a.kind === 'spark').length;
    if (opts.gravityScale) this.world.setGravity(Vec2(0, PHYS.gravity * opts.gravityScale));
    this.world.on('begin-contact', (c) => this.onContact(c));
  }

  /** Lâche Lumi et réveille tous les objets mobiles. */
  launch(): void {
    if (this.launched) return;
    this.launched = true;
    for (const a of this.actors) {
      if (a.body && DYNAMIC_KINDS.has(a.kind) && !a.heldBy) this.makeDynamic(a);
    }
    this.events.push({ type: 'launch' });
  }

  /** Avance d'un pas fixe. Renvoie les événements produits pendant ce pas. */
  step(): readonly SimEvent[] {
    if (!this.launched || this.outcome !== 'running') return this.drain();
    this.applyFans();
    this.world.step(PHYS.dt, PHYS.velocityIters, PHYS.positionIters);
    this.time += PHYS.dt;
    for (const fn of this.pending.splice(0)) fn();
    this.runTimers();
    this.syncActors();
    this.checkLost();
    this.checkRest();
    if (this.outcome === 'running' && this.time >= PHYS.timeLimit) this.outcome = 'failed';
    return this.drain();
  }

  /** Simule jusqu'au verdict (ou maxSteps). Utilisé par les tests et le solveur. */
  run(maxSteps = Math.ceil(PHYS.timeLimit / PHYS.dt) + 10): Outcome {
    if (!this.launched) this.launch();
    for (let i = 0; i < maxSteps && this.outcome === 'running'; i++) this.step();
    return this.outcome;
  }

  mainBall(): Actor | undefined {
    return this.actors.find((a) => a.main);
  }

  private drain(): readonly SimEvent[] {
    // Pas sans événement (le cas courant) : on rend un tableau vide partagé, sans allocation.
    if (this.events.length === 0) return NO_EVENTS;
    const out = this.events;
    this.events = [];
    return out;
  }

  private makeDynamic(a: Actor): void {
    if (!a.body) return;
    a.body.setType('dynamic');
    a.body.setAwake(true);
  }

  private syncActors(): void {
    for (const a of this.actors) {
      if (!a.body || a.gone) continue;
      const p = a.body.getPosition();
      a.x = p.x;
      a.y = p.y;
      a.angle = a.body.getAngle() / DEG;
      if (a.kind === 'domino' && !this.toppled.has(a.uid) && Math.abs(a.body.getAngle()) > 0.35) {
        this.toppled.add(a.uid);
        this.events.push({ type: 'domino', x: a.x, y: a.y, index: this.dominoHits++ });
      }
    }
  }

  private applyFans(): void {
    const { reach, width, force } = DIM.fan;
    for (const fan of this.actors) {
      if (fan.kind !== 'fan' || !fan.on) continue;
      const dir = rotate(1, 0, fan.angle);
      for (let b: Body | null = this.world.getBodyList(); b; b = b.getNext()) {
        if (!b.isDynamic()) continue;
        const p = b.getPosition();
        const dx = p.x - fan.x;
        const dy = p.y - fan.y;
        const along = dx * dir.x + dy * dir.y;
        const across = Math.abs(-dx * dir.y + dy * dir.x);
        if (along < fan.w / 2 || along > reach || across > width / 2) continue;
        const fall = 1 - (along / reach) * 0.55;
        const f = force * fall * Math.min(b.getMass(), 1.2);
        b.applyForceToCenter(Vec2(dir.x * f, dir.y * f), true);
      }
    }
  }

  private onContact(c: Contact): void {
    const fa = c.getFixtureA();
    const fb = c.getFixtureB();
    const a = fa.getBody().getUserData() as Actor | null;
    const b = fb.getBody().getUserData() as Actor | null;
    if (!a || !b) return;
    this.handlePair(a, b, fa.isSensor() || fb.isSensor(), c);
    this.handlePair(b, a, fa.isSensor() || fb.isSensor(), c);
  }

  /** Réaction de `self` au contact de `other`. */
  private handlePair(self: Actor, other: Actor, sensor: boolean, c: Contact): void {
    const otherDynamic = other.body?.isDynamic() ?? false;
    switch (self.kind) {
      case 'goal':
        if (other.kind === 'ball' && !other.gone && this.outcome === 'running') {
          this.pending.push(() => this.capture(other, self));
        }
        return;
      case 'spark':
        if (other.kind === 'ball' && !self.gone) {
          self.gone = true;
          self.on = true;
          this.sparks++;
          this.events.push({ type: 'spark', x: self.x, y: self.y, count: this.sparks });
          this.pending.push(() => this.removeBody(self));
        }
        return;
      case 'button':
        if (sensor && otherDynamic && !self.on && self.id) {
          self.on = true;
          this.events.push({ type: 'button', x: self.x, y: self.y, id: self.id });
          const id = self.id;
          this.pending.push(() => this.fire(id));
        }
        return;
      case 'firecracker':
        if (!sensor && otherDynamic && !self.gone && !self.heldBy && speedOf(other) > 1) {
          this.pending.push(() => this.explode(self));
        }
        return;
      case 'spring':
      case 'plank':
      case 'fan':
      case 'wall':
      case 'gate':
      case 'seesaw':
      case 'crate':
      case 'weight':
      case 'domino':
        break;
      case 'ball':
        if (!sensor) this.reportImpact(self, other, c);
        return;
    }
    if (self.kind === 'spring' && other.kind === 'ball' && !sensor) this.pending.push(() => this.bounce(self, other));
  }

  private reportImpact(ball: Actor, other: Actor, c: Contact): void {
    const v = ball.body?.getLinearVelocity();
    if (!v) return;
    const speed = Math.hypot(v.x, v.y);
    if (speed < 1.2) return;
    const wm = c.getWorldManifold(null);
    const p = wm?.points[0] ?? { x: ball.x, y: ball.y };
    this.events.push({ type: 'impact', x: p.x, y: p.y, speed, kind: ball.kind, other: other.kind });
  }

  private bounce(spring: Actor, ball: Actor): void {
    const body = ball.body;
    if (!body || ball.gone) return;
    const n = rotate(0, -1, spring.angle);
    const v = body.getLinearVelocity();
    const along = v.x * n.x + v.y * n.y;
    const tangential = { x: v.x - along * n.x, y: v.y - along * n.y };
    const s = PHYS.springSpeed;
    body.setLinearVelocity(Vec2(tangential.x * 0.6 + n.x * s, tangential.y * 0.6 + n.y * s));
    this.events.push({ type: 'spring', x: spring.x, y: spring.y });
  }

  private capture(ball: Actor, goal: Actor): void {
    if (ball.gone || this.outcome !== 'running') return;
    goal.on = true;
    ball.gone = true;
    ball.x = goal.x;
    ball.y = goal.y;
    this.removeBody(ball);
    this.outcome = 'won';
    this.events.push({ type: 'goal', x: goal.x, y: goal.y });
  }

  private fire(id: string): void {
    if (this.fired.has(id)) return;
    this.fired.add(id);
    this.events.push({ type: 'trigger', id });
    for (const a of this.actors) {
      if (a.heldBy !== id) continue;
      a.heldBy = undefined;
      switch (a.kind) {
        case 'gate':
          a.on = true;
          this.removeBody(a);
          this.events.push({ type: 'gate', x: a.x, y: a.y });
          break;
        case 'fan':
          a.on = true;
          break;
        case 'firecracker':
          a.on = true;
          this.timers.push({ at: this.time + PHYS.fuse, fn: () => this.explode(a) });
          break;
        default:
          this.makeDynamic(a);
          this.events.push({ type: 'release', x: a.x, y: a.y });
      }
    }
  }

  private runTimers(): void {
    if (this.timers.length === 0) return;
    const due = this.timers.filter((t) => t.at <= this.time + 1e-9);
    if (due.length === 0) return;
    this.timers = this.timers.filter((t) => t.at > this.time + 1e-9);
    for (const t of due) t.fn();
  }

  private explode(fc: Actor): void {
    if (fc.gone) return;
    fc.gone = true;
    fc.on = true;
    this.removeBody(fc);
    const { radius, impulse } = DIM.firecracker;
    for (const a of this.actors) {
      const b = a.body;
      if (!b || a.gone || a === fc) continue;
      if (a.heldBy === undefined && DYNAMIC_KINDS.has(a.kind) && !b.isDynamic() && this.launched) this.makeDynamic(a);
      if (!b.isDynamic()) continue;
      const p = b.getPosition();
      const dx = p.x - fc.x;
      const dy = p.y - fc.y;
      const d = Math.hypot(dx, dy);
      if (d > radius || d < 1e-6) continue;
      const k = impulse * (1 - d / radius) * Math.min(b.getMass(), 2);
      b.applyLinearImpulse(Vec2((dx / d) * k, (dy / d) * k), b.getWorldCenter(), true);
    }
    this.events.push({ type: 'explode', x: fc.x, y: fc.y });
    if (fc.id) {
      const id = fc.id;
      this.pending.push(() => this.fire(id));
    }
  }

  private removeBody(a: Actor): void {
    if (!a.body) return;
    this.world.destroyBody(a.body);
    a.body = null;
  }

  private checkLost(): void {
    for (const a of this.actors) {
      if (a.kind !== 'ball' || a.gone || !a.body) continue;
      if (a.y > WORLD_H + 2 || a.x < -2 || a.x > WORLD_W + 2) {
        a.gone = true;
        this.removeBody(a);
        this.events.push({ type: 'lost', x: a.x, y: Math.min(a.y, WORLD_H) });
      }
    }
  }

  /** Échec quand plus rien ne bouge (ou plus aucune bille en jeu). */
  private checkRest(): void {
    if (this.outcome !== 'running') return;
    let ballsLeft = 0;
    let fanPushing = false;
    for (const a of this.actors) {
      if (a.kind === 'ball' && !a.gone) ballsLeft++;
      else if (a.kind === 'fan' && a.on) fanPushing = true;
    }
    if (ballsLeft === 0) {
      this.outcome = 'failed';
      return;
    }
    let moving = false;
    for (let b: Body | null = this.world.getBodyList(); b; b = b.getNext()) {
      if (b.isDynamic() && b.isAwake() && b.getLinearVelocity().lengthSquared() > 0.0025) {
        moving = true;
        break;
      }
    }
    if (this.timers.length > 0) moving = true;
    this.restTime = moving ? 0 : this.restTime + PHYS.dt;
    if (this.restTime >= PHYS.restDelay * (fanPushing ? 1.5 : 1)) this.outcome = 'failed';
  }
}
