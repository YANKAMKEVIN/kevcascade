package dev.kevin.kevcascade.domain.sim

import dev.kevin.kevcascade.domain.model.DEG
import dev.kevin.kevcascade.domain.model.Dim
import dev.kevin.kevcascade.domain.model.EntityDef
import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.Phys
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.WORLD_H
import dev.kevin.kevcascade.domain.model.WORLD_W
import dev.kevin.kevcascade.domain.model.pieceSize
import dev.kevin.kevcascade.domain.model.rotate
import dev.kevin.kit.physics.Body
import dev.kevin.kit.physics.BodyDef
import dev.kevin.kit.physics.BodyType
import dev.kevin.kit.physics.CircleShape
import dev.kevin.kit.physics.FixtureDef
import dev.kevin.kit.physics.PolygonShape
import dev.kevin.kit.physics.RevoluteJoint
import dev.kevin.kit.physics.Vec2
import dev.kevin.kit.physics.World

/** Matériaux (frottement, rebond, densité), comme le jeu web. */
private object Mat {
    val wood = FixtureDef(friction = 0.5, restitution = 0.1)
    val ball = FixtureDef(friction = 0.3, restitution = 0.25, density = 2.2)
    val domino = FixtureDef(friction = 0.45, restitution = 0.05, density = 1.4)
    val crate = FixtureDef(friction = 0.3, restitution = 0.05, density = 0.5)
    val weight = FixtureDef(friction = 0.6, restitution = 0.0, density = 6.0)
    val seesaw = wood.copy(density = 1.0)
    val sensor = FixtureDef(isSensor = true)
}

private const val BALL_ANGULAR_DAMPING = 0.8
private const val BALL_LINEAR_DAMPING = 0.04
private const val BUTTON_SENSOR_INSET = 0.1
private const val BUTTON_SENSOR_HALF_H = 0.1
private const val BUTTON_SENSOR_LIFT = 0.08
private const val SIDE_WALL_HEIGHT = 3

/** Ce qui devient dynamique au lancement (sauf objets suspendus). */
internal val DYNAMIC_KINDS = setOf(ActorKind.BALL, ActorKind.DOMINO, ActorKind.CRATE, ActorKind.WEIGHT, ActorKind.SEESAW)

internal class Built(
    val world: World,
    val actors: List<Actor>,
)

