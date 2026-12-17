package com.example.engine

/**
 * Exact Kotlin port of desktop `core::Composer` (`src/core/Composer.cpp`).
 *
 * Handles:
 * - Multi-level key resolution (`Base`, `Shift`, `AltGr`, `ShiftAltGr`)
 * - Dead-key buffering (`dots_above`, `dots_below`) + standalone flush on boundary/Space/Enter
 * - Multi-key Compose sequences (`AltGr+/`) with prefix matching and backspace editing
 * - Canonical mark ordering (`Normalizer.toNFC`) across rolling 16-codepoint context window
 * - Longest-first ligature replacement
 * - Safe `expectedDelete` + `backspacesUtf16` reconciliation against cursor desync
 */
data class KeyInput(
    val vk: String,
    val shift: Boolean = false,
    val altGr: Boolean = false,
    val caps: Boolean = false
)

data class EmitOp(
    val suppress: Boolean = false,
    val backspaces: Int = 0,
    val backspacesUtf16: Int = 0,
    val expectedDelete: List<Int> = emptyList(),
    val insert: List<Int> = emptyList(),
    val rawCommit: List<Int> = emptyList()
) {
    val isEmpty: Boolean get() = backspaces == 0 && insert.isEmpty()
    val insertText: String get() = UnicodeUtils.codePointsToString(insert)
    val expectedDeleteText: String get() = UnicodeUtils.codePointsToString(expectedDelete)
    val rawCommitText: String get() = UnicodeUtils.codePointsToString(rawCommit)
}

class Composer(initialLayout: KeyboardLayout? = null) {

    companion object {
        const val WINDOW_SIZE = 16
        private val MODIFIER_VKS = setOf(
            "SHIFT", "LSHIFT", "RSHIFT", "CONTROL", "LCONTROL", "RCONTROL",
            "MENU", "LMENU", "RMENU", "ALT", "ALTGR", "CAPITAL", "CAPSLOCK"
        )
    }

    var layout: KeyboardLayout? = initialLayout
        set(value) {
            field = value
            reset()
        }

    private var recent: MutableList<Int> = ArrayList(WINDOW_SIZE + 4)
    private var pendingDeadKey: String = ""
    private var composing: Boolean = false
    private var composeBuf: MutableList<Int> = ArrayList()

    val isDeadPending: Boolean get() = pendingDeadKey.isNotEmpty()
    val activeDeadKeyName: String get() = pendingDeadKey
    val isComposing: Boolean get() = composing
    val composeBuffer: List<Int> get() = composeBuf.toList()
    val window: List<Int> get() = recent.toList()

    fun reset() {
        recent.clear()
        pendingDeadKey = ""
        composing = false
        composeBuf.clear()
    }

    fun resetContext() {
        recent.clear()
    }

    fun cancelPending(): Boolean {
        val hadPending = composing || pendingDeadKey.isNotEmpty()
        composing = false
        composeBuf.clear()
        pendingDeadKey = ""
        return hadPending
    }

    /**
     * Commits direct codepoints (e.g. from mobile long-press alternates or symbol/ligature panel)
     * through the same dead-key, NFC normalization, ligature, and rolling-window pipeline.
     */
    fun commitDirect(codePoints: List<Int>): EmitOp {
        if (codePoints.isEmpty()) return EmitOp(suppress = true)

        if (composing) {
            return handleCompose(codePoints)
        }

        val currentLayout = layout
        var produced = codePoints
        if (pendingDeadKey.isNotEmpty() && currentLayout != null) {
            val dk = currentLayout.deadKey(pendingDeadKey)
            pendingDeadKey = ""
            if (dk != null) {
                val nextCp = produced.firstOrNull() ?: 0
                val composed = dk.compositions[nextCp]
                produced = if (composed != null) {
                    composed + produced.drop(1)
                } else {
                    dk.standalone + produced
                }
            }
        }
        return commit(produced)
    }

    fun triggerDeadKey(deadKeyName: String): EmitOp {
        val currentLayout = layout ?: return EmitOp(suppress = true)
        var op = EmitOp(suppress = true)
        if (pendingDeadKey.isNotEmpty()) {
            val prev = currentLayout.deadKey(pendingDeadKey)
            if (prev != null && prev.standalone.isNotEmpty()) {
                op = commit(prev.standalone)
            }
        }
        composing = false
        composeBuf.clear()
        pendingDeadKey = deadKeyName
        return op.copy(suppress = true)
    }

    fun triggerCompose(): EmitOp {
        val currentLayout = layout ?: return EmitOp(suppress = true)
        var op = EmitOp(suppress = true)
        if (pendingDeadKey.isNotEmpty()) {
            val prev = currentLayout.deadKey(pendingDeadKey)
            if (prev != null && prev.standalone.isNotEmpty()) {
                op = commit(prev.standalone)
            }
            pendingDeadKey = ""
        }
        composing = true
        composeBuf.clear()
        return op.copy(suppress = true)
    }

