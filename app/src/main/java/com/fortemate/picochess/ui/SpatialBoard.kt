package com.fortemate.picochess.ui

import com.pico.spatial.core.coordinate.SpatialCoordinateSpaceConverter
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import kotlin.math.*
import kotlinx.coroutines.delay

class SpatialBoard {
    // Keep an identity parent in SpatialView space for inverse hit transforms.
    val origin = Entity()
    private val root = Entity().also { origin.addChild(it) }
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
        if (adjusting || entity != surface) return null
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
                frame.box(sky, .055f * sign, 0f, 0f, .009f, .005f, .118f)
                frame.box(sky, 0f, 0f, .055f * sign, .118f, .005f, .009f)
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
    private val captures = mutableListOf<Entity>()
    private val coral = paint(1f, .24f, .13f)

    fun hints(c: Choice?) {
        preview(null)
        choosing = c != null && c.promotion == null
        lifted?.let { tokens[it]?.second?.move(cell(it)) }
        lifted = null
        captures.forEach { it.enabled = false }
        marks.forEach { it.enabled = false }
        hints.forEach { it.enabled = false }
        if (c == null) return
        if (c.from != null) {
            val src = square(c.from)
            lifted = src
            tokens[src]?.second?.move(cell(src, .032f))
            marks[0].move(cell(square(c.from), .002f))
            marks[0].enabled = true
        }
        if (c.promotion != null) return
        var normal = 0
        var hits = 0
        for (s in c.options) {
            val dest = square(s)
            val capture =
                c.from != null &&
                    (dest in tokens ||
                        (tokens[square(c.from)]?.first?.uppercaseChar() == 'P' &&
                            c.from[0] != s[0]))
            val pool = if (capture) captures else hints
            val i = if (capture) hits++ else normal++
            if (i == pool.size) pool.add(root.disc(if (capture) coral else glow, 0f, .056f, .005f))
            pool[i].move(cell(dest, .003f))
            pool[i].enabled = true
        }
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

    private val light = paint(1f, .90f, .67f)
    private val dark = paint(.095f, .16f, .255f)
    private val gold = paint(.98f, .54f, .115f)
    private val jade = paint(.07f, .38f, .34f)
    private val paper = paint(.86f, .82f, .66f)
    private val rim = paint(.048f, .15f, .15f)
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
        w: Float,
        h: Float,
        d: Float,
        r: Float = .002f
    ) =
        part(
            meshes.getOrPut("box $w $h $d $r") { MeshResource.createBox(Vector3(w, h, d), r) },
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
        // Leave space behind the tall back row so the far labels clear the pieces.
        val clearance = .105f
        val centerZ = -clearance / 2
        val outer = FRAME_SIDE + .016f
        root.box(rim, 0f, -.038f, centerZ, outer + .023f, .066f, outer + clearance + .023f, .022f)
        root.box(gold, 0f, -.007f, centerZ, outer, .009f, outer + clearance, .004f)
        root.box(dark, 0f, -.005f, centerZ, FRAME_SIDE, .009f, FRAME_SIDE + clearance)
        val offset = (PLAY_SIDE + FRAME_WIDTH) / 2
        fun labelMaterial(edge: BoardEdge) =
            paint(1f, 1f, 1f).apply { setBaseColorTexture(TextureResource.create(edge.texture())) }
        val files = labelMaterial(BoardEdge.FILES)
        val ranks = labelMaterial(BoardEdge.RANKS)
        root.box(files, 0f, -.001f, -offset - clearance, PLAY_SIDE, .002f, FRAME_WIDTH, 0f)
        root.box(files, 0f, -.001f, offset, PLAY_SIDE, .002f, FRAME_WIDTH, 0f)
        for (pos in listOf(-offset, offset)) {
            root.box(ranks, pos, -.001f, 0f, FRAME_WIDTH, .002f, PLAY_SIDE, 0f)
        }
    }

    internal fun position(view: BoardView) {
        root.move(Vector3(view.x, view.y, view.z))
        val angle = view.radians / 2
        root.components.get<TransformComponent>()!!.setScaleVector(Vector3(view.scale))
        root.components
            .get<TransformComponent>()!!
            .setQuaternion(Quat(sin(angle), 0f, 0f, cos(angle)))
        android.util.Log.i("FortematePlay", "VIEW|$view")
    }

