/**
 * Scènes physiques aléatoires jouées par planck.js : le module Kotlin `kit:physics` doit
 * reproduire chaque pas au bit près (positions, angles, vitesses, contacts commencés).
 */
import { Box, Circle, RevoluteJoint, Vec2, World, type Body } from 'planck';
import { Empreinte, bits, mulberry32 } from './commun';

type Forme =
  | { forme: 'boite'; hx: number; hy: number; cx?: number; cy?: number; angle?: number }
  | { forme: 'cercle'; r: number; cx?: number; cy?: number };

interface FixtureDesc {
  shape: Forme;
  friction: number;
  restitution: number;
  density: number;
  sensor: boolean;
}

interface CorpsDesc {
  type: 'static' | 'dynamic';
  x: number;
  y: number;
  angle: number;
  bullet: boolean;
  linearDamping: number;
  angularDamping: number;
  fixtures: FixtureDesc[];
}

type Action =
  | { pas: number; op: 'dynamique'; corps: number }
  | { pas: number; op: 'force' | 'impulsion' | 'vitesse'; corps: number; x: number; y: number }
  | { pas: number; op: 'detruit'; corps: number };

interface Scene {
  gravite: number;
  pas: number;
  corps: CorpsDesc[];
  pivots: { a: number; b: number; x: number; y: number }[];
  actions: Action[];
}

const r2 = (v: number): number => Math.round(v * 100) / 100;

function sceneAleatoire(seed: number): Scene {
  const rng = mulberry32(seed);
  const entre = (a: number, b: number): number => r2(a + (b - a) * rng());
  const corps: CorpsDesc[] = [];
  const bois = (): Omit<FixtureDesc, 'shape'> => ({ friction: 0.5, restitution: 0.1, density: 0, sensor: false });
  const statique = (x: number, y: number, w: number, h: number, angle: number): number => {
    corps.push({ type: 'static', x, y, angle, bullet: false, linearDamping: 0, angularDamping: 0, fixtures: [{ shape: { forme: 'boite', hx: w / 2, hy: h / 2 }, ...bois() }] });
    return corps.length - 1;
  };
  statique(5, 14.75, 10, 0.3, 0);
  statique(-0.5, 8, 1, 48, 0);
  statique(10.5, 8, 1, 48, 0);
  const rampes = 2 + Math.floor(rng() * 3);
  for (let i = 0; i < rampes; i++) statique(entre(1.5, 8.5), entre(3, 12), entre(2, 5), 0.3, entre(-0.7, 0.7));
  const lances: number[] = [];
  const mobiles = 4 + Math.floor(rng() * 9);
  for (let i = 0; i < mobiles; i++) {
    const cercle = rng() < 0.45;
    const direct = rng() < 0.3;
    const shape: Forme = cercle
      ? rng() < 0.2
        ? { forme: 'cercle', r: entre(0.2, 0.45), cx: entre(-0.1, 0.1), cy: entre(-0.1, 0.1) }
        : { forme: 'cercle', r: entre(0.2, 0.45) }
      : rng() < 0.2
        ? { forme: 'boite', hx: entre(0.1, 0.6), hy: entre(0.1, 0.6), cx: entre(-0.2, 0.2), cy: entre(-0.2, 0.2), angle: entre(-1, 1) }
        : { forme: 'boite', hx: entre(0.1, 0.6), hy: entre(0.1, 0.6) };
    corps.push({
      type: direct ? 'dynamic' : 'static',
      x: entre(0.6, 9.4),
      y: entre(0.5, 10),
      angle: cercle ? 0 : entre(-0.6, 0.6),
      bullet: cercle && rng() < 0.6,
      linearDamping: cercle ? 0.04 : 0,
      angularDamping: cercle ? 0.8 : 0,
      fixtures: [{ shape, friction: entre(0.2, 0.6), restitution: entre(0, 0.3), density: entre(0.4, 6), sensor: false }],
    });
    if (!direct) lances.push(corps.length - 1);
  }
  // Capteurs (lanterne, étincelles, bouton) : ils signalent un contact sans le résoudre.
  const capteurs = Math.floor(rng() * 3);
  for (let i = 0; i < capteurs; i++) {
    corps.push({
      type: 'static', x: entre(1, 9), y: entre(4, 14), angle: 0, bullet: false, linearDamping: 0, angularDamping: 0,
      fixtures: [{ shape: { forme: 'cercle', r: entre(0.3, 0.6) }, friction: 0.2, restitution: 0, density: 0, sensor: true }],
    });
  }
  const pivots: Scene['pivots'] = [];
  if (rng() < 0.5) {
    const x = entre(2, 8);
    const y = entre(6, 12);
    const ancre = statique(x, y, 0.1, 0.1, 0);
    corps[ancre]!.fixtures = [];
    corps.push({
      type: 'static', x, y, angle: entre(-0.3, 0.3), bullet: false, linearDamping: 0, angularDamping: 0,
      fixtures: [
        { shape: { forme: 'boite', hx: entre(1, 2), hy: 0.11 }, friction: 0.5, restitution: 0.1, density: 1, sensor: false },
        { shape: { forme: 'boite', hx: 0.3, hy: 0.1, cx: 0, cy: -0.2 }, friction: 0.2, restitution: 0, density: 0, sensor: true },
      ],
    });
    lances.push(corps.length - 1);
    pivots.push({ a: ancre, b: corps.length - 1, x, y });
  }
  const pas = 420;
  const actions: Action[] = lances.map((c) => ({ pas: 0, op: 'dynamique', corps: c }));
  const nbActions = 3 + Math.floor(rng() * 6);
  for (let i = 0; i < nbActions; i++) {
    const p = Math.floor(rng() * (pas - 20));
    const c = 3 + rampes + Math.floor(rng() * mobiles);
    const t = rng();
    if (t < 0.4) {
      const fx = entre(-30, 30);
      const fy = entre(-40, 10);
      for (let k = 0; k < 30; k++) actions.push({ pas: p + k, op: 'force', corps: c, x: fx, y: fy });
    } else if (t < 0.6) actions.push({ pas: p, op: 'impulsion', corps: c, x: entre(-8, 8), y: entre(-8, 4) });
    else if (t < 0.8) actions.push({ pas: p, op: 'vitesse', corps: c, x: entre(-10, 10), y: entre(-12.5, 5) });
    else actions.push({ pas: p, op: 'detruit', corps: rng() < 0.5 ? c : 3 + Math.floor(rng() * rampes) });
  }
  actions.sort((a, b) => a.pas - b.pas);
  return { gravite: 10, pas, corps, pivots, actions };
}

