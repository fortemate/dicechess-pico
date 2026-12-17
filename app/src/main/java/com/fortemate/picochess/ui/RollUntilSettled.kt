package com.fortemate.picochess.ui

internal suspend fun rollUntilSettled(
    retrying: (Boolean) -> Unit,
    roll: suspend (Int) -> List<Int>?
): List<Int> {
    try {
        for (attempt in 1..5) {
            if (attempt == 2) retrying(true)
            roll(attempt)?.let {
                return it
            }
        }
        error("Dice did not settle")
    } finally {
        retrying(false)
    }
}
