package com.example.engine

/**
 * Exact Kotlin representation of desktop `core::KeyboardLayout` (`src/core/KeyboardLayout.hpp/.cpp`).
 */
data class LayoutMeta(
    val id: String,
    val name: String,
    val language: String = "oui",
    val description: String = "",
    val author: String = "",
    val version: Int = 1
)

enum class CapsMode {
    IGNORE,
    SHIFT_LETTERS,
    SWAP_SHIFT
}

enum class Level(val index: Int) {
    BASE(0),
    SHIFT(1),
    ALTGR(2),
    SHIFT_ALTGR(3)
}

enum class ActionKind {
    NONE,
    EMIT,
    DEAD_KEY,
    COMPOSE
}

data class KeyAction(
    val kind: ActionKind = ActionKind.NONE,
    val output: List<Int> = emptyList(),
    val deadKey: String = ""
) {
    companion object {
        val None = KeyAction(ActionKind.NONE)
        fun emit(codePoints: List<Int>) = KeyAction(ActionKind.EMIT, output = codePoints)
        fun dead(name: String) = KeyAction(ActionKind.DEAD_KEY, deadKey = name)
        fun compose() = KeyAction(ActionKind.COMPOSE)
    }
}

data class KeyDef(
    val vk: String,
    val cased: Boolean,
    val base: KeyAction = KeyAction.None,
    val shift: KeyAction = KeyAction.None,
    val altGr: KeyAction = KeyAction.None,
    val shiftAltGr: KeyAction = KeyAction.None
) {
    fun actionAt(level: Level): KeyAction = when (level) {
        Level.BASE -> base
        Level.SHIFT -> shift
        Level.ALTGR -> altGr
        Level.SHIFT_ALTGR -> shiftAltGr
    }

    fun allEmitCodePoints(): List<Int> = buildList {
        for (a in listOf(base, shift, altGr, shiftAltGr)) {
            if (a.kind == ActionKind.EMIT) addAll(a.output)
        }
    }
}

data class DeadKeyDef(
    val name: String,
    val standalone: List<Int>,
    val compositions: Map<Int, List<Int>>
)

data class LigatureDef(
    val sequence: List<Int>,
    val result: List<Int>
)

data class ComposeSequenceDef(
    val keys: List<Int>,
    val output: List<Int>
)

enum class ComposeMatch {
    NONE,
    PREFIX,
    EXACT
}

class KeyboardLayout(
    val meta: LayoutMeta,
    val capsMode: CapsMode,
    val normalize: Boolean,
    val keys: Map<String, KeyDef>,
    val deadKeys: Map<String, DeadKeyDef>,
    ligatures: List<LigatureDef>,
    val composeSequences: List<ComposeSequenceDef>
) {
    val ligatures: List<LigatureDef> = ligatures.sortedByDescending { it.sequence.size }

    private val composeExact: Map<List<Int>, List<Int>>
    private val composePrefix: Set<List<Int>>
    private val composeMaxLen: Int

    init {
        val exact = LinkedHashMap<List<Int>, List<Int>>()
        val prefixes = HashSet<List<Int>>()
        var maxLen = 0
        for (c in composeSequences) {
            if (c.keys.isEmpty()) continue
            exact[c.keys] = c.output
            for (i in 1 until c.keys.size) {
                prefixes.add(c.keys.subList(0, i))
            }
            if (c.keys.size > maxLen) maxLen = c.keys.size
        }
        composeExact = exact
        composePrefix = prefixes
        composeMaxLen = maxLen
    }

    fun key(vk: String): KeyDef? = keys[normalizeVk(vk)]

    fun deadKey(name: String): DeadKeyDef? = deadKeys[name]

    /**
     * Exact desktop `KeyboardLayout::resolve` modifier & fallback semantics:
     * - CapsLock respects `caps_mode` (Old Uyghur uses `ignore`).
     * - `ShiftAltGr` falls back to `AltGr`, NEVER to `Base`.
     * - `AltGr` NEVER falls back to `Base`.
     * - `Shift` falls back to `Base` ONLY for cased (A..Z) keys.
     */
    fun resolve(vk: String, shift: Boolean, altGr: Boolean, caps: Boolean = false): KeyAction? {
        val def = key(vk) ?: return null
        val effShift = when {
            !def.cased -> shift
            capsMode == CapsMode.IGNORE -> shift
            capsMode == CapsMode.SHIFT_LETTERS -> shift || caps
            capsMode == CapsMode.SWAP_SHIFT -> shift xor caps
            else -> shift
        }
        val level = when {
            effShift && altGr -> Level.SHIFT_ALTGR
            altGr -> Level.ALTGR
            effShift -> Level.SHIFT
            else -> Level.BASE
        }
        var action = def.actionAt(level)
        if (action.kind == ActionKind.NONE) {
            action = when {
                level == Level.SHIFT_ALTGR -> def.actionAt(Level.ALTGR)
                level == Level.SHIFT && def.cased -> def.actionAt(Level.BASE)
                else -> KeyAction.None
            }
        }
        return if (action.kind == ActionKind.NONE) null else action
    }

    fun matchLigature(recent: List<Int>): LigatureDef? {
        for (lig in ligatures) {
            val seq = lig.sequence
            if (seq.isEmpty() || recent.size < seq.size) continue
            val start = recent.size - seq.size
            var match = true
            for (i in seq.indices) {
                if (recent[start + i] != seq[i]) {
                    match = false
                    break
                }
            }
            if (match) return lig
        }
        return null
    }

    fun composeLookup(buffer: List<Int>): Pair<ComposeMatch, List<Int>> {
        if (buffer.isEmpty()) {
            return if (composeSequences.isEmpty()) ComposeMatch.NONE to emptyList()
            else ComposeMatch.PREFIX to emptyList()
        }
        if (buffer.size > composeMaxLen) return ComposeMatch.NONE to emptyList()
        composeExact[buffer]?.let { return ComposeMatch.EXACT to it }
        if (buffer in composePrefix) return ComposeMatch.PREFIX to emptyList()
        return ComposeMatch.NONE to emptyList()
    }

    fun reachableCodePoints(): Set<Int> {
        val set = HashSet<Int>()
        for (def in keys.values) {
            set.addAll(def.allEmitCodePoints())
        }
        for (cs in composeSequences) {
            set.addAll(cs.output)
        }
        return set
    }

    companion object {
        fun normalizeVk(raw: String): String {
            val upper = raw.trim().uppercase()
            return when (upper) {
                "SPACE", "VK_SPACE" -> "SPACE"
                "BACK", "BACKSPACE" -> "BACK"
                "ENTER", "RETURN" -> "ENTER"
                "TAB" -> "TAB"
                "ESC", "ESCAPE" -> "ESCAPE"
                "SEMICOLON" -> "OEM_1"
                "SLASH" -> "OEM_2"
                "GRAVE", "BACKTICK" -> "OEM_3"
                "LBRACKET" -> "OEM_4"
                "BACKSLASH" -> "OEM_5"
                "RBRACKET" -> "OEM_6"
                "QUOTE", "APOSTROPHE" -> "OEM_7"
                "COMMA" -> "OEM_COMMA"
                "PERIOD" -> "OEM_PERIOD"
                "MINUS" -> "OEM_MINUS"
                "PLUS", "EQUALS" -> "OEM_PLUS"
                else -> upper
            }
        }

        fun isCasedVk(canonicalVk: String): Boolean =
            canonicalVk.length == 1 && canonicalVk[0] in 'A'..'Z'
    }
}
