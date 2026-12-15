package com.fortemate.picochess.ui

/**
 * Row 0 faces Black, index 56 is a1. Use every DFEN snapshot, including captures and promotions.
 */
fun layout(dfen: String): Map<Int, Char> = buildMap {
    val ranks = dfen.substringBefore(' ').split('/')
    require(ranks.size == 8)
    ranks.forEachIndexed { row, rank ->
        var file = 0
        for (c in rank) when (c) {
            in '1'..'8' -> file += c.digitToInt()
            in "KQRBNPkqrbnp" -> {
                require(file < 8)
                put(row * 8 + file++, c)
            }
            else -> error("Invalid square")
        }
        require(file == 8)
    }
}

fun square(s: String): Int {
    require(s.length == 2 && s[0] in 'a'..'h' && s[1] in '1'..'8')
    return ('8' - s[1]) * 8 + (s[0] - 'a')
}
