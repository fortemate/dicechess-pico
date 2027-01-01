package com.fortemate.picochess.ui

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.fortemate.picochess.R
import kotlinx.coroutines.*

@Composable
internal fun TutorialOffer(choose: (Boolean) -> Unit) {
    Column(
        Modifier.background(ink, RoundedCornerShape(54.dp)).padding(48.dp).size(564.dp, 940.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Label("D I C E   C H E S S", 39, mint)
        Portrait(230)
        Label("New to Dice Chess?", 52)
        Label(
            "I'm Thinkle. Try six short lessons on the board, from your first roll to taking the king.",
            38
        )
        Option("Learn to play") { choose(true) }
        Option("Skip") { choose(false) }
    }
}

@Composable
private fun Portrait(size: Int) {
    Image(painterResource(R.drawable.thinkle), "Thinkle", Modifier.size(size.dp))
}

private enum class Stage {
    READY,
    ROLLING,
    CHOOSE,
    MOVING,
    DONE,
    RETRY
}

private class Tutor(val board: SpatialBoard, val tray: DiceTray, val scope: CoroutineScope) {
    var lesson by mutableStateOf(Lesson.PAWNS)
    var stage by mutableStateOf(Stage.READY)
    var choice by mutableStateOf<Choice?>(null)
    var cards by mutableStateOf(emptyList<Die>())
    var notice by mutableStateOf<String?>(null)
    private lateinit var game: PlayerGame
    private lateinit var turn: Turn

    fun start(next: Lesson) {
        if (stage == Stage.MOVING || stage == Stage.ROLLING) return
        lesson = next
        stage = Stage.READY
        choice = null
        cards = emptyList()
        notice = null
        board.reset(next.start)
        tray.readyDice()
        tray.rollPrompt.show()
    }

    private fun update(next: Choice?, slot: Int? = null) {
        notice = null
        if (slot != null && next !== choice) tray.sounds.play(GameCue.DIE)
        choice = next
        board.hints(next)
        cards = turn.feedback(next, previous = cards, preferred = slot)
        tray.feedback(cards)
    }

    private fun advance(action: suspend () -> Unit) {
        notice = null
        scope.launch {
            try {
                action()
                val moves = game.legal()
                update(if (moves.isEmpty()) null else Choice(moves))
                stage =
                    when {
                        moves.isNotEmpty() -> Stage.CHOOSE
                        lesson.achieved(turn) -> Stage.DONE
                        else -> Stage.RETRY
                    }
                Log.i("FortemateTutor", "$lesson $stage ${turn.trace()}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FortemateTutor", "Lesson stopped", e)
                stage = Stage.RETRY
                notice = "Lesson interrupted. Try again."
            }
        }
    }

    fun roll() {
        if (stage != Stage.READY) return
        stage = Stage.ROLLING
        tray.rollPrompt.hide()
        advance {
            tray.practiceRoll(lesson.dice)
            turn =
                withContext(Dispatchers.Default) {
                    game = lesson.newGame()
                    game.roll(lesson.dice)
                }
        }
    }

    fun die(slot: Int) {
        if (stage == Stage.READY) return roll()
        if (stage != Stage.CHOOSE) return
        val current = choice ?: return
        val die = cards[slot]
        when (die.state) {
            DieState.BLOCKED -> notice = "${die.name} is blocked. Try a mint card."
            DieState.USED -> notice = "That die is spent."
            DieState.READY -> update(current.filterBy(die.face, turn.position), slot)
            DieState.SELECTED -> update(Choice(current.legal))
        }
    }

    fun pick(square: String) {
        if (stage != Stage.CHOOSE) return
        val current = choice ?: return
        val (next, move) = current.pick(square)
        if (move == null) {
            if (next !== current) update(next)
            else if (square != current.from) notice = "Try a highlighted square."
            return
        }
        stage = Stage.MOVING
        board.hints(null)
        advance {
            turn = withContext(Dispatchers.Default) { game.choose(turn.position, move) }
            board.show(turn.position, move)
        }
    }

    fun speech(): String =
        when (stage) {
            Stage.READY,
            Stage.ROLLING -> lesson.intro
            Stage.DONE ->
                if (lesson == Lesson.PASS) lesson.explanation + " " + lesson.success
                else lesson.success
            Stage.RETRY ->
                if (lesson.target != null && notice == null)
                    "A legal move, but you missed the target on ${lesson.target}. Try again!"
                else "Let's start this lesson over."
            else ->
                when {
                    turn.moves.isEmpty() -> lesson.explanation
                    lesson == Lesson.PAWNS ->
                        "Each dark card is a spent die. You can move the same pawn again."
                    else -> "Watch the mint cards. Which piece can move now?"
                }
        }

    fun task(): String =
        notice
            ?: when (stage) {
                Stage.READY -> "Tap a die in the tray."
                Stage.ROLLING -> "Practice roll…"
                Stage.MOVING -> "Moving…"
                Stage.RETRY -> "Let's try once more."
                Stage.DONE ->
                    if (lesson == Lesson.KING) "Ready for a real game?" else "Lesson complete"
                Stage.CHOOSE ->
                    when {
                        choice?.from == null -> "Tap a glowing piece."
                        lesson.target != null -> "Tap the coral ring on ${lesson.target}."
                        else -> "Tap a mint dot to move."
                    }
            }
}

@Composable
internal fun TutorialPanel(
    board: SpatialBoard,
    tray: DiceTray,
    play: () -> Unit,
    leave: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val tutor = remember(board, tray) { Tutor(board, tray, scope) }
    DisposableEffect(tutor) {
        tutor.start(Lesson.PAWNS)
        board.input = tutor::pick
        tray.input = tutor::die
        onDispose {
            board.input = null
            tray.input = null
            tray.rollPrompt.hide()
            tray.preview(null)
            tray.readyDice()
            board.hints(null)
        }
    }
    val lesson = tutor.lesson
    Column(
        Modifier.background(ink, RoundedCornerShape(54.dp)).padding(46.dp).size(590.dp, 1050.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Portrait(132)
            Column {
                Label("THINKLE    /    ${lesson.ordinal + 1} of ${Lesson.entries.size}", 30, mint)
                Label(lesson.title, 46)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (step in Lesson.entries) {
                val color =
                    if (step < lesson) mint else if (step == lesson) amber else Color(0xff36505a)
                Spacer(Modifier.weight(1f).height(8.dp).background(color, RoundedCornerShape(4.dp)))
            }
        }
        Box(
            Modifier.fillMaxWidth()
                .background(Color(0xff203844), RoundedCornerShape(30.dp))
                .padding(24.dp)
        ) {
            Label(tutor.speech(), 40)
        }
        DieCards(tutor.cards, tutor::die)
        Label(tutor.task(), 40, amber)
        LessonControls(tutor, play)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Option("Main menu", 288) { leave() }
            val next = Lesson.entries.getOrNull(lesson.ordinal + 1)
            if (next == null || tutor.stage == Stage.DONE) {
                Option("Repeat", 288) { tutor.start(lesson) }
            } else {
                Option("Skip lesson", 288) { tutor.start(next) }
            }
        }
    }
}

@Composable
private fun LessonControls(tutor: Tutor, play: () -> Unit) {
    val lesson = tutor.lesson
    when (tutor.stage) {
        Stage.READY -> Option("Roll dice", 590, tutor::roll)
        Stage.ROLLING,
        Stage.MOVING -> Spacer(Modifier.height(88.dp))
        Stage.CHOOSE -> {
            val current = tutor.choice ?: return
            val example = lesson.suggest(current)
            val action = if (current.from == null) "Select" else "Move to"
            val back = current.from != null || current.filterFace != null
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Option("$action $example", if (back) 342 else 590) {
                    if (current === tutor.choice) tutor.pick(example)
                }
                if (back) Option("Back", 236) { tutor.pick("Back") }
            }
        }
        Stage.RETRY -> Option("Try again", 590) { tutor.start(lesson) }
        Stage.DONE -> {
            val next = Lesson.entries.getOrNull(lesson.ordinal + 1)
            if (next == null) Option("Play white", 590, play)
            else
                Option(if (lesson == Lesson.PASS) "Pass turn" else "Next lesson", 590) {
                    tutor.start(next)
                }
        }
    }
}
