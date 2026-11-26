import { Box, Circle, RevoluteJoint, Vec2, World, type Body } from 'planck';
import { DEG, DIM, PHYS, pieceSize, rotate } from '../geometry';
import type { Actor } from '../sim/actors';
import type { EntityDef, LevelDef, Placement } from '../types';
import { WORLD_H, WORLD_W } from '../types';

export interface Built {
  world: World;
  actors: Actor[];
}

const MAT = {
  wood: { friction: 0.5, restitution: 0.1 },
  ball: { friction: 0.3, restitution: 0.25, density: 2.2 },
  domino: { friction: 0.45, restitution: 0.05, density: 1.4 },
  crate: { friction: 0.3, restitution: 0.05, density: 0.5 },
  weight: { friction: 0.6, restitution: 0.0, density: 6 },
} as const;

let uidCounter = 0;

function mkActor(partial: Partial<Actor> & Pick<Actor, 'kind' | 'x' | 'y'>): Actor {
  return {
    uid: ++uidCounter,
    id: undefined,
    placed: false,
    w: 0,
    h: 0,
    r: 0,
    angle: 0,
    body: null,
    heldBy: undefined,
    on: false,
    gone: false,
    main: false,
    ...partial,
  };
}

function staticBox(world: World, x: number, y: number, w: number, h: number, angle: number, sensor = false): Body {
  const b = world.createBody({ type: 'static', position: Vec2(x, y), angle: angle * DEG });
  b.createFixture(new Box(w / 2, h / 2), { ...MAT.wood, isSensor: sensor });
  return b;
}

/** Construit le monde physique d'une tentative à partir du niveau et des pièces posées. */
export function buildWorld(level: LevelDef, placements: readonly Placement[]): Built {
  uidCounter = 0;
  const world = new World({ gravity: Vec2(0, PHYS.gravity) });
  const actors: Actor[] = [];
  let mainChosen = level.entities.some((e) => e.type === 'ball' && e.main);

  for (const e of level.entities) {
    const a = buildEntity(world, e);
    if (e.type === 'ball' && (e.main || !mainChosen) && !e.heldBy) {
      a.main = true;
      mainChosen = true;
    }
    actors.push(a);
  }
  for (const p of placements) actors.push(buildPiece(world, p));

  // Bords du monde : murs latéraux invisibles (le bas est ouvert : la bille est perdue).
  staticBox(world, -0.5, WORLD_H / 2, 1, WORLD_H * 3, 0);
  staticBox(world, WORLD_W + 0.5, WORLD_H / 2, 1, WORLD_H * 3, 0);

  for (const a of actors) a.body?.setUserData(a);
  return { world, actors };
}

function buildPiece(world: World, p: Placement): Actor {
  const { w, h } = pieceSize(p.kind);
  const body = staticBox(world, p.x, p.y, w, h, p.angle);
  return mkActor({ kind: p.kind, x: p.x, y: p.y, angle: p.angle, w, h, body, placed: true, on: true });
}