function forme(f: Forme): Box | Circle {
  if (f.forme === 'cercle') return f.cx === undefined ? new Circle(f.r) : new Circle(Vec2(f.cx, f.cy ?? 0), f.r);
  return f.cx === undefined ? new Box(f.hx, f.hy) : new Box(f.hx, f.hy, Vec2(f.cx, f.cy ?? 0), f.angle ?? 0);
}

/** Joue une scène et relève ce que la version Kotlin doit retrouver. */
export function jouer(scene: Scene) {
  const world = new World({ gravity: Vec2(0, scene.gravite) });
  const bodies: (Body | null)[] = scene.corps.map((c, i) => {
    const b = world.createBody({
      type: c.type, position: Vec2(c.x, c.y), angle: c.angle, bullet: c.bullet,
      linearDamping: c.linearDamping, angularDamping: c.angularDamping,
    });
    for (const f of c.fixtures) {
      b.createFixture(forme(f.shape), { friction: f.friction, restitution: f.restitution, density: f.density, isSensor: f.sensor });
    }
    b.setUserData(i);
    return b;
  });
  for (const p of scene.pivots) world.createJoint(new RevoluteJoint({}, bodies[p.a]!, bodies[p.b]!, Vec2(p.x, p.y)));
  const contacts: number[][] = [];
  let pasCourant = 0;
  world.on('begin-contact', (c) => {
    const a = c.getFixtureA().getBody().getUserData() as number;
    const b = c.getFixtureB().getBody().getUserData() as number;
    const wm = c.getWorldManifold(null);
    contacts.push([pasCourant, a, b, wm ? wm.pointCount ?? wm.points.length : 0]);
  });
  const reperes: { pas: number; empreinte: string }[] = [];
  let next = 0;
  for (let s = 0; s < scene.pas; s++) {
    pasCourant = s;
    while (next < scene.actions.length && scene.actions[next]!.pas === s) {
      const a = scene.actions[next++]!;
      const b = bodies[a.corps];
      if (!b) continue;
      switch (a.op) {
        case 'dynamique':
          b.setType('dynamic');
          b.setAwake(true);
          break;
        case 'force':
          b.applyForceToCenter(Vec2(a.x, a.y), true);
          break;
        case 'impulsion':
          b.applyLinearImpulse(Vec2(a.x, a.y), b.getWorldCenter(), true);
          break;
        case 'vitesse':
          b.setLinearVelocity(Vec2(a.x, a.y));
          break;
        case 'detruit':
          world.destroyBody(b);
          bodies[a.corps] = null;
          break;
      }
    }
    world.step(1 / 60, 8, 3);
    const e = new Empreinte();
    for (const b of bodies) {
      if (!b) continue;
      const p = b.getPosition();
      const v = b.getLinearVelocity();
      e.ajoute(p.x);
      e.ajoute(p.y);
      e.ajoute(b.getAngle());
      e.ajoute(v.x);
      e.ajoute(v.y);
      e.ajoute(b.getAngularVelocity());
      e.ajoute(b.isAwake() ? 1 : 0);
    }
    if (s % 5 === 4 || s < 5) reperes.push({ pas: s, empreinte: e.hex });
  }
  const final = bodies.map((b) => (b ? [bits(b.getPosition().x), bits(b.getPosition().y), bits(b.getAngle())] : null));
  return { contacts, reperes, final };
}

export function physiqueFixture() {
  const scenes = [];
  for (let i = 0; i < 40; i++) {
    const scene = sceneAleatoire(9000 + i);
    scenes.push({ ...scene, attendu: jouer(scene) });
  }
  return { scenes };
}
