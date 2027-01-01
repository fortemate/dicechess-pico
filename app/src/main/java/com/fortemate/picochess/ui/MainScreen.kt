package com.fortemate.picochess.ui

import android.util.Log
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialPointerEvent
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.*

private const val MAIN_MENU = "Main menu"
private const val RETRY_HINT = "Rolling again…"
private const val RETRY_REASON = "Dice didn’t settle"
private const val GAME_TITLE = "Dice Chess"
private const val BRAND_LABEL = "F O R T E M A T E     /     P I C O"
internal val ivory = Color(0xfffaf5e3)
internal val mint = Color(0xff86e0bd)
internal val amber = Color(0xffffbd72)
internal val ink = Color(0xff11232b)

@Composable
internal fun Label(s: String, n: Int, c: Color = ivory) {
    Text(text = s, fontSize = n.sp, color = c)
}

@Composable
private fun MatchPanel(tray: DiceTray, board: SpatialBoard, back: () -> Unit) {
    var seed by remember { mutableLongStateOf(42L) }
    var history by remember(seed) { mutableStateOf(listOf<Turn>()) }
    var failure by remember(seed) { mutableStateOf("") }
    var retrying by remember(seed) { mutableStateOf(false) }
    RetryNotice(tray, retrying)
    var matchDice by remember(seed) { mutableStateOf(emptyList<Die>()) }
    var rolling by remember(seed) { mutableStateOf(false) }
    DisposableEffect(tray) { onDispose { tray.feedback(emptyList()) } }
    LaunchedEffect(seed) {
        try {
            board.reset()
            Log.i("FortemateGame", "BEGIN|$seed")
            val game = withContext(Dispatchers.Default) { Match(seed) }
            while (isActive) {
                val number = history.size + 1
                check(number <= 300)
                rolling = true
                val accepted = tray.settledRoll(number) { retrying = it }
                Log.i("FortemateGame", "ROLL|$number|" + accepted.joinToString(""))
                val next = withContext(Dispatchers.Default) { game.advance(number, accepted) }
                rolling = false
                Log.i("FortemateGame", next.trace())
                val previous = history
                showMatchFrames(board, tray, next) { frame, dice ->
                    matchDice = dice
                    history = previous + frame
                }
                tray.sounds.finishTurn(next, spectating = true)
                if (next.result != null) {
                    Log.i("FortemateGame", "DONE|$seed|${next.index}|${next.result}")
                    break
                }
                playClock.step(if (next.moves.isEmpty()) 360.milliseconds else 540.milliseconds)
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
            Label(BRAND_LABEL, 29, mint)
            Label(GAME_TITLE, 72)
            Label("White   ·   Greedy", 39, if (active == 0) amber else ivory)
            Label("Black   ·   Aggressive", 39, if (active == 1) amber else ivory)
            if (retrying) {
                Column {
                    Label(RETRY_HINT, 49, amber)
                    Label(RETRY_REASON, 34, ivory)
                }
            } else Label(matchStatus(t, failure, rolling, history.size), 58, mint)
            DieCards(if (rolling) emptyList() else matchDice)
            MatchHistory(history, t)
            if (t.result != null || failure.isNotEmpty())
                Button(onClick = { seed++ }, modifier = Modifier.size(480.dp, 95.dp)) {
                    Label("New match", 36)
                }
            Option(MAIN_MENU, 350) { back() }
        }
    }
}

// Let the last landing finish before announcing a pass or the result.
private suspend fun TableSounds.finishTurn(turn: Turn, spectating: Boolean) {
    val cue = turn.endCue(spectating) ?: return
    playClock.step(if (turn.result == null) 180.milliseconds else 460.milliseconds)
    play(cue)
}

private suspend fun DiceTray.settledRoll(number: Int, retrying: (Boolean) -> Unit): List<Int> =
    rollUntilSettled(retrying) { attempt ->
        if (attempt > 1) {
            Log.w("DiceLab", "Retry $number / ${attempt - 1}")
            sounds.play(GameCue.RETRY)
        }
        roll()
    }

private suspend fun showMatchFrames(
    board: SpatialBoard,
    tray: DiceTray,
    next: Turn,
    publish: (Turn, List<Die>) -> Unit
) {
    for ((i, frame) in next.frames.withIndex()) {
        if (i > 0) board.show(frame, next.moves[i - 1])
        val dice =
            withContext(Dispatchers.Default) {
                next.copy(position = frame).feedback(nextMove = next.moves.getOrNull(i))
            }
        tray.feedback(dice)
        publish(
            next.copy(
                position = frame,
                moves = next.moves.take(i),
                result = if (i == next.moves.size) next.result else null
            ),
            dice
        )
        if (i < next.moves.size) playClock.step(180.milliseconds)
    }
}

private fun matchStatus(t: Turn, failure: String, rolling: Boolean, completed: Int): String =
    failure.ifEmpty {
        when (t.result) {
            null -> if (rolling) "Roll  " + (completed + 1) else "Turn " + t.index
            0 -> "White wins"
            1 -> "Black wins"
            else -> "Draw"
        }
    }

private val dieColors = listOf(ivory, Color(0xffcee6d3), Color(0xffffba8c))

@Composable
internal fun DieCards(dice: List<Die>, onSelect: ((Int) -> Unit)? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) { slot ->
            val die = dice.getOrNull(slot)
            val target = Modifier.size(180.dp, 192.dp)
            Box(
                if (onSelect == null || die == null) target
                else target.clickable { onSelect(slot) },
                contentAlignment = Alignment.Center
            ) {
                if (die == null) Label("?", 72, ivory) else DieCard(die, slot)
            }
        }
    }
}

