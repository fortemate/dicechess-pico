package com.fortemate.picochess.ui

import androidx.compose.runtime.withFrameNanos
import com.pico.spatial.core.coordinate.SpatialCoordinateSpaceConverter
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import kotlin.math.*
import kotlin.time.Duration.Companion.milliseconds

internal class SpatialBoard(private val sounds: TableSounds) {
    // Keep an identity parent in SpatialView space for inverse hit transforms.
    val origin = Entity()
    private val pair = Entity().also { origin.addChild(it) }
    val root = Entity().also { pair.addChild(it) }
    private val surface = Entity()
    private lateinit var converter: SpatialCoordinateSpaceConverter
    var input: ((String) -> Unit)? = null

    internal var adjusting = false

    fun tap(entity: Entity?, position: Vector3) {
        val name = hit(entity, position) ?: return
        android.util.Log.i("FortematePlay", "TAP|$name")
        input?.invoke(name)
    }

    internal fun hit(entity: Entity?, position: Vector3): String? {
        if (adjusting || entity == null) return null
        if (entity != surface) {
            // A delayed event must never follow a reused model to a different square.
            val i = activeTargets.entries.firstOrNull { it.value === entity }?.key ?: return null
            return squareName(i)
        }
        val point =
            converter.convertPosition(
                position,
                ViewCoordinateSpace.Local,
                converter.localSpatialCoordinateSpace
            )
        val local = root.convertPositionFrom(point, origin)
        return boardSquare(local.x, local.z)
    }

    private val cursor by lazy {
        Entity().also { frame ->
            val sky = paint(.18f, .76f, 1f)
            for (sign in listOf(-1f, 1f)) {
                frame.box(sky, .055f * sign, 0f, 0f, Vector3(.009f, .005f, .118f))
                frame.box(sky, 0f, 0f, .055f * sign, Vector3(.118f, .005f, .009f))
            }
            root.addChild(frame)
        }
    }

    private var pointed: String? = null

    private var choosing = false

    internal fun preview(name: String?) {
        if (name != null && !choosing) return
        if (name == pointed) return
        pointed = name
        if (name != null) cursor.move(cell(square(name), .010f))
        cursor.enabled = name != null
    }

    private val hints = mutableListOf<Entity>()
    private val glow = paint(.16f, .89f, .72f)

    private var lifted: Int? = null
    private val destinations = mutableListOf<Entity>()
    private val captures = mutableListOf<Entity>()
    private val coral = paint(1f, .24f, .13f)

    fun hints(c: Choice?) {
        preview(null)
        choosing = c != null && c.promotion == null
        val previous = lifted
        lifted?.let { tokens[it]?.second?.move(cell(it)) }
        lifted = null
        destinations.forEach { it.enabled = false }
        captures.forEach { it.enabled = false }
        marks.forEach { it.enabled = false }
        hints.forEach { it.enabled = false }
        if (c == null) return
        if (c.from != null) {
            val src = square(c.from)
            lifted = src
            tokens[src]?.second?.move(cell(src, .032f))
            if (src != previous) sounds.play(GameCue.SELECT, cell(src))
            marks[0].move(cell(square(c.from), .002f))
            marks[0].enabled = true
        }
        if (c.promotion != null) return
        showOptions(c)
    }

    private fun showOptions(c: Choice) {
        var normal = 0
        var hits = 0
        for (s in c.options) {
            val dest = square(s)
            val capture = isCapture(c.from, s, dest)
            val pool =
                when {
                    capture -> captures
                    c.from == null -> hints
                    else -> destinations
                }
            val i = if (capture) hits++ else normal++
            if (i == pool.size) {
                val radius = if (c.from != null && !capture) CELL_PITCH * .155f else .056f
                pool.add(root.disc(if (capture) coral else glow, 0f, radius, .005f))
            }
            pool[i].move(cell(dest, .003f))
            pool[i].enabled = true
        }
    }

    private fun isCapture(from: String?, target: String, dest: Int): Boolean {
        if (from == null) return false
        if (dest in tokens) return true
        // En passant has an empty destination.
        return tokens[square(from)]?.first?.uppercaseChar() == 'P' && from[0] != target[0]
    }

    private val pitch = CELL_PITCH
    private val tokens = mutableMapOf<Int, Pair<Char, Entity>>()
    private val spare = mutableMapOf<Char, MutableList<Entity>>()
    private val marks = mutableListOf<Entity>()

