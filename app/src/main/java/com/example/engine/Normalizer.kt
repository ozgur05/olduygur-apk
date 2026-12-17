package com.example.engine

/**
 * Exact Kotlin port of desktop `core::normalizer` (`src/core/Normalizer.cpp`).
 *
 * Ensures combining marks on Old Uyghur letters are placed in canonical Unicode order:
 * Below marks (CCC = 220: U+10F83, U+10F85) always sort before Above marks
 * (CCC = 230: U+10F82, U+10F84), matching HarfBuzz `Ougr` mark attachment.
 */
object Normalizer {

    private val cccTable: Map<Int, Int> = mapOf(
        // Curated Latin combining marks
        0x0300 to 230, 0x0301 to 230, 0x0302 to 230, 0x0303 to 230,
        0x0304 to 230, 0x0306 to 230, 0x0307 to 230, 0x0308 to 230,
        0x030A to 230, 0x030B to 230, 0x030C to 230, 0x0327 to 202,
        0x0328 to 202, 0x0323 to 220, 0x0324 to 220, 0x0325 to 220,
        0x0331 to 220, 0x0332 to 220,
        // Old Uyghur combining marks (U+10F82..U+10F85)
        0x10F82 to 230, // COMBINING DOT ABOVE
        0x10F83 to 220, // COMBINING DOT BELOW
        0x10F84 to 230, // COMBINING TWO DOTS ABOVE
        0x10F85 to 220  // COMBINING TWO DOTS BELOW
    )

    private val composePairs: Map<Long, Int> = mapOf(
        pairKey(0x0041, 0x0308) to 0x00C4, pairKey(0x0061, 0x0308) to 0x00E4,
        pairKey(0x004F, 0x0308) to 0x00D6, pairKey(0x006F, 0x0308) to 0x00F6,
        pairKey(0x0055, 0x0308) to 0x00DC, pairKey(0x0075, 0x0308) to 0x00FC,
        pairKey(0x0041, 0x0301) to 0x00C1, pairKey(0x0061, 0x0301) to 0x00E1,
        pairKey(0x0045, 0x0301) to 0x00C9, pairKey(0x0065, 0x0301) to 0x00E9,
        pairKey(0x0041, 0x0300) to 0x00C0, pairKey(0x0061, 0x0300) to 0x00E0,
        pairKey(0x004E, 0x0303) to 0x00D1, pairKey(0x006E, 0x0303) to 0x00F1,
        pairKey(0x0043, 0x0327) to 0x00C7, pairKey(0x0063, 0x0327) to 0x00E7
    )

    private fun pairKey(a: Int, b: Int): Long = (a.toLong() shl 32) or (b.toLong() and 0xFFFFFFFFL)

    fun combiningClass(cp: Int): Int = cccTable[cp] ?: 0

    fun canonicalOrder(input: List<Int>): List<Int> {
        if (input.size <= 1) return input
        val out = input.toMutableList()
        var i = 0
        val n = out.size
        while (i < n) {
            if (combiningClass(out[i]) == 0) {
                i++
                continue
            }
            var j = i
            while (j < n && combiningClass(out[j]) != 0) j++
            // Stable bubble sort within combining-mark run
            for (a in i until j) {
                for (b in i until (j - 1 - (a - i))) {
                    if (combiningClass(out[b]) > combiningClass(out[b + 1])) {
                        val tmp = out[b]
                        out[b] = out[b + 1]
                        out[b + 1] = tmp
                    }
                }
            }
            i = j
        }
        return out
    }

    fun compose(input: List<Int>): List<Int> {
        if (input.isEmpty()) return emptyList()
        val out = ArrayList<Int>(input.size)
        var lastStarter = -1
        var lastCcc = -1
        for (cp in input) {
            val ccc = combiningClass(cp)
            if (lastStarter >= 0 && ccc > 0 && ccc > lastCcc) {
                val composed = composePairs[pairKey(out[lastStarter], cp)]
                if (composed != null) {
                    out[lastStarter] = composed
                    continue
                }
            }
            out.add(cp)
            if (ccc == 0) {
                lastStarter = out.size - 1
                lastCcc = 0
            } else {
                lastCcc = ccc
            }
        }
        return out
    }

    fun toNFC(input: List<Int>): List<Int> = compose(canonicalOrder(input))
}