@Composable
private fun DieCard(die: Die, slot: Int) {
    val used = die.state == DieState.USED
    val shape = RoundedCornerShape(28.dp)
    val color =
        when (die.state) {
            DieState.READY -> dieColors[slot]
            DieState.SELECTED -> Color(0xffffcf43)
            DieState.BLOCKED -> Color(0xff96a9b1)
            DieState.USED -> Color(0xff334954)
        }
    val frame =
        when (die.state) {
            DieState.READY -> Modifier.border(6.dp, mint, shape)
            DieState.SELECTED -> Modifier.border(8.dp, ivory, shape)
            else -> Modifier
        }
    val text = if (used) Color(0xffa4b6bd) else ink
    Box(Modifier.size(if (used) 154.dp else 180.dp).background(color, shape).then(frame)) {
        Box(Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 7.dp)) {
            Label(die.face.toString(), 32, text)
        }
        Box(Modifier.align(Alignment.Center).offset(y = (-16).dp)) {
            Label(chessSymbol(die.face), if (used) 94 else 114, text)
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)) {
            Label(
                when (die.state) {
                    DieState.BLOCKED -> "Blocked"
                    DieState.USED -> "Used"
                    else -> die.name
                },
                32,
                text
            )
        }
    }
}

@Composable
private fun MatchHistory(history: List<Turn>, t: Turn) {
    Column(Modifier.height(235.dp)) {
        for (h in history.takeLast(4)) Label(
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
    val context = LocalContext.current
    val sounds = remember { TableSounds(context.getSharedPreferences("audio", 0)) }
    val board = remember { SpatialBoard(sounds) }
    val tray = remember { DiceTray(sounds) }
    var panel by remember { mutableStateOf<TransformComponent?>(null) }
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
            tray.setup()
            content.addEntity(board.origin)
            board.setup(content, tray)
            attachments.entity("match")?.let {
                panel = it.components.get<TransformComponent>()
                content.addEntity(it)
            }
        },
        attachments = {
            AttachmentPanel(id = "match") {
                panel?.let {
                    LaunchedEffect(sounds) { sounds.bind(board.root, tray.root) }
                    var ready by remember(board) { mutableStateOf(false) }
                    LaunchedEffect(board) {
                        board.preparePieces()
                        ready = true
                    }
                    if (ready) Modes(tray, board, it)
                    else
                        Box(Modifier.background(ink, RoundedCornerShape(40.dp)).padding(40.dp)) {
                            Label("Setting up the board…", 42, mint)
                        }
                }
            }
        }
    )
}

@Composable
internal fun Option(text: String, w: Int = 496, click: () -> Unit) {
    Button(onClick = click, modifier = Modifier.size(w.dp, 88.dp)) { Label(text, 33) }
}