function buildEntity(world: World, e: EntityDef): Actor {
  const angle = 'angle' in e && e.angle !== undefined ? e.angle : 0;
  switch (e.type) {
    case 'wall': {
      const body = staticBox(world, e.x, e.y, e.w, e.h, angle);
      return mkActor({ kind: 'wall', id: e.id, x: e.x, y: e.y, w: e.w, h: e.h, angle, body });
    }
    case 'ball': {
      const body = world.createBody({ type: 'static', position: Vec2(e.x, e.y), bullet: true, angularDamping: 0.8, linearDamping: 0.04 });
      body.createFixture(new Circle(DIM.ballR), MAT.ball);
      return mkActor({ kind: 'ball', id: e.id, x: e.x, y: e.y, r: DIM.ballR, body, heldBy: e.heldBy });
    }
    case 'domino': {
      const { w, h } = DIM.domino;
      const off = rotate(0, -h / 2, angle);
      const body = world.createBody({ type: 'static', position: Vec2(e.x + off.x, e.y + off.y), angle: angle * DEG });
      body.createFixture(new Box(w / 2, h / 2), MAT.domino);
      return mkActor({ kind: 'domino', id: e.id, x: e.x + off.x, y: e.y + off.y, w, h, angle, body });
    }
    case 'crate': {
      const s = e.size ?? DIM.crate;
      const body = world.createBody({ type: 'static', position: Vec2(e.x, e.y) });
      body.createFixture(new Box(s / 2, s / 2), MAT.crate);
      return mkActor({ kind: 'crate', id: e.id, x: e.x, y: e.y, w: s, h: s, body });
    }
    case 'weight': {
      const { w, h } = DIM.weight;
      const body = world.createBody({ type: 'static', position: Vec2(e.x, e.y) });
      body.createFixture(new Box(w / 2, h / 2), MAT.weight);
      return mkActor({ kind: 'weight', id: e.id, x: e.x, y: e.y, w, h, body, heldBy: e.heldBy });
    }
    case 'seesaw': {
      const h = 0.22;
      const anchor = world.createBody({ type: 'static', position: Vec2(e.x, e.y) });
      const body = world.createBody({ type: 'static', position: Vec2(e.x, e.y), angle: angle * DEG });
      body.createFixture(new Box(e.length / 2, h / 2), { ...MAT.wood, density: 1 });
      world.createJoint(new RevoluteJoint({}, anchor, body, Vec2(e.x, e.y)));
      return mkActor({ kind: 'seesaw', id: e.id, x: e.x, y: e.y, w: e.length, h, angle, body, pivotX: e.x, pivotY: e.y });
    }
    case 'spring': {
      const { w, h } = DIM.spring;
      const body = staticBox(world, e.x, e.y, w, h, angle);
      return mkActor({ kind: 'spring', id: e.id, x: e.x, y: e.y, w, h, angle, body, on: true });
    }
    case 'fan': {
      const { w, h } = DIM.fan;
      const body = staticBox(world, e.x, e.y, w, h, angle);
      return mkActor({ kind: 'fan', id: e.id, x: e.x, y: e.y, w, h, angle, body, heldBy: e.heldBy, on: !e.heldBy });
    }
    case 'button': {
      const { w, h } = DIM.button;
      const body = world.createBody({ type: 'static', position: Vec2(e.x, e.y), angle: angle * DEG });
      body.createFixture(new Box(w / 2, h / 2), MAT.wood);
      const up = rotate(0, -h / 2 - 0.08, angle);
      body.createFixture(new Box(w / 2 - 0.1, 0.1, Vec2(up.x, up.y)), { isSensor: true });
      return mkActor({ kind: 'button', id: e.id, x: e.x, y: e.y, w, h, angle, body });
    }
    case 'gate': {
      const body = staticBox(world, e.x, e.y, e.w, e.h, 0);
      return mkActor({ kind: 'gate', id: e.id, x: e.x, y: e.y, w: e.w, h: e.h, body, heldBy: e.heldBy });
    }
    case 'firecracker': {
      const { w, h } = DIM.firecracker;
      const body = staticBox(world, e.x, e.y, w, h, 0);
      return mkActor({ kind: 'firecracker', id: e.id, x: e.x, y: e.y, w, h, body, heldBy: e.heldBy });
    }
    case 'goal': {
      const body = world.createBody({ type: 'static', position: Vec2(e.x, e.y) });
      body.createFixture(new Circle(DIM.goalR), { isSensor: true });
      return mkActor({ kind: 'goal', id: e.id, x: e.x, y: e.y, r: DIM.goalR, body });
    }
    case 'spark': {
      const body = world.createBody({ type: 'static', position: Vec2(e.x, e.y) });
      body.createFixture(new Circle(DIM.sparkR), { isSensor: true });
      return mkActor({ kind: 'spark', id: e.id, x: e.x, y: e.y, r: DIM.sparkR, body });
    }
  }
}

/** Ce qui devient dynamique au lancement (sauf objets suspendus). */
export const DYNAMIC_KINDS = new Set(['ball', 'domino', 'crate', 'weight', 'seesaw']);
