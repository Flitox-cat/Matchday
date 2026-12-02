package com.matchday.app.domain

/** One condition of a custom prediction on the final score (90 minutes). */
data class BetCondition(val kind: Kind, val option: String, val n: Int = 0, val m: Int = 0) {
    enum class Kind(val title: String) {
        RESULT("Result"), TOTAL("Total goals"), HOME_GOALS("Home goals"), AWAY_GOALS("Away goals"),
        BTTS("Both teams score"), MARGIN("Winning margin"), EXACT("Exact score"),
    }

    /** Text of the condition, e.g. "Over 2.5 goals". */
    fun label(home: String, away: String): String = when (kind) {
        Kind.RESULT -> when (option) {
            "HOME" -> "$home to win"; "DRAW" -> "Draw"; "AWAY" -> "$away to win"
            "1X" -> "$home or draw"; "X2" -> "$away or draw"; else -> "$home or $away (no draw)"
        }
        Kind.TOTAL -> when (option) { "OVER" -> "Over $n.5 goals"; "UNDER" -> "Under $n.5 goals"; else -> "Exactly $n goals" }
        Kind.HOME_GOALS -> "$home " + when (option) { "MIN" -> "$n or more goals"; "MAX" -> "$n or fewer goals"; else -> "exactly $n goals" }
        Kind.AWAY_GOALS -> "$away " + when (option) { "MIN" -> "$n or more goals"; "MAX" -> "$n or fewer goals"; else -> "exactly $n goals" }
        Kind.BTTS -> if (option == "YES") "Both teams to score" else "Not both teams to score"
        Kind.MARGIN -> (if (option == "HOME") home else away) + " to win by $n or more"
        Kind.EXACT -> "Exact score $n-$m"
    }

    fun test(h: Int, a: Int): Boolean = when (kind) {
        Kind.RESULT -> when (option) { "HOME" -> h > a; "DRAW" -> h == a; "AWAY" -> a > h; "1X" -> h >= a; "X2" -> a >= h; else -> h != a }
        Kind.TOTAL -> when (option) { "OVER" -> h + a > n; "UNDER" -> h + a <= n; else -> h + a == n }
        Kind.HOME_GOALS -> when (option) { "MIN" -> h >= n; "MAX" -> h <= n; else -> h == n }
        Kind.AWAY_GOALS -> when (option) { "MIN" -> a >= n; "MAX" -> a <= n; else -> a == n }
        Kind.BTTS -> (h > 0 && a > 0) == (option == "YES")
        Kind.MARGIN -> if (option == "HOME") h - a >= n else a - h >= n
        Kind.EXACT -> h == n && a == m
    }
}

/**
 * Chance that ALL conditions come true, from the match's goals model. The goals model gives how the
 * score is spread inside each result; that share is applied to the result chances shown on the match
 * page (home / draw / away), the same way as the app's combined bets.
 */
object CustomBet {
    fun probability(conds: List<BetCondition>, lh: Double, la: Double, pHome: Double, pDraw: Double, pAway: Double): Double {
        if (conds.isEmpty()) return 0.0
        val g = PredictionEngine.grid(lh, la)
        fun p(pred: (Int, Int) -> Boolean): Double { var s = 0.0; for (x in g.indices) for (y in g[x].indices) if (pred(x, y)) s += g[x][y]; return s }
        val all: (Int, Int) -> Boolean = { x, y -> conds.all { it.test(x, y) } }
        var total = 0.0
        for ((res, pr) in listOf<Pair<(Int, Int) -> Boolean, Double>>({ x: Int, y: Int -> x > y } to pHome, { x: Int, y: Int -> x == y } to pDraw, { x: Int, y: Int -> y > x } to pAway)) {
            val base = p(res)
            if (base > 1e-9) total += p { x, y -> res(x, y) && all(x, y) } / base * pr
        }
        return total.coerceIn(0.0, 1.0)
    }
}