@Composable
private fun PlayPanel(tray: DiceTray, board: SpatialBoard, back: () -> Unit) {
    val session = remember(board, tray) { PlaySession(board, tray) }
    RetryNotice(tray, session.retrying)
    with(session) {
        LaunchedEffect(session, confirmExit) {
            if (confirmExit) {
                delay(7.seconds)
                confirmExit = false
            }
        }
        LaunchedEffect(session, notice) {
            if (notice != null) {
                delay(1400.milliseconds)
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
            Label(BRAND_LABEL, 29, mint)
            Label(GAME_TITLE, 68)
            Label("You  ·  White     /     Aggressive", 34, ivory)
            Label(
                when {
                    retrying -> RETRY_HINT
                    notice != null -> notice.orEmpty()
                    c?.promotion != null -> "Promote"
                    c?.from != null -> "Move " + c.from + " to"
                    c?.filterFace != null -> "Pick a piece"
                    else -> hint
                },
                if (notice == null) 49 else 42,
                if (retrying || notice != null) amber else mint
            )
            PlayDice(session, c)
            PlayOptions(session, c, back)
            Label(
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
    var retrying by mutableStateOf(false)
    var hint by mutableStateOf("Your turn")
    var choice by mutableStateOf<Choice?>(null)
    private var pending: CompletableDeferred<String>? = null
    var rollGate by mutableStateOf<CompletableDeferred<Unit>?>(null)
    var states by mutableStateOf(listOf<Die>())
    var page by mutableIntStateOf(0)
    var over by mutableStateOf(false)
    var confirmExit by mutableStateOf(false)
    var notice by mutableStateOf<String?>(null)

    private fun display(value: List<Die>) {
        notice = null
        states = value
        tray.feedback(value)
    }

    private fun update(next: Choice, slot: Int? = null) {
        if (slot != null && next !== choice) tray.sounds.play(GameCue.DIE)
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
            playClock.step(180.milliseconds)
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

    private suspend fun rollForTurn(number: Int): List<Int> {
        states = emptyList()
        val human = number % 2 == 1
        if (human) {
            hint = "Your turn"
            tray.feedback(emptyList())
            val gate = CompletableDeferred<Unit>()
            rollGate = gate
            if (number > 1) tray.sounds.play(GameCue.TURN)
            gate.await()
            rollGate = null
        }
        hint = if (human) "Rolling…" else "Black rolls"
        return tray.settledRoll(number) { retrying = it }
    }

    suspend fun play() {
        try {
            board.reset()
            val game = withContext(Dispatchers.Default) { PlayerGame(42) }
            for (n in 1..300) {
                val dice = rollForTurn(n)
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
                over = t.result != null
                tray.sounds.finishTurn(t, spectating = false)
                if (over) return
                playClock.step(if (t.moves.isEmpty()) 1320.milliseconds else 700.milliseconds)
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
            Label(
                when {
                    retrying -> RETRY_REASON
                    rollGate != null -> "Tap a die or Roll dice"
                    else -> "Three dice per turn"
                },
                34,
                amber
            )
        else if (c == null || c.promotion != null) DieCards(states)
        else DieCards(states) { slot -> if (choice === c) onDie(slot) }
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
    var page by remember { mutableIntStateOf(0) }
    Column(
        Modifier.background(ink, RoundedCornerShape(54.dp)).padding(46.dp).size(590.dp, 1050.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Label("HOW TO PLAY       ${page + 1} / 2", 32, mint)
        if (page == 0) {
            Label("Capture the king", 54)
            Label("Tap a die to roll all three. Each die lets you move a matching piece.", 36)
            Label("1  ♟︎ Pawn          4  ♜︎ Rook", 39, amber)
            Label("2  ♞︎ Knight        5  ♛︎ Queen", 39, amber)
            Label("3  ♝︎ Bishop        6  ♚︎ King", 39, amber)
            Label("Tap a piece, then a mint circle to move or a coral circle to capture.", 36)
            Label("Tap Back to change your choice.", 34, mint)
        } else {
            Label("Order matters", 54)
            Label(
                "Use as many dice as possible. The board highlights choices that let you do this.",
                36
            )
            Label("Try a pawn first", 40, amber)
            Label(
                "Moving d2 to d4 can open the way for your queen on d1. A grey die can become playable.",
                36
            )
            Label(
                "You can move a piece twice with two matching dice. Castling uses a king and a rook die.",
                35
            )
            Label("Taking the king wins immediately.", 34, mint)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Option(MAIN_MENU, 288) { back() }
            Option(if (page == 0) "Next" else "Previous", 284) { page = 1 - page }
        }
    }
}

@Composable
private fun Modes(tray: DiceTray, board: SpatialBoard, panel: TransformComponent) {
    val context = LocalContext.current
    val onboarding = remember { context.getSharedPreferences("onboarding", 0) }
    var mode by remember {
        val returning = context.getSharedPreferences("board", 0).all.isNotEmpty()
        mutableStateOf(
            if (returning || onboarding.getBoolean("offered", false)) "menu" else "offer"
        )
    }
    DisposableEffect(mode) { onDispose { tray.sounds.stop() } }
    if (mode == "offer" || mode == "tutorial") {
        LessonLayout(board, tray, panel) {
            if (mode == "offer") {
                TutorialOffer { learn ->
                    onboarding.edit { putBoolean("offered", true) }
                    mode = if (learn) "tutorial" else "menu"
                }
            } else {
                TutorialPanel(board, tray, play = { mode = "player" }, leave = { mode = "menu" })
            }
        }
        return
    }
    BoardControls(board, tray, panel) {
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
                    Label(BRAND_LABEL, 29, mint)
                    Label(GAME_TITLE, 72)
                    Label("Roll three dice. Move the matching pieces. Capture the king.", 37)
                    Option("Play white") { mode = "player" }
                    Option("Learn to play") { mode = "tutorial" }
                    Option("Watch bots") { mode = "auto" }
                    Option("How to play") { mode = "rules" }
                }
            }
        }
    }
}

private fun android.content.SharedPreferences.savedView(mode: BoardMode): BoardView {
    val v = mode.defaults
    return BoardView(
            getInt("$mode.size", v.size),
            getInt("$mode.distance", v.distance),
            getInt("$mode.tilt", v.tilt),
            getInt("$mode.height", v.height),
            getInt("$mode.yaw", v.yaw),
            getInt("$mode.lateral", v.lateral)
        )
        .bounded()
}

@Composable
private fun LessonLayout(
    board: SpatialBoard,
    tray: DiceTray,
    panel: TransformComponent,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val calibrated = remember {
        context.getSharedPreferences("board", 0).savedView(BoardMode.TABLETOP)
    }
    var table by remember { mutableStateOf(false) }
    val lesson = remember(table) { LessonPlacement(table, calibrated) }
    ApplyPlacement(board, tray, panel, lesson.placement, lesson.panel)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        content()
        PanelFooter(tray.sounds, if (table) "Switch to front view" else "Switch to table view") {
            table = !table
        }
    }
}

@Composable
private fun PanelFooter(sounds: TableSounds, action: String, onClick: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Button(
            onClick = onClick,
            modifier = Modifier.size(400.dp, 102.dp).background(ink, RoundedCornerShape(50.dp))
        ) {
            Label(action, 33, mint)
        }
        Button(
            onClick = sounds::cycle,
            modifier = Modifier.size(220.dp, 102.dp).background(ink, RoundedCornerShape(50.dp))
        ) {
            Label("Sound  " + sounds.level.label, 32, mint)
        }
    }
}

@Composable
private fun ApplyPlacement(
    board: SpatialBoard,
    tray: DiceTray,
    panel: TransformComponent,
    placement: Placement,
    pose: PanelPose
) {
    LaunchedEffect(placement) { tray.place { board.position(placement, tray) } }
    // Panel-only adjustments must neither wait for nor disturb a physical roll.
    LaunchedEffect(panel, pose) {
        val half = -Math.toRadians(pose.pitch.toDouble()).toFloat() / 2
        panel.setScaleVector(Vector3(pose.scale))
        panel.setQuaternion(Quat(sin(half), 0f, 0f, cos(half)))
        panel.setPosition(Vector3(pose.x, pose.y, pose.z))
    }
}

@Composable
private fun BoardControls(
    board: SpatialBoard,
    tray: DiceTray,
    panel: TransformComponent,
    game: @Composable () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("board", 0) }
    var mode by remember {
        val savedMode = prefs.getString("mode", null)
        mutableStateOf(BoardMode.entries.find { it.name == savedMode } ?: BoardMode.TABLETOP)
    }
    var editing by remember { mutableStateOf(false) }
    var aligning by remember(editing, mode) { mutableStateOf(false) }
    val table = mode == BoardMode.TABLETOP
    var view by remember(mode) { mutableStateOf(prefs.savedView(mode)) }
    var panelTilt by
        remember(mode) {
            mutableIntStateOf(
                prefs.getInt("$mode.panelTilt", mode.panelTilt).coerceIn(0, MAX_PANEL_TILT)
            )
        }
    fun tiltPanel(degrees: Int) {
        panelTilt = degrees.coerceIn(0, MAX_PANEL_TILT)
        prefs.edit { putInt("$mode.panelTilt", panelTilt) }
    }
    SideEffect {
        board.adjusting = editing
        if (editing) {
            board.preview(null)
            tray.preview(null)
        }
    }
    // Keep the control surface reachable while the player adjusts the set.
    val panelView = remember(mode, editing) { view }.takeIf { editing } ?: view
    ApplyPlacement(
        board,
        tray,
        panel,
        Placement(mode, view),
        PanelPose.game(mode, panelView, panelTilt)
    )
    fun update(next: BoardView) {
        view = next.bounded()
        prefs.edit {
            putInt("$mode.size", view.size)
            putInt("$mode.distance", view.distance)
            putInt("$mode.tilt", view.tilt)
            putInt("$mode.height", view.height)
            putInt("$mode.yaw", view.yaw)
            putInt("$mode.lateral", view.lateral)
        }
    }
    // Keep the game and its running coroutines composed when only the settings are visible.
    androidx.compose.ui.layout.Layout(
        content = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                game()
                PanelFooter(tray.sounds, "Placement  ·  " + mode.title) { editing = true }
            }
            if (editing)
                Column(
                    Modifier.background(ink, RoundedCornerShape(54.dp))
                        .padding(40.dp)
                        .size(590.dp, 1170.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Option(if (aligning) "Recenter" else "Reset", 260) {
                            update(view.resetFor(mode, aligning))
                            if (!aligning) tiltPanel(mode.panelTilt)
                        }
                        Option("Done", 310) { editing = false }
                    }
                    Label("PLACEMENT   /   " + mode.title.uppercase(), 39, mint)
                    if (!aligning)
                        BoardPresets(mode, view, ::update) { selected ->
                            mode = selected
                            prefs.edit { putString("mode", selected.name) }
                        }
                    if (table) {
                        Option(if (aligning) "Lock table" else "Adjust table", 590) {
                            aligning = !aligning
                        }
                    }
                    if (table && !aligning) {
                        Label("Table position locked", 37, mint)
                        Label("Reset keeps the table in place.", 32)
                    }
                    if (!table || aligning) PlacementSteps(table, view, ::update)
                    if (!aligning) TiltControls(view, panelTilt, ::update, ::tiltPanel)
                    Label("Settings saved automatically", 32, mint)
                }
        }
    ) { children, constraints ->
        val active = children.last().measure(constraints)
        layout(active.width, active.height) { active.place(0, 0) }
    }
}

@Composable
private fun TiltControls(
    view: BoardView,
    panelTilt: Int,
    update: (BoardView) -> Unit,
    tiltPanel: (Int) -> Unit
) {
    Stepper("Board tilt", view.tilt.toString() + "°", view.tilt > 0, view.tilt < 65) {
        update(view.copy(tilt = view.tilt + 5 * it))
    }
    Stepper(
        "Panel tilt",
        if (panelTilt == 0) "Upright" else "$panelTilt°",
        panelTilt > 0,
        panelTilt < MAX_PANEL_TILT
    ) {
        tiltPanel(panelTilt + 5 * it)
    }
}

@Composable
private fun BoardPresets(
    mode: BoardMode,
    view: BoardView,
    update: (BoardView) -> Unit,
    choose: (BoardMode) -> Unit
) {

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (m in BoardMode.entries) {
            Button(onClick = { choose(m) }, modifier = Modifier.weight(1f).height(84.dp)) {
                Label(m.title, 32, if (mode == m) amber else ivory)
            }
        }
    }

    Stepper("Board size", view.size.toString() + "%", view.size > 80, view.size < 115) {
        update(view.copy(size = view.size + 5 * it))
    }
}

