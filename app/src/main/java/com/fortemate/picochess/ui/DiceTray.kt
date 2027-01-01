package com.fortemate.picochess.ui

import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.ecs.simulation.*
import com.pico.spatial.core.math.*
import kotlin.math.*
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TRAY_LIFT = -.508f
internal const val TRAY_FELT_Y = TRAY_LIFT - .15f

internal class DiceTray(val sounds: TableSounds) {
    private val lift = TRAY_LIFT
    val root = Entity()
    private val dice = mutableListOf<Entity>()
    private val size = Vector3(.105f)
    private val surface =
        PhysicsMaterialResource(staticFriction = .64f, dynamicFriction = .47f, restitution = .32f)

    private fun material(r: Float, g: Float, b: Float) =
        PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(Color4(r, g, b, 1f))
            setRoughness(.68f)
        }

    private fun Entity.place(mesh: MeshResource, mat: PhysicallyBasedMaterial, p: Vector3): Entity {
        val child = Entity()
        child.components.set(ModelComponent(mesh, mat))
        child.components.get<TransformComponent>()!!.setPosition(p)
        addChild(child)
        return child
    }

    private fun Entity.collider(dim: Vector3) {
        components.set(
            CollisionComponent(
                listOf(ShapeResource.createBox(dim)),
                surface,
                collisionResponseMode = CollisionResponseMode.COLLIDER_FULL,
                collisionFilter = CollisionFilter.COLLISION_FILTER_DEFAULT,
                collisionInfoDetailLevel = CollisionInfoDetailLevel.BRIEF
            )
        )
    }

    var input: ((Int) -> Unit)? = null
    private val colors =
        listOf(
            Color4(.98f, .85f, .62f, 1f),
            Color4(.82f, .91f, .82f, 1f),
            Color4(1f, .73f, .55f, 1f)
        )
    private val bodies = mutableListOf<PhysicallyBasedMaterial>()

    fun tap(entity: Entity?) {
        val slot = dice.indexOf(entity)
        if (slot >= 0) {
            android.util.Log.i("FortematePlay", "DIE|$slot")
            input?.invoke(slot)
        }
    }

    private var displayed = emptyList<Die>()
    private var pressed = -1

    internal fun preview(entity: Entity?) {
        val slot = if (input == null || entity == null) -1 else dice.indexOf(entity)
        if (pressed == slot) return
        pressed = slot
        feedback(displayed)
    }

    internal fun feedback(states: List<Die>) {
        displayed = states
        bodies.forEachIndexed { i, body ->
            val color =
                when (states.getOrNull(i)?.state) {
                    DieState.SELECTED -> Color4(1f, .72f, .04f, 1f)
                    DieState.BLOCKED -> Color4(.51f, .57f, .62f, 1f)
                    DieState.USED -> Color4(.13f, .17f, .21f, 1f)
                    else -> colors[i]
                }
            body.setBaseColor(if (i == pressed) Color4(.18f, .76f, 1f, 1f) else color)
        }
    }

    internal lateinit var notice: TrayNotice
        private set

    internal lateinit var rollPrompt: TrayNotice
        private set

    fun setup() {
        rollPrompt = TrayNotice(root, lift, "Tap a die", z = -.145f)
        notice = TrayNotice(root, lift)
        val teal = ClassicMaterials.surface(ClassicMaterials.felt(), .97f)
        val wood = ClassicMaterials.surface(ClassicMaterials.wood(0xff743d24.toInt(), 9))
        fun slab(
            x: Float,
            y: Float,
            z: Float,
            w: Float,
            h: Float,
            d: Float,
            mat: PhysicallyBasedMaterial
        ) {
            val dim = Vector3(w, h, d)
            root
                .place(MeshResource.createBox(dim, .009f), mat, Vector3(x, y + lift, z))
                .collider(dim)
        }
        slab(0f, TRAY_FELT_Y - lift - .025f, 0f, 1.08f, .05f, .64f, teal)
        for (sign in listOf(-1f, 1f)) {
            slab(sign * .55f, -.11f, 0f, .025f, .17f, .69f, wood)
            if (sign < 0) slab(0f, -.122f, -.332f, 1.08f, .145f, .025f, wood)
            else slab(0f, -.145f, .332f, 1.08f, .099f, .025f, wood)
        }
        // The narrow brass inlays are decorative and never enter the physics world.
        val brass = material(.86f, .57f, .24f)
        val strip = MeshResource.createBox(Vector3(1.055f, .004f, .003f), .001f)
        for (y in listOf(-.117f, -.176f)) root.place(strip, brass, Vector3(0f, lift + y, .345f))
        val cap = MeshResource.createBox(Vector3(.026f, .004f, .677f), .002f)
        for (sign in listOf(-1f, 1f)) root.place(cap, brass, Vector3(sign * .55f, lift - .025f, 0f))
        val cube = MeshResource.createBox(size, .011f)
        val dot = MeshResource.createSphere(.008f)
        val ink = material(.058f, .022f, .013f)
        for (i in 0..2) {
            val body = material(1f, 1f, 1f).apply { setBaseColor(colors[i]) }
            bodies.add(body)
            val die = root.place(cube, body, Vector3((i - 1) * .25f, TRAY_FELT_Y + .0525f, .08f))
            die.collider(size)
            die.components.set(InteractableComponent())
            die.components.set(HoverEffectComponent())
            dice.add(die)
            for (face in ChessFace.entries) for (pip in face.pips) {
                die.place(dot, ink, face.dotPosition(pip))
            }
        }
        readyDice()
    }

    internal fun readyDice() {
        feedback(emptyList())
        poseDice(listOf(2, 6, 5), 1f)
    }

    // Only the tutorial animates a predetermined roll. Real matches use simulate().
    internal suspend fun practiceRoll(faces: List<Int>) =
        physics.withLock {
            sounds.play(GameCue.ROLL)
            for (frame in 0..24) {
                poseDice(faces, frame / 24f)
                if (frame < 24) playClock.step(22.milliseconds)
            }
            sounds.play(GameCue.LAND)
        }

    private fun poseDice(faces: List<Int>, progress: Float) {
        val bounce = 4f * progress * (1f - progress)
        for ((i, die) in dice.withIndex()) {
            val q = ChessFace.entries[faces[i] - 1].rotation
            val half = ((1f - progress) * (i + 1) - .25f) * PI.toFloat()
            val spin = Quat(sin(half), 0f, 0f, cos(half))
            die.components.get<TransformComponent>()!!.apply {
                setPosition(Vector3((i - 1) * .25f, TRAY_FELT_Y + .0525f + bounce * .15f, .08f))
                setQuaternion(spin * Quat(-q.x, -q.y, -q.z, q.w))
            }
        }
    }

    private fun up(die: Entity): Int {
        val q = die.components.get<TransformComponent>()!!.quaternion
        return ChessFace.entries.indexOfFirst { q.rotateVector(it.normal).y > .985f } + 1
    }

    // Uniform initial rotation. No face values are chosen here.
    private fun orientation(): Quat {
        val u = Random.nextFloat()
        val a = Random.nextFloat() * 2 * PI.toFloat()
        val b = Random.nextFloat() * 2 * PI.toFloat()
        return Quat(sqrt(1 - u) * sin(a), sqrt(1 - u) * cos(a), sqrt(u) * sin(b), sqrt(u) * cos(b))
    }

    private val physics = Mutex()

    // Moving a dynamic body through its parent can change a roll or a settled face.
    internal suspend fun place(change: () -> Unit) = physics.withLock { change() }

    suspend fun roll(): List<Int>? =
        physics.withLock {
            try {
                simulate()
            } finally {
                for (die in dice) {
                    die.components.remove(PhysicsVelocityComponent::class.java)
                    die.components.remove(RigidBodyComponent::class.java)
                }
            }
        }

    private suspend fun simulate(): List<Int>? {
        playClock.awaitActive()
        check(dice.size == 3)
        feedback(emptyList())
        playClock.step(65.milliseconds)
        for ((i, die) in dice.withIndex()) {
            val transform = die.components.get<TransformComponent>()!!
            transform.setPosition(Vector3((i - 1) * .29f, .095f + lift, .11f))
            transform.setQuaternion(orientation())
        }
        playClock.step(160.milliseconds)
        val heights = dice.map { it.components.get<TransformComponent>()!!.position.y - lift }
        if (heights.any { it < .08f }) {
            android.util.Log.w("DiceLab", "Launch below threshold: $heights")
            return null
        }
        android.util.Log.i("DiceLab", "launch=$heights")
        fun spin() = (10 + Random.nextFloat() * 17) * (if (Random.nextBoolean()) 1 else -1)
        for ((i, die) in dice.withIndex()) {
            die.components.set(
                RigidBodyComponent().apply {
                    massProperties =
                        MassProperties(
                            mass = .06f,
                            inertia = Vector3(.00011f),
                            centerOfMass = Vector3.ZERO
                        )
                    rigidBodyMode = RigidBodyMode.DYNAMIC
                    isAffectedByGravity = true
                }
            )
            die.components.set(
                PhysicsVelocityComponent(
                    linearVelocity =
                        Vector3((1 - i) * .37f, .45f, -.48f + Random.nextFloat() * .32f),
                    angularVelocity = Vector3(spin(), spin(), spin())
                )
            )
        }
        // A face only counts after the die rests on the felt, away from a tilted edge.
        playClock.step(115.milliseconds)
        val flight = dice.map { it.components.get<TransformComponent>()!!.position.y - lift }
        android.util.Log.i("DiceLab", "flight=$flight")
        sounds.play(GameCue.ROLL)
        playClock.step(335.milliseconds)
        var previous = emptyList<DieSample>()
        var stable = 0
        val sampleLimit = 55
        val required = 5
        repeat(sampleLimit) { step ->
            playClock.step(80.milliseconds)
            val sample =
                dice.map { die ->
                    val p = die.components.get<TransformComponent>()!!.position
                    DieSample(up(die), p.x, p.y - lift, p.z)
                }
            val resting = sample.indices.all { sample[it].restingAfter(previous.getOrNull(it)) }
            stable = if (resting) stable + 1 else 0
            if (step == sampleLimit - 1 && stable < required) {
                val details =
                    sample.mapIndexed { i, die ->
                        "die[$i]=$die reasons=${die.diagnosis(previous.getOrNull(i))}"
                    }
                android.util.Log.w("DiceLab", "Unsettled: stable=$stable/$required $details")
            }
            previous = sample
            if (stable >= required) {
                val faces = sample.map { it.face }
                android.util.Log.i("DiceLab", "settled=$faces")
                sounds.play(GameCue.LAND)
                return faces
            }
        }
        return null
    }
}
