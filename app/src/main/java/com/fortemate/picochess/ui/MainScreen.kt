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
import com.pico.spatial.ui.foundation.gesture.detectSpatialPointerEvent
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import kotlinx.coroutines.*

private const val MAIN_MENU = "Main menu"
private const val GAME_TITLE = "Dice Chess"
private const val BRAND_LABEL = "F O R T E M A T E     /     P I C O"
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
    DisposableEffect(tray) { onDispose { tray.feedback(emptyList()) } }
    LaunchedEffect(seed) {
        try {
            board.reset()
            Log.i("FortemateGame", "BEGIN|" + seed)
            val game = withContext(Dispatchers.Default) { Match(seed) }
            while (isActive) {
                val number = history.size + 1
                check(number <= 300)
                rolling = true
                val accepted = tray.settledRoll(number)
                Log.i("FortemateGame", "ROLL|$number|" + accepted.joinToString(""))
                val next = withContext(Dispatchers.Default) { game.advance(number, accepted) }
                rolling = false
                Log.i("FortemateGame", next.trace())
                val previous = history
                showMatchFrames(board, tray, next) { history = previous + it }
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
            label(BRAND_LABEL, 29, mint)
            label(GAME_TITLE, 72)
            label("White   ·   Greedy", 39, if (active == 0) amber else ivory)
            label("Black   ·   Aggressive", 39, if (active == 1) amber else ivory)
            label(matchStatus(t, failure, rolling, history.size), 58, mint)
            MatchDice(if (rolling) listOf(0, 0, 0) else t.dice)
            MatchHistory(history, t)
            if (t.result != null || failure.isNotEmpty())
                Button(onClick = { seed++ }, modifier = Modifier.size(480.dp, 95.dp)) {
                    label("New match", 36)
                }
            Option(MAIN_MENU, 350) { back() }
        }
    }
}

private suspend fun DiceTray.settledRoll(number: Int): List<Int> {
    for (attempt in 1..5) {
        roll()?.let {
            return it
        }
        Log.w("DiceLab", "Retry $number / $attempt")
    }
    error("Dice did not settle")
}

private suspend fun showMatchFrames(
    board: SpatialBoard,
    tray: DiceTray,
    next: Turn,
    publish: (Turn) -> Unit
) {
    for ((i, frame) in next.frames.withIndex()) {
        if (i > 0) board.show(frame, next.moves[i - 1])
        tray.feedback(
            withContext(Dispatchers.Default) {
                next.copy(position = frame).feedback(nextMove = next.moves.getOrNull(i))
            }
        )
        publish(
            next.copy(
                position = frame,
                moves = next.moves.take(i),
                result = if (i == next.moves.size) next.result else null
            )
        )
        if (i < next.moves.size) delay(180)
    }
}

private fun matchStatus(t: Turn, failure: String, rolling: Boolean, completed: Int): String =
    if (failure.isNotEmpty()) failure
    else
        when (t.result) {
            null -> if (rolling) "Roll  " + (completed + 1) else "Turn " + t.index
            0 -> "White wins"
            1 -> "Black wins"
            else -> "Draw"
        }

@Composable
private fun MatchDice(faces: List<Int>) {
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        for ((slot, d) in faces.withIndex()) Box(
            Modifier.size(100.dp)
                .background(
                    listOf(ivory, Color(0xffcee6d3), Color(0xffffba8c))[slot],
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
                        Offset((dot % 3 + .5f) * size.width / 3, (dot / 3 + .5f) * size.height / 3)
                    )
                }
        }
    }
}