/** Construit le monde physique d'une tentative, dans le même ordre que le jeu web (l'ordre compte pour la physique). */
internal class WorldBuilder private constructor(
    private val world: World,
) {
    private var uid = 0

    private fun staticBox(
        x: Double,
        y: Double,
        w: Double,
        h: Double,
        angle: Double,
        sensor: Boolean = false,
    ): Body {
        val b = world.createBody(BodyDef(type = BodyType.STATIC, position = Vec2(x, y), angle = angle * DEG))
        b.createFixture(PolygonShape.box(w / 2, h / 2), Mat.wood.copy(isSensor = sensor))
        return b
    }

    private fun actor(
        kind: ActorKind,
        x: Double,
        y: Double,
        body: Body?,
        id: String? = null,
        w: Double = 0.0,
        h: Double = 0.0,
        r: Double = 0.0,
        angle: Double = 0.0,
        heldBy: String? = null,
        on: Boolean = false,
        placed: Boolean = false,
        pivot: Boolean = false,
    ): Actor = Actor(++uid, kind, id, placed, w, h, r, x, y, angle, body, heldBy, on, if (pivot) x else null, if (pivot) y else null)

    private fun piece(p: Placement): Actor {
        val s = pieceSize(p.kind)
        val body = staticBox(p.x, p.y, s.w, s.h, p.angle)
        return actor(ActorKind.of(p.kind), p.x, p.y, body, w = s.w, h = s.h, angle = p.angle, placed = true, on = true)
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    private fun entity(e: EntityDef): Actor {
        val angle = e.angleOrZero
        return when (e) {
            is EntityDef.Wall -> actor(ActorKind.WALL, e.x, e.y, staticBox(e.x, e.y, e.w, e.h, angle), e.id, e.w, e.h, angle = angle)
            is EntityDef.Ball -> {
                val body =
                    world.createBody(
                        BodyDef(
                            type = BodyType.STATIC,
                            position = Vec2(e.x, e.y),
                            bullet = true,
                            angularDamping = BALL_ANGULAR_DAMPING,
                            linearDamping = BALL_LINEAR_DAMPING,
                        ),
                    )
                body.createFixture(CircleShape(Dim.BALL_R), Mat.ball)
                actor(ActorKind.BALL, e.x, e.y, body, e.id, r = Dim.BALL_R, heldBy = e.heldBy)
            }
            is EntityDef.Domino -> {
                val off = rotate(0.0, -Dim.DOMINO_H / 2, angle)
                val x = e.x + off.x
                val y = e.y + off.y
                val body = world.createBody(BodyDef(type = BodyType.STATIC, position = Vec2(x, y), angle = angle * DEG))
                body.createFixture(PolygonShape.box(Dim.DOMINO_W / 2, Dim.DOMINO_H / 2), Mat.domino)
                actor(ActorKind.DOMINO, x, y, body, e.id, Dim.DOMINO_W, Dim.DOMINO_H, angle = angle)
            }
            is EntityDef.Crate -> {
                val s = e.size ?: Dim.CRATE
                val body = world.createBody(BodyDef(type = BodyType.STATIC, position = Vec2(e.x, e.y)))
                body.createFixture(PolygonShape.box(s / 2, s / 2), Mat.crate)
                actor(ActorKind.CRATE, e.x, e.y, body, e.id, s, s)
            }
            is EntityDef.Weight -> {
                val body = world.createBody(BodyDef(type = BodyType.STATIC, position = Vec2(e.x, e.y)))
                body.createFixture(PolygonShape.box(Dim.WEIGHT_W / 2, Dim.WEIGHT_H / 2), Mat.weight)
                actor(ActorKind.WEIGHT, e.x, e.y, body, e.id, Dim.WEIGHT_W, Dim.WEIGHT_H, heldBy = e.heldBy)
            }
            is EntityDef.Seesaw -> {
                val anchor = world.createBody(BodyDef(type = BodyType.STATIC, position = Vec2(e.x, e.y)))
                val body = world.createBody(BodyDef(type = BodyType.STATIC, position = Vec2(e.x, e.y), angle = angle * DEG))
                body.createFixture(PolygonShape.box(e.length / 2, Dim.SEESAW_H / 2), Mat.seesaw)
                world.createJoint(RevoluteJoint(anchor, body, Vec2(e.x, e.y)))
                actor(ActorKind.SEESAW, e.x, e.y, body, e.id, e.length, Dim.SEESAW_H, angle = angle, pivot = true)
            }
            is EntityDef.Spring -> {
                val body = staticBox(e.x, e.y, Dim.SPRING_W, Dim.SPRING_H, angle)
                actor(ActorKind.SPRING, e.x, e.y, body, e.id, Dim.SPRING_W, Dim.SPRING_H, angle = angle, on = true)
            }
            is EntityDef.Fan -> {
                val body = staticBox(e.x, e.y, Dim.FAN_W, Dim.FAN_H, angle)
                actor(ActorKind.FAN, e.x, e.y, body, e.id, Dim.FAN_W, Dim.FAN_H, angle = angle, heldBy = e.heldBy, on = e.heldBy == null)
            }
            is EntityDef.Button -> {
                val body = world.createBody(BodyDef(type = BodyType.STATIC, position = Vec2(e.x, e.y), angle = angle * DEG))
                body.createFixture(PolygonShape.box(Dim.BUTTON_W / 2, Dim.BUTTON_H / 2), Mat.wood)
                val up = rotate(0.0, -Dim.BUTTON_H / 2 - BUTTON_SENSOR_LIFT, angle)
                body.createFixture(
                    PolygonShape.box(Dim.BUTTON_W / 2 - BUTTON_SENSOR_INSET, BUTTON_SENSOR_HALF_H, Vec2(up.x, up.y)),
                    Mat.sensor,
                )
                actor(ActorKind.BUTTON, e.x, e.y, body, e.id, Dim.BUTTON_W, Dim.BUTTON_H, angle = angle)
            }
            is EntityDef.Gate -> actor(ActorKind.GATE, e.x, e.y, staticBox(e.x, e.y, e.w, e.h, 0.0), e.id, e.w, e.h, heldBy = e.heldBy)
            is EntityDef.Firecracker -> {
                val body = staticBox(e.x, e.y, Dim.FIRECRACKER_W, Dim.FIRECRACKER_H, 0.0)
                actor(ActorKind.FIRECRACKER, e.x, e.y, body, e.id, Dim.FIRECRACKER_W, Dim.FIRECRACKER_H, heldBy = e.heldBy)
            }
            is EntityDef.Goal -> {
                val body = world.createBody(BodyDef(type = BodyType.STATIC, position = Vec2(e.x, e.y)))
                body.createFixture(CircleShape(Dim.GOAL_R), Mat.sensor)
                actor(ActorKind.GOAL, e.x, e.y, body, e.id, r = Dim.GOAL_R)
            }
            is EntityDef.Spark -> {
                val body = world.createBody(BodyDef(type = BodyType.STATIC, position = Vec2(e.x, e.y)))
                body.createFixture(CircleShape(Dim.SPARK_R), Mat.sensor)
                actor(ActorKind.SPARK, e.x, e.y, body, e.id, r = Dim.SPARK_R)
            }
        }
    }

    companion object {
        fun build(
            level: LevelDef,
            placements: List<Placement>,
        ): Built {
            val world = World(Vec2(0.0, Phys.GRAVITY))
            val b = WorldBuilder(world)
            val actors = ArrayList<Actor>()
            var mainChosen = level.entities.any { it is EntityDef.Ball && it.main }
            for (e in level.entities) {
                val a = b.entity(e)
                if (e is EntityDef.Ball && (e.main || !mainChosen) && e.heldBy == null) {
                    a.main = true
                    mainChosen = true
                }
                actors.add(a)
            }
            for (p in placements) actors.add(b.piece(p))
            // Bords du monde : murs latéraux invisibles (le bas est ouvert : la bille est perdue).
            b.staticBox(-0.5, WORLD_H / 2, 1.0, WORLD_H * SIDE_WALL_HEIGHT, 0.0)
            b.staticBox(WORLD_W + 0.5, WORLD_H / 2, 1.0, WORLD_H * SIDE_WALL_HEIGHT, 0.0)
            for (a in actors) a.body?.userData = a
            return Built(world, actors)
        }
    }
}
