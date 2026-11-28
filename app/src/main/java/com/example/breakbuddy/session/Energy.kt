package com.example.breakbuddy.session

/** Short or long break. */
enum class BreakKind { Short, Long }

/** Mochi's energy rules (0–100). Pure math, no Android, so it's easy to test. */
object Energy {
    const val FULL = 100f
    private const val SHORT_BREAK_STEP = 15f

    /**
     * During a focus block energy drains in a straight line
     * from [start] to 0 at the end of the block.
     */
    fun duringFocus(start: Float, elapsedMs: Long, blockMs: Long): Float {
        if (blockMs <= 0) return 0f
        val done = (elapsedMs.toFloat() / blockMs).coerceIn(0f, 1f)
        return start * (1f - done)
    }

    /** The break after focus block number [focusBlocksDone] is long every [longEvery] blocks. */
    fun breakKind(focusBlocksDone: Int, longEvery: Int): BreakKind =
        if (focusBlocksDone % longEvery == 0) BreakKind.Long else BreakKind.Short

    /**
     * Energy after finishing the break that follows focus block [focusBlocksDone].
     * Long break → 100 (and a new cycle starts).
     * Short break n in the cycle → 100 − 15 × (n − 1): 100, 85, 70…
     */
    fun afterBreak(focusBlocksDone: Int, longEvery: Int): Float {
        if (breakKind(focusBlocksDone, longEvery) == BreakKind.Long) return FULL
        val n = focusBlocksDone % longEvery // 1st, 2nd, 3rd… short break in this cycle
        return (FULL - SHORT_BREAK_STEP * (n - 1)).coerceAtLeast(0f)
    }
}