    fun process(input: KeyInput): EmitOp {
        val currentLayout = layout ?: return EmitOp()
        val vk = KeyboardLayout.normalizeVk(input.vk)
        if (vk in MODIFIER_VKS) return EmitOp()

        // ---- Compose mode ----
        if (composing) {
            if (vk == "BACK") {
                if (composeBuf.isNotEmpty()) composeBuf.removeAt(composeBuf.lastIndex)
                else composing = false
                return EmitOp(suppress = true)
            }
            if (vk == "ESCAPE") {
                composing = false
                composeBuf.clear()
                return EmitOp(suppress = true)
            }
            val ca = currentLayout.resolve(vk, input.shift, input.altGr, input.caps)
            if (ca != null && ca.kind == ActionKind.EMIT && ca.output.isNotEmpty()) {
                return handleCompose(ca.output)
            }
            composing = false
            composeBuf.clear()
        }

        // ---- Editing keys ----
        if (vk == "BACK") {
            if (pendingDeadKey.isNotEmpty()) {
                pendingDeadKey = ""
                return EmitOp(suppress = true)
            }
            if (recent.isNotEmpty()) {
                recent.removeAt(recent.lastIndex)
            }
            return EmitOp(suppress = false)
        }

        if (vk == "ESCAPE") {
            if (pendingDeadKey.isNotEmpty()) {
                pendingDeadKey = ""
                return EmitOp(suppress = true)
            }
        }

        if (vk == "ENTER" || vk == "TAB") {
            var op = EmitOp(suppress = false)
            if (pendingDeadKey.isNotEmpty()) {
                val dk = currentLayout.deadKey(pendingDeadKey)
                val standalone = dk?.standalone ?: emptyList()
                pendingDeadKey = ""
                if (standalone.isNotEmpty()) {
                    op = commit(standalone)
                }
            }
            recent.clear()
            return op.copy(suppress = false)
        }

        if (vk == "SPACE") {
            if (pendingDeadKey.isNotEmpty() && !input.altGr) {
                val dk = currentLayout.deadKey(pendingDeadKey)
                val standalone = dk?.standalone ?: emptyList()
                pendingDeadKey = ""
                return commit(standalone)
            }
            if (currentLayout.resolve(vk, input.shift, input.altGr, input.caps) == null) {
                recent.clear()
                return EmitOp(suppress = false)
            }
        }

        // ---- Layout lookup ----
        val action = currentLayout.resolve(vk, input.shift, input.altGr, input.caps)
        if (action == null) {
            if (pendingDeadKey.isNotEmpty()) {
                val dk = currentLayout.deadKey(pendingDeadKey)
                val standalone = dk?.standalone ?: emptyList()
                pendingDeadKey = ""
                val op = if (standalone.isNotEmpty()) commit(standalone) else EmitOp()
                recent.clear()
                return op.copy(suppress = false)
            }
            recent.clear()
            return EmitOp(suppress = false)
        }

        return when (action.kind) {
            ActionKind.COMPOSE -> triggerCompose()
            ActionKind.DEAD_KEY -> triggerDeadKey(action.deadKey)
            ActionKind.EMIT -> {
                var produced = action.output
                if (pendingDeadKey.isNotEmpty()) {
                    val dk = currentLayout.deadKey(pendingDeadKey)
                    pendingDeadKey = ""
                    if (dk != null) {
                        val nextCp = produced.firstOrNull() ?: 0
                        val composed = dk.compositions[nextCp]
                        produced = if (composed != null) {
                            composed + produced.drop(1)
                        } else {
                            dk.standalone + produced
                        }
                    }
                }
                commit(produced)
            }
            ActionKind.NONE -> EmitOp(suppress = false)
        }
    }

    private fun handleCompose(produced: List<Int>): EmitOp {
        val currentLayout = layout ?: return EmitOp(suppress = true)
        composeBuf.addAll(produced)
        val (match, out) = currentLayout.composeLookup(composeBuf)
        return when (match) {
            ComposeMatch.EXACT -> {
                composing = false
                composeBuf.clear()
                commit(out)
            }
            ComposeMatch.PREFIX -> EmitOp(suppress = true)
            ComposeMatch.NONE -> {
                composing = false
                composeBuf.clear()
                EmitOp(suppress = true)
            }
        }
    }

    private fun applyLigatures(text: List<Int>): List<Int> {
        val currentLayout = layout ?: return text
        var current = text
        for (guard in 0 until 8) {
            val lig = currentLayout.matchLigature(current) ?: break
            if (lig.sequence == lig.result) break
            current = current.subList(0, current.size - lig.sequence.size) + lig.result
        }
        return current
    }

    private fun commit(produced: List<Int>): EmitOp {
        val currentLayout = layout
        var standalone = produced
        if (currentLayout != null && currentLayout.normalize) {
            standalone = Normalizer.toNFC(standalone)
        }
        standalone = applyLigatures(standalone)

        val base = recent.toList()
        var processed = base + produced
        if (currentLayout != null && currentLayout.normalize) {
            processed = Normalizer.toNFC(processed)
        }
        processed = applyLigatures(processed)

        val p = commonPrefixLength(base, processed)
        val expectedDelete = base.subList(p, base.size)
        val insert = processed.subList(p, processed.size)

        val updatedWindow = if (processed.size > WINDOW_SIZE) {
            processed.subList(processed.size - WINDOW_SIZE, processed.size)
        } else {
            processed
        }
        recent = updatedWindow.toMutableList()

        return EmitOp(
            suppress = true,
            backspaces = expectedDelete.size,
            backspacesUtf16 = UnicodeUtils.utf16Length(expectedDelete),
            expectedDelete = expectedDelete,
            insert = insert,
            rawCommit = standalone
        )
    }

    private fun commonPrefixLength(a: List<Int>, b: List<Int>): Int {
        val lim = minOf(a.size, b.size)
        var i = 0
        while (i < lim && a[i] == b[i]) i++
        return i
    }
}