@Composable
private fun PlacementSteps(table: Boolean, view: BoardView, update: (BoardView) -> Unit) {
    if (table) {
        Stepper(
            "Side",
            when {
                view.lateral < 0 -> "${-view.lateral} cm left"
                view.lateral > 0 -> "${view.lateral} cm right"
                else -> "Centre"
            },
            view.lateral > -30,
            view.lateral < 30
        ) {
            update(view.copy(lateral = view.lateral + it * 2))
        }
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
    Stepper(
        "Height",
        when {
            view.height < 0 -> "${-view.height} cm lower"
            view.height > 0 -> "${view.height} cm higher"
            else -> "Default"
        },
        view.height > -20,
        view.height < 20
    ) {
        update(view.copy(height = view.height + it))
    }
    Stepper(
        "Rotation",
        when {
            view.yaw < 0 -> "${-view.yaw}° right"
            view.yaw > 0 -> "${view.yaw}° left"
            else -> "0°"
        },
        view.yaw > -45,
        view.yaw < 45
    ) {
        update(view.copy(yaw = view.yaw + 5 * it))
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
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Label(title, 37)
            Label(value, 37, amber)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            for (direction in listOf(-1, 1)) {
                val enabled = if (direction < 0) less else more
                Button(
                    onClick = { if (enabled) change(direction) },
                    modifier = Modifier.size(286.dp, 84.dp)
                ) {
                    Label(if (direction < 0) "−" else "+", 48, if (enabled) ivory else Color.Gray)
                }
            }
        }
    }
}
