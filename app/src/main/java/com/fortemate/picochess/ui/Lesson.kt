package com.fortemate.picochess.ui

/** Fixed exercises from Dice Chess TV. The engine still decides every legal move. */
internal enum class Lesson(
    val title: String,
    val dice: List<Int>,
    val intro: String,
    val explanation: String,
    val success: String,
    val start: String = START,
    val target: String? = null
) {
    PAWNS(
        "Roll and move",
        listOf(1, 1, 1),
        "You play White. These practice rolls are fixed so we can learn together.",
        "One pip means pawn. Each die gives you one move.",
        "Three dice, three moves! Now Black would roll."
    ),
    KNIGHT(
        "Only the knight",
        listOf(5, 3, 2),
        "This time, only one of your three dice will be useful.",
        "The queen and bishop can't get out. A knight can jump!",
        "No moves left. The grey dice go unused."
    ),
    OPEN(
        "Clear the way",
        listOf(1, 3, 5),
        "Can a blocked die become playable? Watch the grey cards.",
        "Move a pawn that opens a path. You must use every die you can.",
        "You freed the bishop and queen in one turn!"
    ),
    PASS(
        "A blocked roll",
        listOf(5, 4, 6),
        "What if none of your pieces can use the dice?",
        "The queen, rook and king are trapped.",
        "No legal moves. In a game your turn passes automatically."
    ),
    CAPTURE(
        "Take a piece",
        listOf(4, 5, 3),
        "Only your rook can move. Take the black pawn on d5.",
        "Tap the rook on d1. A coral ring marks a capture.",
        "Your rook took the pawn and landed on d5.",
        "4k3/8/8/3p4/8/8/8/3RK3 w - - 0 1",
        "d5"
    ),
    KING(
        "Take the king",
        listOf(4, 5, 3),
        "One last challenge. Can your rook take the black king?",
        "There is no check warning. Capture the king on a8 to win.",
        "You win! Taking the king ends the game immediately.",
        "k7/8/8/8/8/8/8/R3K3 w - - 0 1",
        "a8"
    );

    fun newGame() = PlayerGame(42, start)

    fun achieved(turn: Turn): Boolean =
        when (this) {
            PAWNS,
            OPEN -> turn.moves.size == 3
            KNIGHT -> turn.moves.size == 1
            PASS -> turn.moves.isEmpty()
            CAPTURE -> turn.moves.lastOrNull()?.takeLast(2) == target
            KING -> turn.result == 0
        }

    // One example for the panel. Every other legal choice remains available on the board.
    fun suggest(choice: Choice): String {
        val options = choice.options
        val priorities =
            if (choice.from == null) listOf("e2", "g1") else listOfNotNull(target, "e4", "f3")
        return priorities.firstOrNull { it in options } ?: options.first()
    }
}
