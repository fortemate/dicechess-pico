package com.fortemate.picochess.ui

import android.util.Log
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import kotlinx.coroutines.*

private val ivory = Color(0xfffaf5e3)
private val mint = Color(0xff86e0bd)
private val amber = Color(0xffffbd72)
private val ink = Color(0xff11232b)

@Composable
private fun label(s: String, n: Int, c: Color = ivory) {
    Text(text = s, fontSize = n.sp, color = c)
}

@Composable
private fun MatchPanel(tray: DiceTray, board: SpatialBoard, back: () -> Unit) {
    var seed by remember { mutableStateOf(42L) }
    var history by remember(seed) { mutableStateOf(listOf<Turn>()) }
    var failure by remember(seed) { mutableStateOf("") }
    var rolling by remember(seed) { mutableStateOf(false) }
    LaunchedEffect(seed) {
        try {
            board.reset()
            Log.i("FortemateGame", "BEGIN|" + seed)
            val game = withContext(Dispatchers.Default) { Match(seed) }
            while (isActive) {
                val number = history.size + 1
                check(number <= 300)
                rolling = true
                var faces: List<Int>? = null
                for (attempt in 1..5) {
                    faces = tray.roll()
                    if (faces != null) break
                    Log.w("DiceLab", "Retry $number / $attempt")
                }
                val accepted = checkNotNull(faces) { "Dice did not settle" }
                Log.i("FortemateGame", "ROLL|$number|" + accepted.joinToString(""))
                val next = withContext(Dispatchers.Default) { game.advance(number, accepted) }
                rolling = false
                Log.i("FortemateGame", next.trace())
                val previous = history
                for ((i, frame) in next.frames.withIndex()) {
                    if (i > 0) board.show(frame, next.moves[i - 1])
                    history =
                        previous +
                            next.copy(
                                position = frame,
                                moves = next.moves.take(i),
                                result = if (i == next.moves.size) next.result else null
                            )
                    if (i < next.moves.size) delay(180)
                }
                if (next.result != null) {
                    Log.i("FortemateGame", "DONE|" + seed + "|" + next.index + "|" + next.result)
                    break
                }
                delay(540)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("FortemateGame", "FAILED", e)
            failure = "Match stopped"
        }
    }
    val t = history.lastOrNull() ?: Turn(0, 0, emptyList(), emptyList(), START)
    val active = if (rolling) history.size % 2 else t.side
    Row(
        Modifier.background(ink, RoundedCornerShape(54.dp)).padding(52.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            Modifier.width(564.dp).height(1016.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            label("F O R T E M A T E     /     P I C O", 29, mint)
            label("Dice Chess", 72)
            label("White   ·   Greedy", 39, if (active == 0) amber else ivory)
            label("Black   ·   Aggressive", 39, if (active == 1) amber else ivory)
            label(
                if (failure.isNotEmpty()) failure
                else
                    when (t.result) {
                        null -> if (rolling) "Roll  " + (history.size + 1) else "Turn " + t.index
                        0 -> "White wins"
                        1 -> "Black wins"
                        else -> "Draw"
                    },
                58,
                mint
            )
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                for ((slot, d) in (if (rolling) listOf(0, 0, 0) else t.dice).withIndex()) Box(
                    Modifier.size(100.dp)
                        .background(
                            listOf(ivory, Color(0xff60d5ef), Color(0xffff9258))[slot],
                            RoundedCornerShape(20.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (d == 0) label("?", 48, ink)
                    else
                        Canvas(Modifier.size(70.dp)) {
                            val dots =
                                when (d) {
                                    0 -> emptyList()
                                    1 -> listOf(4)
                                    2 -> listOf(0, 8)
                                    3 -> listOf(0, 4, 8)
                                    4 -> listOf(0, 2, 6, 8)
                                    5 -> listOf(0, 2, 4, 6, 8)
                                    else -> listOf(0, 2, 3, 5, 6, 8)
                                }
                            for (dot in dots) drawCircle(
                                ink,
                                size.width * .106f,
                                Offset(
                                    (dot % 3 + .5f) * size.width / 3,
                                    (dot / 3 + .5f) * size.height / 3
                                )
                            )
                        }
                }
            }
            Column(Modifier.height(235.dp)) {
                for (h in history.takeLast(4)) label(
                    h.index.toString() +
                        "   " +
                        (if (h.side == 0) "W" else "B") +
                        "    " +
                        h.moves.joinToString("   ").ifEmpty {
                            if (h.frames.size > 1) "…" else "Pass"
                        },
                    33,
                    if (h == t) amber else ivory
                )
            }
            if (t.result != null || failure.isNotEmpty())
                Button(onClick = { seed++ }, modifier = Modifier.size(480.dp, 95.dp)) {
                    label("New match", 36)
                }
            Option("Main menu", 350) { back() }
        }
    }
}

@Composable
fun MainScreen() {
    val board = remember { SpatialBoard() }
    val tray = remember { DiceTray() }
    var ready by remember { mutableStateOf(false) }
    val context = LocalContext.current
    SpatialView(
        modifier =
            Modifier.size(3200.dp, 2700.dp).pointerInput(board) {
                detectSpatialTapGesture(context = context, targetedToEntity = TargetEntity.any()) {
                    v ->
                    board.tap(v.targetEntity, Vector3(v.position.x, v.position.y, v.position.z))
                }
            },
        initial = { content, attachments ->
            content.addEntity(tray.root)
            tray.setup()
            content.addEntity(board.root)
            board.setup(content)
            ready = true
            attachments.entity("match")?.let {
                it.components.get<TransformComponent>()?.setPosition(Vector3(.77f, .185f, .02f))
                content.addEntity(it)
            }
        },
        attachments = {
            AttachmentPanel(id = "match") { if (ready) BoardControls(board) { Modes(tray, board) } }
        }
    )
}

@Composable
private fun Option(text: String, w: Int = 496, click: () -> Unit) {
    Button(onClick = click, modifier = Modifier.size(w.dp, 88.dp)) { label(text, 33) }
}

@Composable
private fun PlayPanel(tray: DiceTray, board: SpatialBoard, back: () -> Unit) {
    var turn by remember { mutableStateOf(Turn(0, 0, emptyList(), emptyList(), START)) }
    var hint by remember { mutableStateOf("Your turn") }
    var choice by remember { mutableStateOf<Choice?>(null) }
    var pending by remember { mutableStateOf<CompletableDeferred<String>?>(null) }
    var remaining by remember { mutableStateOf(listOf<Int>()) }
    var page by remember { mutableStateOf(0) }
    var over by remember { mutableStateOf(false) }
    fun select(s: String) {
        val old = choice ?: return
        val (next, move) = old.pick(s)
        if (move != null) {
            choice = null
            board.hints(null)
            pending?.complete(move)
        } else {
            choice = next
            page = 0
            board.hints(next)
        }
    }
    DisposableEffect(board) {
        board.input = { select(it) }
        onDispose {
            board.input = null
            board.hints(null)
        }
    }
    LaunchedEffect(Unit) {
        try {
            board.reset()
            val game = withContext(Dispatchers.Default) { PlayerGame(42) }
            for (n in 1..300) {
                remaining = emptyList()
                if (n % 2 == 1) {
                    hint = "Your turn"
                    val gate = CompletableDeferred<String>()
                    pending = gate
                    gate.await()
                    pending = null
                }
                hint = if (n % 2 == 1) "Rolling…" else "Black rolls"
                var faces: List<Int>? = null
                for (attempt in 1..5) {
                    faces = tray.roll()
                    if (faces != null) break
                }
                val dice = checkNotNull(faces)
                var t = withContext(Dispatchers.Default) { game.roll(dice) }
                turn = t.copy(position = t.frames.first(), moves = emptyList(), result = null)
                if (t.side == 1) {
                    hint = "Black moves"
                    for ((j, move) in t.moves.withIndex()) {
                        board.show(t.frames[j + 1], move)
                        turn = t.copy(position = t.frames[j + 1], moves = t.moves.take(j + 1))
                        delay(200)
                    }
                } else {
                    while (true) {
                        val legal = withContext(Dispatchers.Default) { game.legal() }
                        if (legal.isEmpty()) break
                        remaining = withContext(Dispatchers.Default) { game.remaining() }
                        val gate = CompletableDeferred<String>()
                        pending = gate
                        page = 0
                        choice = Choice(legal)
                        board.hints(choice)
                        hint = "Choose a piece"
                        Log.i(
                            "FortematePlay",
                            "PROMPT|" + t.position + "|" + legal.joinToString(",")
                        )
                        val move = gate.await()
                        pending = null
                        hint = "Moving…"
                        val before = t.position
                        t = withContext(Dispatchers.Default) { game.choose(before, move) }
                        board.show(t.position, move)
                        turn = t
                    }
                }
                turn = t
                Log.i("FortematePlay", t.trace())
                if (t.result != null) {
                    hint =
                        when (t.result) {
                            0 -> "You win"
                            1 -> "Black wins"
                            else -> "Draw"
                        }
                    over = true
                    return@LaunchedEffect
                }
                hint =
                    if (t.moves.isEmpty()) (if (t.side == 0) "White passes" else "Black passes")
                    else "Turn complete"
                delay(if (t.moves.isEmpty()) 1500 else 700)
            }
            error("Turn limit reached")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("FortematePlay", "FAILED", e)
            hint = "Match stopped"
            over = true
        }
    }
    val c = choice
    Column(
        Modifier.background(ink, RoundedCornerShape(54.dp)).padding(46.dp).size(590.dp, 1050.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        label("F O R T E M A T E     /     P I C O", 29, mint)
        label("Dice Chess", 68)
        label("You  ·  White     /     Aggressive", 34, ivory)
        label(
            when {
                c?.promotion != null -> "Promote"
                c?.from != null -> "Move " + c.from + " to"
                else -> hint
            },
            49,
            mint
        )
        val names = listOf("", "Pawn", "Knight", "Bishop", "Rook", "Queen", "King")
        val shown =
            if (c != null) remaining
            else if (hint == "Rolling…" || hint == "Black rolls" || hint == "Your turn") emptyList()
            else turn.dice
        label(
            if (shown.isEmpty()) "Three dice per turn" else shown.joinToString("  ") { names[it] },
            34,
            amber
        )
        Column(Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (c != null) {
                for (row in c.options.drop(page * 8).take(8).chunked(4)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (item in row) Option(
                            if (item.length > 4) item.takeLast(1).uppercase() else item,
                            137
                        ) {
                            if (choice === c) select(item)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (c.from != null) Option("Back", 225) { if (choice === c) select("Back") }
                    if (c.options.size > 8)
                        Option("More", 225) { page = (page + 1) % ((c.options.size + 7) / 8) }
                }
            } else if (pending != null) {
                val gate = pending
                Option("Roll dice") { gate?.complete("roll") }
            } else if (over) Option("Main menu") { back() }
        }
        label(
            if (turn.index == 0) "Roll to begin"
            else "Turn " + turn.index + "    " + turn.moves.joinToString("   "),
            34,
            ivory
        )
        if (!over) Option("Exit game", 320) { back() }
    }
}

@Composable
private fun Modes(tray: DiceTray, board: SpatialBoard) {
    var mode by remember { mutableStateOf("menu") }
    when (mode) {
        "player" -> PlayPanel(tray, board) { mode = "menu" }
        "auto" -> MatchPanel(tray, board) { mode = "menu" }
        else -> {
            LaunchedEffect(Unit) { board.reset() }
            Column(
                Modifier.background(ink, RoundedCornerShape(54.dp))
                    .padding(50.dp)
                    .size(564.dp, 950.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                label("F O R T E M A T E     /     P I C O", 29, mint)
                label("Dice Chess", 72)
                label("Roll three dice. Move the matching pieces. Capture the king.", 37)
                Option("Play white") { mode = "player" }
                Option("Watch bots") { mode = "auto" }
                label("Greedy   /   Aggressive", 34, amber)
            }
        }
    }
}

@Composable
private fun BoardControls(board: SpatialBoard, game: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("board", 0) }
    var mode by remember {
        mutableStateOf(
            BoardMode.values().find { it.name == prefs.getString("mode", null) }
                ?: BoardMode.COMFORT
        )
    }
    var editing by remember { mutableStateOf(false) }
    var view by
        remember(mode) {
            val v = mode.defaults
            mutableStateOf(
                BoardView(
                        prefs.getInt("$mode.size", v.size),
                        prefs.getInt("$mode.distance", v.distance),
                        prefs.getInt("$mode.tilt", v.tilt)
                    )
                    .bounded()
            )
        }
    SideEffect { board.adjusting = editing }
    LaunchedEffect(view) { board.position(view) }
    fun update(next: BoardView) {
        view = next.bounded()
        prefs
            .edit()
            .putInt("$mode.size", view.size)
            .putInt("$mode.distance", view.distance)
            .putInt("$mode.tilt", view.tilt)
            .apply()
    }
    // Keep the game and its running coroutines composed when only the settings are visible.
    androidx.compose.ui.layout.Layout(
        content = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                game()
                Button(
                    onClick = { editing = true },
                    modifier =
                        Modifier.size(634.dp, 102.dp).background(ink, RoundedCornerShape(50.dp))
                ) {
                    label("Board settings  ·  " + mode.title, 35, mint)
                }
            }
            if (editing)
                Column(
                    Modifier.background(ink, RoundedCornerShape(54.dp))
                        .padding(40.dp)
                        .size(590.dp, 1170.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Option("Reset", 260) { update(mode.defaults) }
                        Option("Done", 310) { editing = false }
                    }
                    label("BOARD    /    " + mode.title.uppercase(), 39, mint)
                    for (m in BoardMode.values()) {
                        Button(
                            onClick = {
                                mode = m
                                prefs.edit().putString("mode", m.name).apply()
                            },
                            modifier = Modifier.size(590.dp, 92.dp)
                        ) {
                            label(
                                if (mode == m) "✓  " + m.title else m.title,
                                37,
                                if (mode == m) amber else ivory
                            )
                        }
                    }
                    Stepper("Size", view.size.toString() + "%", view.size > 80, view.size < 115) {
                        update(view.copy(size = view.size + 5 * it))
                    }
                    Stepper(
                        "Distance",
                        when {
                            view.distance < 0 -> "${-view.distance} cm closer"
                            view.distance > 0 -> "${view.distance} cm farther"
                            else -> "Default"
                        },
                        view.distance > -15,
                        view.distance < 10
                    ) {
                        update(view.copy(distance = view.distance + 5 * it))
                    }
                    Stepper("Tilt", view.tilt.toString() + "°", view.tilt > 0, view.tilt < 65) {
                        update(view.copy(tilt = view.tilt + 5 * it))
                    }
                    label("Settings saved automatically", 32, mint)
                }
        }
    ) { children, constraints ->
        val active = children.last().measure(constraints)
        layout(active.width, active.height) { active.place(0, 0) }
    }
}

@Composable
private fun Stepper(
    title: String,
    value: String,
    less: Boolean,
    more: Boolean,
    change: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            label(title, 37)
            label(value, 37, amber)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            for (direction in listOf(-1, 1)) {
                val enabled = if (direction < 0) less else more
                Button(
                    onClick = { if (enabled) change(direction) },
                    modifier = Modifier.size(286.dp, 98.dp)
                ) {
                    label(if (direction < 0) "−" else "+", 48, if (enabled) ivory else Color.Gray)
                }
            }
        }
    }
}