@Composable
private fun MatchHistory(history: List<Turn>, t: Turn) {
    Column(Modifier.height(235.dp)) {
        for (h in history.takeLast(4)) label(
            h.index.toString() +
                "   " +
                (if (h.side == 0) "W" else "B") +
                "    " +
                h.moves.joinToString("   ").ifEmpty { if (h.frames.size > 1) "…" else "Pass" },
            33,
            if (h == t) amber else ivory
        )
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
            Modifier.size(3200.dp, 2700.dp)
                .pointerInput(board) {
                    detectSpatialTapGesture(
                        context = context,
                        targetedToEntity = TargetEntity.any()
                    ) { v ->
                        if (!board.adjusting) tray.tap(v.targetEntity)
                        board.tap(v.targetEntity, Vector3(v.position.x, v.position.y, v.position.z))
                    }
                }
                // Observe the press before the tap detector consumes it. Only a
                // completed SDK tap above can ever commit a move.
                .pointerInput(board) {
                    try {
                        detectSpatialPointerEvent(context, TargetEntity.any()) { events ->
                            val e = events.singleOrNull()?.takeIf { it.pressed && !board.adjusting }
                            val target = e?.targetedEntity
                            board.preview(
                                if (e == null) null else board.hit(target, Vector3(e.x, e.y, e.z))
                            )
                            tray.preview(target)
                            false
                        }
                    } finally {
                        board.preview(null)
                        tray.preview(null)
                    }
                },
        initial = { content, attachments ->
            content.addEntity(tray.root)
            tray.setup()
            content.addEntity(board.origin)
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
    val session = remember(board, tray) { PlaySession(board, tray) }
    with(session) {
        LaunchedEffect(session, confirmExit) {
            if (confirmExit) {
                delay(7000)
                confirmExit = false
            }
        }
        LaunchedEffect(session, notice) {
            if (notice != null) {
                delay(1400)
                notice = null
            }
        }
        DisposableEffect(session) {
            tray.input = { onDie(it) }
            board.input = { select(it) }
            onDispose {
                tray.preview(null)
                tray.input = null
                tray.feedback(emptyList())
                board.input = null
                board.hints(null)
            }
        }
        LaunchedEffect(session) { session.play() }
        PlayContent(session, back)
    }
}

@Composable
private fun PlayContent(session: PlaySession, back: () -> Unit) {
    with(session) {
        val c = choice
        Column(
            Modifier.background(ink, RoundedCornerShape(54.dp))
                .padding(46.dp)
                .size(590.dp, 1050.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            label(BRAND_LABEL, 29, mint)
            label(GAME_TITLE, 68)
            label("You  ·  White     /     Aggressive", 34, ivory)
            label(
                when {
                    notice != null -> notice.orEmpty()
                    c?.promotion != null -> "Promote"
                    c?.from != null -> "Move " + c.from + " to"
                    c?.filterFace != null -> "Pick a piece"
                    else -> hint
                },
                if (notice == null) 49 else 42,
                if (notice == null) mint else amber
            )
            PlayDice(session, c)
            PlayOptions(session, c, back)
            label(
                if (confirmExit && !over) "Leave this game?"
                else if (turn.index == 0) "Roll to begin"
                else "Turn " + turn.index + "    " + turn.moves.joinToString("   "),
                34,
                ivory
            )
            ExitControls(session, back)
        }
    }
}

private class PlaySession(val board: SpatialBoard, val tray: DiceTray) {
    var turn by mutableStateOf(Turn(0, 0, emptyList(), emptyList(), START))
    var hint by mutableStateOf("Your turn")
    var choice by mutableStateOf<Choice?>(null)
    private var pending: CompletableDeferred<String>? = null
    var rollGate by mutableStateOf<CompletableDeferred<Unit>?>(null)
    var states by mutableStateOf(listOf<Die>())
    var page by mutableStateOf(0)
    var over by mutableStateOf(false)
    var confirmExit by mutableStateOf(false)
    var notice by mutableStateOf<String?>(null)

    private fun display(value: List<Die>) {
        notice = null
        states = value
        tray.feedback(value)
    }

    private fun update(next: Choice, slot: Int? = null) {
        choice = next
        page = 0
        board.hints(next)
        display(turn.feedback(next, previous = states, preferred = slot))
    }

    fun onDie(slot: Int) {
        confirmExit = false
        rollGate?.let {
            it.complete(Unit)
            return
        }
        val c = choice ?: return
        val die = states.getOrNull(slot) ?: return
        if (c.promotion != null) return
        Log.i("FortematePlay", "CHIP|$slot|${die.face}|${die.state}")
        when (die.state) {
            DieState.READY -> update(c.filterBy(die.face, turn.position), slot)
            DieState.BLOCKED -> notice = "${die.name} blocked"
            DieState.USED -> notice = "${die.name} used"
            DieState.SELECTED -> notice = null
        }
    }

    fun select(s: String) {
        confirmExit = false
        val old = choice ?: return
        val (next, move) = old.pick(s)
        notice = null
        when {
            move != null -> {
                Log.i("FortematePlay", "MOVE|$move")
                choice = null
                board.hints(null)
                pending?.complete(move)
            }
            next !== old -> update(next)
            old.from != s && old.promotion == null -> {
                notice = "$s unavailable"
                Log.i("FortematePlay", "UNAVAILABLE|$s")
            }
        }
    }

    private suspend fun playBlack(t: Turn) {
        hint = "Black moves"
        for ((j, move) in t.moves.withIndex()) {
            val frame = turn
            display(withContext(Dispatchers.Default) { frame.feedback(nextMove = move) })
            delay(180)
            board.show(t.frames[j + 1], move)
            turn = t.copy(position = t.frames[j + 1], moves = t.moves.take(j + 1))
        }
    }

    private suspend fun playWhite(game: PlayerGame, initial: Turn): Turn {
        var t = initial
        while (true) {
            val legal = withContext(Dispatchers.Default) { game.legal() }
            if (legal.isEmpty()) break
            val gate = CompletableDeferred<String>()
            pending = gate
            update(Choice(legal))
            hint = "Choose a piece"
            Log.i("FortematePlay", "PROMPT|" + t.position + "|" + legal.joinToString(","))
            val move = gate.await()
            pending = null
            hint = "Moving…"
            val before = t.position
            t = withContext(Dispatchers.Default) { game.choose(before, move) }
            display(turn.feedback(Choice(legal), nextMove = move, previous = states))
            board.show(t.position, move)
            turn = t
        }

        return t
    }

    private fun turnStatus(t: Turn): String =
        when {
            t.result == 0 -> "You win"
            t.result == 1 -> "Black wins"
            t.result != null -> "Draw"
            t.moves.isNotEmpty() -> "Turn complete"
            t.side == 0 -> "White passes"
            else -> "Black passes"
        }

    suspend fun play() {
        try {
            board.reset()
            val game = withContext(Dispatchers.Default) { PlayerGame(42) }
            for (n in 1..300) {
                states = emptyList()
                if (n % 2 == 1) {
                    hint = "Your turn"
                    tray.feedback(emptyList())
                    val gate = CompletableDeferred<Unit>()
                    rollGate = gate
                    gate.await()
                    rollGate = null
                }
                hint = if (n % 2 == 1) "Rolling…" else "Black rolls"
                val dice = tray.settledRoll(n)
                var t = withContext(Dispatchers.Default) { game.roll(dice) }
                turn = t.copy(position = t.frames.first(), moves = emptyList(), result = null)
                if (t.side == 1) {
                    playBlack(t)
                } else {
                    t = playWhite(game, t)
                }
                turn = t
                display(t.feedback(previous = states))
                Log.i("FortematePlay", t.trace())
                hint = turnStatus(t)
                if (t.result != null) {
                    over = true
                    return
                }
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
}

@Composable
private fun PlayDice(session: PlaySession, c: Choice?) {
    with(session) {
        if (states.isEmpty())
            label(
                if (rollGate != null) "Tap a die or Roll dice" else "Three dice per turn",
                34,
                amber
            )
        else
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((i, die) in states.withIndex()) {
                    val color =
                        when (die.state) {
                            DieState.SELECTED -> Color(0xffffcf43)
                            DieState.READY -> listOf(ivory, Color(0xffcee6d3), Color(0xffffba8c))[i]
                            DieState.BLOCKED -> Color(0xffafbdc7)
                            DieState.USED -> Color(0xff344651)
                        }
                    val text = if (die.state == DieState.USED) ivory else ink
                    Column(
                        Modifier.size(188.dp, 120.dp)
                            .background(color, RoundedCornerShape(22.dp))
                            .clickable(enabled = c != null && c.promotion == null) {
                                if (choice === c) onDie(i)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        label("${die.face} ${die.name}", 32, text)
                        label(
                            when (die.state) {
                                DieState.READY -> "Ready"
                                DieState.SELECTED -> "Selected"
                                DieState.BLOCKED -> "Blocked"
                                DieState.USED -> "Used"
                            },
                            28,
                            text
                        )
                    }
                }
            }
    }
}

@Composable
private fun PlayOptions(session: PlaySession, c: Choice?, back: () -> Unit) {
    with(session) {
        Column(Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                c != null -> MoveChoices(session, c)
                rollGate != null -> {
                    val gate = rollGate
                    Option("Roll dice") {
                        confirmExit = false
                        gate?.complete(Unit)
                    }
                }
                over -> Option(MAIN_MENU) { back() }
            }
        }
    }
}

@Composable
private fun MoveChoices(session: PlaySession, c: Choice) {
    with(session) {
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
            if (c.from != null || c.filterFace != null)
                Option("Back", 225) { if (choice === c) select("Back") }
            if (c.options.size > 8)
                Option("More", 225) { page = (page + 1) % ((c.options.size + 7) / 8) }
        }
    }
}

@Composable
private fun ExitControls(session: PlaySession, back: () -> Unit) {
    with(session) {
        // The old exit target becomes Keep playing, so a repeated tap is safe.
        if (!over) {
            if (confirmExit) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Option("Keep playing", 320) { confirmExit = false }
                    Option("Leave", 236) {
                        if (confirmExit) {
                            Log.i("FortematePlay", "EXIT|confirmed")
                            back()
                        }
                    }
                }
            } else
                Option("Exit game", 320) {
                    Log.i("FortematePlay", "EXIT|requested")
                    confirmExit = true
                }
        }
    }
}

@Composable
private fun RulesPanel(back: () -> Unit) {
    var page by remember { mutableStateOf(0) }
    Column(
        Modifier.background(ink, RoundedCornerShape(54.dp)).padding(46.dp).size(590.dp, 1050.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        label("HOW TO PLAY       ${page + 1} / 2", 32, mint)
        if (page == 0) {
            label("Capture the king", 54)
            label("Tap a die to roll all three. Each die lets you move a matching piece.", 36)
            label("1  Pawn           4  Rook", 39, amber)
            label("2  Knight         5  Queen", 39, amber)
            label("3  Bishop         6  King", 39, amber)
            label("Tap a piece, then a mint circle to move or a coral circle to capture.", 36)
            label("Tap Back to change your choice.", 34, mint)
        } else {
            label("Order matters", 54)
            label(
                "Use as many dice as possible. The board highlights choices that let you do this.",
                36
            )
            label("Try a pawn first", 40, amber)
            label(
                "Moving d2 to d4 can open the way for your queen on d1. A grey die can become playable.",
                36
            )
            label(
                "You can move a piece twice with two matching dice. Castling uses 6 and 4 together.",
                35
            )
            label("Taking the king wins immediately.", 34, mint)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Option(MAIN_MENU, 288) { back() }
            Option(if (page == 0) "Next" else "Previous", 284) { page = 1 - page }
        }
    }
}

@Composable
private fun Modes(tray: DiceTray, board: SpatialBoard) {
    var mode by remember { mutableStateOf("menu") }
    when (mode) {
        "player" -> PlayPanel(tray, board) { mode = "menu" }
        "rules" -> RulesPanel { mode = "menu" }
        "auto" -> MatchPanel(tray, board) { mode = "menu" }
        else -> {
            LaunchedEffect(Unit) { board.reset() }
            Column(
                Modifier.background(ink, RoundedCornerShape(54.dp))
                    .padding(50.dp)
                    .size(564.dp, 950.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                label(BRAND_LABEL, 29, mint)
                label(GAME_TITLE, 72)
                label("Roll three dice. Move the matching pieces. Capture the king.", 37)
                Option("Play white") { mode = "player" }
                Option("Watch bots") { mode = "auto" }
                Option("How to play") { mode = "rules" }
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
    SideEffect {
        board.adjusting = editing
        if (editing) board.preview(null)
    }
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