    private fun paint(r: Float, g: Float, b: Float) =
        PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(Color4(r, g, b, 1f))
            setRoughness(.47f)
        }

    private fun pieceScale(size: Float = 1f) = Vector3(size, size * .88f, size)

    private val light = paint(1f, .84f, .57f)
    private val dark = paint(.275f, .155f, .11f)
    private val brass = paint(.84f, .49f, .16f)
    private val gold = paint(.98f, .54f, .115f)
    private val rim = paint(.085f, .034f, .015f)
    private val meshes = mutableMapOf<String, MeshResource>()

    private fun Entity.move(v: Vector3) {
        components.get<TransformComponent>()!!.setPosition(v)
    }

    private fun Entity.part(
        mesh: MeshResource,
        mat: PhysicallyBasedMaterial,
        x: Float,
        y: Float,
        z: Float
    ): Entity {
        val e = Entity()
        e.components.set(ModelComponent(mesh, mat))
        e.move(Vector3(x, y, z))
        addChild(e)
        return e
    }

    private fun Entity.box(
        mat: PhysicallyBasedMaterial,
        x: Float,
        y: Float,
        z: Float,
        size: Vector3,
        r: Float = .002f
    ) =
        part(
            meshes.getOrPut("box ${size.x} ${size.y} ${size.z} $r") {
                MeshResource.createBox(size, r)
            },
            mat,
            x,
            y,
            z
        )

    private fun Entity.disc(mat: PhysicallyBasedMaterial, y: Float, r: Float, h: Float) =
        part(
            meshes.getOrPut("disk $r $h") { MeshResource.createCylinder(radius = r, height = h) },
            mat,
            0f,
            y,
            0f
        )

    private fun Entity.ball(
        mat: PhysicallyBasedMaterial,
        y: Float,
        r: Float,
        x: Float = 0f,
        z: Float = 0f
    ) = part(meshes.getOrPut("ball $r") { MeshResource.createSphere(r) }, mat, x, y, z)

    private fun cell(i: Int, y: Float = 0f) =
        Vector3((i % 8 - 3.5f) * pitch, y, (i / 8 - 3.5f) * pitch)

    private fun addFrame() {
        fun layer(
            mat: PhysicallyBasedMaterial,
            side: Float,
            y: Float,
            thickness: Float,
            bevel: Float
        ) {
            root.box(mat, 0f, y, 0f, Vector3(side, thickness, side), bevel)
        }
        val outer = FRAME_SIDE + .016f
        layer(rim, outer + .023f, -.038f, .066f, .022f)
        layer(brass, outer, -.010f, .008f, .003f)
        layer(ClassicMaterials.surface(classicTop()), FRAME_SIDE, -.004f, .008f, 0f)
    }

    internal fun position(pose: Placement, tray: DiceTray) {
        val mode = pose.mode
        val view = pose.view
        pair.move(Vector3(pose.x, pose.y, pose.z))
        pair.components
            .get<TransformComponent>()!!
            .setQuaternion(Quat(0f, sin(pose.yaw / 2), 0f, cos(pose.yaw / 2)))
        tray.notice.facePlayer(mode)
        tray.rollPrompt.facePlayer(mode, pose.trayPitch)
        tray.root.components.get<TransformComponent>()!!.apply {
            val half = pose.trayPitch / 2
            setPosition(Vector3(0f, pose.trayY, pose.trayZ))
            setQuaternion(Quat(sin(half), 0f, 0f, cos(half)))
            setScaleVector(Vector3(pose.trayScale))
        }
        root.move(Vector3(0f, pose.boardY, -pose.separation / 2))
        val angle = view.radians / 2
        root.components.get<TransformComponent>()!!.setScaleVector(Vector3(pose.boardScale))
        root.components
            .get<TransformComponent>()!!
            .setQuaternion(Quat(sin(angle), 0f, 0f, cos(angle)))
        origin.enabled = true
        android.util.Log.i("FortematePlay", "VIEW|$view|$mode|trayPitchRad=${pose.trayPitch}")
    }

    fun setup(space: SpatialCoordinateSpaceConverter, tray: DiceTray) {
        origin.enabled = false
        pair.addChild(tray.root)
        converter = space
        addFrame()
        surface.setName("board-surface")
        surface.move(Vector3(0f, -.006f, 0f))
        surface.components.set(InteractableComponent())
        surface.components.set(
            CollisionComponent(
                collisionShape =
                    listOf(ShapeResource.createBox(Vector3(PLAY_SIDE, .012f, PLAY_SIDE))),
                physicsMaterial = PhysicsMaterialResource()
            )
        )
        root.addChild(surface)
        for (mat in listOf(gold, paint(1f, .27f, .04f))) {
            val mark = root.box(mat, 0f, .002f, 0f, Vector3(.119f, .004f, .119f), .001f)
            mark.enabled = false
            marks.add(mark)
        }
    }

    // Mesh creation and convex collision shapes use the SDK thread. Give Android a
    // frame to dispatch focus and lifecycle events between batches on cold starts.
    internal suspend fun preparePieces() {
        val start = layout(START)
        for (pieces in start.entries.groupBy { it.value.uppercaseChar() }.values) {
            withFrameNanos {}
            playClock.awaitActive()
            for ((i, c) in pieces) if (i !in tokens) addPiece(i, c)
        }
    }

    private val targets = mutableMapOf<Char, ShapeResource>()

    private fun carving(key: Char) =
        meshes.getOrPut("classic-$key") {
            val shape =
                when {
                    key.isLowerCase() -> Staunton.target(key.uppercaseChar())
                    key == 'M' -> Staunton.muzzle()
                    else -> Staunton.body(key)
                }
            MeshResource.createWithMeshModel(
                MeshModel(
                    shape.vertices.map { Vector3(it.x * .001f, it.y * .001f, it.z * .001f) },
                    shape.indices,
                    shape.normals.map { Vector3(it.x, it.y, it.z) }
                ),
                name = "classic-$key"
            )
        }

    private fun Entity.rotateY(a: Float) {
        components.get<TransformComponent>()!!.setQuaternion(Quat(0f, sin(a / 2), 0f, cos(a / 2)))
    }

    private fun Entity.rookDetails(body: PhysicallyBasedMaterial) {
        disc(rim, .095f, .023f, .002f)
        for (j in 0..5) {
            val a = j * PI.toFloat() / 3
            box(body, .029f * cos(a), .101f, -.029f * sin(a), Vector3(.016f, .017f, .018f))
                .rotateY(a)
        }
    }

    private fun sculpt(c: Char): Entity {
        val body = if (c.isUpperCase()) light else dark
        val kind = c.uppercaseChar()
        val p = Entity()
        root.addChild(p)
        p.components.get<TransformComponent>()!!.setScaleVector(pieceScale())
        with(p) {
            disc(brass, .016f, if (kind == 'P') .032f else .0405f, .0035f)
            when (kind) {
                'P' -> ball(body, .078f, .0235f)
                'R' -> rookDetails(body)
                'N' -> {
                    part(carving('M'), body, 0f, 0f, 0f)
                    rotateY(if (c.isUpperCase()) .48f else PI.toFloat() + .48f)
                    for (sign in listOf(-1f, 1f)) {
                        ball(brass, .112f, .004f, .018f, .015f * sign)
                        ball(rim, .092f, .003f, .040f, .010f * sign)
                        box(body, -.006f, .133f, .009f * sign, Vector3(.011f, .023f, .008f), .003f)
                    }
                }
                'B' -> {
                    ball(body, .142f, .008f)
                    box(brass, 0f, .121f, .018f, Vector3(.005f, .036f, .009f))
                        .components
                        .get<TransformComponent>()!!
                        .setQuaternion(Quat(0f, 0f, -.33f, .944f))
                }
                'Q' -> {
                    for (j in 0..7) {
                        val a = j * PI.toFloat() / 4
                        ball(brass, .137f, .007f, .029f * cos(a), .029f * sin(a))
                    }
                    ball(body, .147f, .010f)
                }
                'K' -> {
                    box(brass, 0f, .155f, 0f, Vector3(.012f, .044f, .013f))
                    box(brass, 0f, .161f, 0f, Vector3(.040f, .012f, .013f))
                }
            }
        }
        return p
    }

    // Pool the decorative parts and reuse meshes, but give each occupation
    // of a square a new interactive entity, even when the same pawn returns.
    private val activeTargets = mutableMapOf<Int, Entity>()

    private fun squareName(i: Int) = "${'a' + i % 8}${8 - i / 8}"

    private fun attachTarget(i: Int, c: Char, parent: Entity) {
        val kind = c.uppercaseChar()
        val target =
            targets.getOrPut(kind) { ShapeResource.createConvexMesh(carving(kind.lowercaseChar())) }
        val body = if (c.isUpperCase()) light else dark
        val name = "piece-$c-${squareName(i)}"
        parent.setName(name)
        activeTargets[i] =
            parent.part(carving(kind), body, 0f, 0f, 0f).apply {
                setName("$name-hit")
                components.set(CollisionComponent(listOf(target), PhysicsMaterialResource()))
                components.set(InteractableComponent())
                components.set(HoverEffectComponent())
            }
    }

    private fun detachTarget(i: Int) {
        val target = checkNotNull(activeTargets.remove(i))
        target.components.remove(HoverEffectComponent::class.java)
        target.components.remove(InteractableComponent::class.java)
        target.components.remove(CollisionComponent::class.java)
        target.removeFromParent()
        target.destroy()
    }

    fun reset(position: String = START) {
        preview(null)
        hints(null)
        sync(layout(position))
        marks.forEach { it.enabled = false }
    }

    private fun sync(board: Map<Int, Char>) {
        for ((i, token) in tokens.toMap()) if (board[i] != token.first) {
            detachTarget(i)
            tokens.remove(i)
            // PICO can close shared resources when the last hit entity is destroyed.
            // A same-kind capture (QxQ) removes both targets before adding the survivor.
            val kind = token.first.uppercaseChar()
            if (tokens.values.none { it.first.uppercaseChar() == kind }) {
                meshes.remove("classic-$kind")
                meshes.remove("classic-${kind.lowercaseChar()}")
                targets.remove(kind)
            }
            token.second.enabled = false
            spare.getOrPut(token.first) { mutableListOf() }.add(token.second)
        }
        for ((i, c) in board) if (i !in tokens) addPiece(i, c)
        check(activeTargets.keys == board.keys)
        check(tokens.mapValues { it.value.first } == board)
    }

    private fun addPiece(i: Int, c: Char) {
        val e = spare[c]?.removeLastOrNull() ?: sculpt(c)
        e.move(cell(i))
        attachTarget(i, c, e)
        e.enabled = true
        tokens[i] = c to e
    }

    suspend fun show(position: String, move: String) {
        val src = square(move.take(2))
        val dest = square(move.substring(2, 4))
        val actor = checkNotNull(tokens[src]).second
        val a = cell(src)
        val b = cell(dest)
        marks.forEachIndexed { i, e ->
            e.move(cell(if (i == 0) src else dest, .002f))
            e.enabled = true
        }
        val after = layout(position)
        val piece = tokens.getValue(src).first
        val white = piece.isUpperCase()
        val castle = castleRook(piece, move)
        val rook = castle?.let { tokens.getValue(it.first).second }
        val rookStart = castle?.let { cell(it.first) }
        val rookEnd = castle?.let { cell(it.second) }
        val victim =
            tokens.entries
                .firstOrNull { (i, token) ->
                    token.first.isUpperCase() != white && after[i] != token.first
                }
                ?.value
                ?.second
                ?.components
                ?.get<TransformComponent>()
        try {
            for (frame in 1..12) {
                val t = frame / 12f
                val u = t * t * (3 - 2 * t)
                victim?.setScaleVector(pieceScale((1.6f - 1.65f * t).coerceIn(.05f, 1f)))
                if (rook != null && rookStart != null && rookEnd != null) {
                    rook.move(Vector3(rookStart.x + (rookEnd.x - rookStart.x) * u, 0f, rookStart.z))
                }
                actor.move(
                    Vector3(
                        a.x + (b.x - a.x) * u,
                        (if (castle == null) .145f else .23f) * 4 * t * (1 - t),
                        a.z + (b.z - a.z) * u
                    )
                )
                playClock.step(22.milliseconds)
            }
        } finally {
            victim?.setScaleVector(pieceScale())
            if (rookStart != null) rook?.move(rookStart)
            actor.move(a)
        }
        sync(after)
        sounds.play(moveCue(victim != null, castle != null), b)
    }
}