    fun setup(space: SpatialCoordinateSpaceConverter) {
        converter = space
        addFrame()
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
        for (i in 0..63) {
            val p = cell(i)
            root.box(
                if ((i / 8 + i % 8) % 2 == 0) paper else jade,
                p.x,
                -.004f,
                p.z,
                .121f,
                .008f,
                .121f,
                .001f
            )
        }
        for (mat in listOf(gold, paint(1f, .27f, .04f))) {
            val mark = root.box(mat, 0f, .002f, 0f, .119f, .004f, .119f, .001f)
            mark.enabled = false
            marks.add(mark)
        }
        reset()
    }

    private fun sculpt(c: Char): Entity {
        val body = if (c.isUpperCase()) light else dark
        val p = Entity()
        root.addChild(p)
        with(p) {
            val pawn = c.uppercaseChar() == 'P'
            val radius = if (pawn) .035f else .045f
            disc(body, .009f, radius, .018f)
            disc(gold, .019f, radius * .92f, .005f)
            disc(body, .026f, radius * .79f, .010f)
            val height =
                when (c.uppercaseChar()) {
                    'P' -> .024f
                    'K',
                    'Q' -> .063f
                    'B' -> .047f
                    else -> .033f
                }
            val y = .031f + height
            disc(body, .031f + height / 2, radius * .49f, height)
            disc(body, y, .71f * radius, .010f)
            when (c.uppercaseChar()) {
                'P' -> ball(body, y + .019f, .024f)
                'R' -> {
                    disc(body, y + .014f, .039f, .026f)
                    for (a in listOf(-.023f, .023f)) for (b in listOf(-.023f, .023f)) box(
                        body,
                        a,
                        y + .033f,
                        b,
                        .022f,
                        .018f,
                        .022f
                    )
                }
                'N' -> {
                    val dir = if (c.isUpperCase()) -1f else 1f
                    box(body, 0f, y + .014f, 0f, .045f, .049f, .044f, .009f)
                    box(body, 0f, y + .034f, dir * .018f, .042f, .033f, .072f, .008f)
                    for (a in listOf(-.014f, .014f)) {
                        box(body, a, y + .054f, 0f, .012f, .026f, .014f)
                        ball(gold, y + .04f, .006f, a * 1.48f, dir * .021f)
                    }
                }
                'B' -> {
                    ball(body, y + .021f, .029f)
                    ball(gold, y + .054f, .009f)
                }
                'K' -> {
                    disc(body, y + .015f, .034f, .028f)
                    box(gold, 0f, y + .049f, 0f, .013f, .054f, .014f)
                    box(gold, 0f, y + .054f, 0f, .047f, .013f, .014f)
                }
                'Q' -> {
                    disc(body, y + .012f, .035f, .022f)
                    for (j in 0..5) {
                        val a = j * PI.toFloat() / 3
                        ball(gold, y + .028f, .011f, .027f * cos(a), .027f * sin(a))
                    }
                    ball(body, y + .034f, .016f)
                }
            }
        }
        return p
    }

    fun reset() {
        preview(null)
        hints(null)
        sync(layout(START))
        marks.forEach { it.enabled = false }
    }

    private fun sync(board: Map<Int, Char>) {
        for ((i, token) in tokens.toMap()) if (board[i] != token.first) {
            tokens.remove(i)
            token.second.enabled = false
            spare.getOrPut(token.first) { mutableListOf() }.add(token.second)
        }
        for ((i, c) in board) if (i !in tokens) {
            val e = spare[c]?.removeLastOrNull() ?: sculpt(c)
            e.move(cell(i))
            e.enabled = true
            tokens[i] = c to e
        }
        check(tokens.mapValues { it.value.first } == board)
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
                victim?.setScaleVector(Vector3((1.6f - 1.65f * t).coerceIn(.05f, 1f)))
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
                delay(22)
            }
        } finally {
            victim?.setScaleVector(Vector3(1f))
            if (rookStart != null) rook?.move(rookStart)
            actor.move(a)
        }
        sync(after)
    }
}
