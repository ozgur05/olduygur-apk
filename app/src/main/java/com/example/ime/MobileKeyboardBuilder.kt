package com.example.ime

import com.example.engine.ActionKind
import com.example.engine.KeyboardLayout
import com.example.engine.UnicodeUtils

/**
 * Defines a single interactive key on the mobile keyboard, generated directly
 * from the active desktop [KeyboardLayout] JSON so mobile never drifts from desktop.
 */
data class AlternateOption(
    val label: String,
    val hint: String,
    val codePoints: List<Int>,
    val isOldUyghurGlyph: Boolean = true
)

sealed class MobileKeyAction {
    data class VirtualKey(val vk: String) : MobileKeyAction()
    data class DirectEmit(val codePoints: List<Int>) : MobileKeyAction()
    data class TriggerDeadKey(val name: String) : MobileKeyAction()
    data object TriggerCompose : MobileKeyAction()
    data object ToggleShift : MobileKeyAction()
    data object ToggleAltGr : MobileKeyAction()
    data object ToggleSymbols : MobileKeyAction()
    data object Backspace : MobileKeyAction()
    data object Enter : MobileKeyAction()
    data object Space : MobileKeyAction()
    data object SwitchIme : MobileKeyAction()
}

data class MobileKeySpec(
    val id: String,
    val label: String,
    val hint: String = "",
    val action: MobileKeyAction,
    val weight: Float = 1f,
    val isUyghurGlyph: Boolean = true,
    val isSpecial: Boolean = false,
    val isAccent: Boolean = false,
    val alternates: List<AlternateOption> = emptyList()
)

enum class KeyboardLayer {
    ALPHA,
    SYMBOLS
}

/**
 * Builds the 4-row mobile keyboard directly from a parsed desktop [KeyboardLayout]
 * (`old_uyghur.json` Phonetic or `old_uyghur_qwerty.json` QWERTY) plus rich long-press
 * alternates exposing every Shift, AltGr, shaping control, and ligature shortcut.
 */
object MobileKeyboardBuilder {

    private val ROW1_VKS = listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")
    private val ROW2_VKS = listOf("A", "S", "D", "F", "G", "H", "J", "K", "L")
    private val ROW3_VKS = listOf("Z", "X", "C", "V", "B", "N", "M")

    data class QuickStripItem(
        val id: String,
        val display: String,
        val hint: String,
        val codePoints: List<Int>,
        val isUyghurGlyph: Boolean = true
    )

    val quickCombineStrip: List<QuickStripItem> = listOf(
        QuickStripItem("dot_up", "\u25CC\uD803\uDF82", "1↑", listOf(0x10F82)),
        QuickStripItem("dot_dn", "\u25CC\uD803\uDF83", "1↓", listOf(0x10F83)),
        QuickStripItem("dots_up", "\u25CC\uD803\uDF84", "2↑", listOf(0x10F84)),
        QuickStripItem("dots_dn", "\u25CC\uD803\uDF85", "2↓", listOf(0x10F85)),
        QuickStripItem("bar", "\uD803\uDF86", "bar", listOf(0x10F86)),
        QuickStripItem("two_bars", "\uD803\uDF87", "2bar", listOf(0x10F87))
    )

    fun buildAlphaRows(
        layout: KeyboardLayout,
        shiftActive: Boolean,
        altGrActive: Boolean,
        enterLabel: String
    ): List<List<MobileKeySpec>> {
        val row1 = ROW1_VKS.map { buildLetterKey(layout, it, shiftActive, altGrActive) }
        val row2 = ROW2_VKS.map { buildLetterKey(layout, it, shiftActive, altGrActive) }

        val row3 = buildList {
            add(
                MobileKeySpec(
                    id = "key_shift",
                    label = if (shiftActive) "SHF" else "⇧",
                    hint = if (shiftActive) "ON" else "",
                    action = MobileKeyAction.ToggleShift,
                    weight = 1.45f,
                    isUyghurGlyph = false,
                    isSpecial = true,
                    isAccent = shiftActive
                )
            )
            for (vk in ROW3_VKS) {
                add(buildLetterKey(layout, vk, shiftActive, altGrActive))
            }
            add(
                MobileKeySpec(
                    id = "key_backspace",
                    label = "⌫",
                    action = MobileKeyAction.Backspace,
                    weight = 1.45f,
                    isUyghurGlyph = false,
                    isSpecial = true
                )
            )
        }

        val spaceLabel = when {
            altGrActive -> "NBSP"
            layout.meta.id == "old_uyghur_qwerty" -> "Qocho · QWERTY"
            else -> "Qocho · Phonetic"
        }

        val row4 = listOf(
            MobileKeySpec(
                id = "key_symbols",
                label = "?123",
                action = MobileKeyAction.ToggleSymbols,
                weight = 1.35f,
                isUyghurGlyph = false,
                isSpecial = true
            ),
            MobileKeySpec(
                id = "key_switch_ime",
                label = "🌐",
                action = MobileKeyAction.SwitchIme,
                weight = 1.0f,
                isUyghurGlyph = false,
                isSpecial = true
            ),
            MobileKeySpec(
                id = "key_altgr",
                label = "AltGr",
                hint = if (altGrActive) "ON" else "",
                action = MobileKeyAction.ToggleAltGr,
                weight = 1.15f,
                isUyghurGlyph = false,
                isSpecial = true,
                isAccent = altGrActive
            ),
            MobileKeySpec(
                id = "key_space",
                label = spaceLabel,
                action = MobileKeyAction.Space,
                weight = 3.5f,
                isUyghurGlyph = false,
                isSpecial = false,
                alternates = listOf(
                    AlternateOption("NBSP", "U+00A0", listOf(0x00A0), isOldUyghurGlyph = false),
                    AlternateOption("ـ", "Tatweel", listOf(0x0640), isOldUyghurGlyph = true)
                )
            ),
            MobileKeySpec(
                id = "key_punct",
                label = UnicodeUtils.codePointToString(0x10F86),
                hint = "\\",
                action = MobileKeyAction.DirectEmit(listOf(0x10F86)),
                weight = 1.0f,
                isUyghurGlyph = true,
                isSpecial = true,
                alternates = listOf(
                    AlternateOption("\uD803\uDF86", "Bar", listOf(0x10F86)),
                    AlternateOption("\uD803\uDF87", "2 Bars", listOf(0x10F87)),
                    AlternateOption("\uD803\uDF88", "2 Dots", listOf(0x10F88)),
                    AlternateOption("\uD803\uDF89", "4 Dots", listOf(0x10F89)),
                    AlternateOption("\uD802\uDEF2", "Manich.", listOf(0x10AF2))
                )
            ),
            MobileKeySpec(
                id = "key_enter",
                label = enterLabel,
                action = MobileKeyAction.Enter,
                weight = 1.45f,
                isUyghurGlyph = false,
                isSpecial = true,
                isAccent = true
            )
        )

        return listOf(row1, row2, row3, row4)
    }

    fun buildSymbolRows(enterLabel: String): List<List<MobileKeySpec>> {
        val row1 = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { d ->
            MobileKeySpec(
                id = "sym_$d",
                label = d,
                action = MobileKeyAction.VirtualKey(d),
                isUyghurGlyph = false
            )
        }

        val row2 = listOf(
            symKey("sym_dot_up", "\u25CC\uD803\uDF82", "dot↑", listOf(0x10F82), true),
            symKey("sym_dot_dn", "\u25CC\uD803\uDF83", "dot↓", listOf(0x10F83), true),
            symKey("sym_2dot_up", "\u25CC\uD803\uDF84", "2↑", listOf(0x10F84), true),
            symKey("sym_2dot_dn", "\u25CC\uD803\uDF85", "2↓", listOf(0x10F85), true),
            symKey("sym_bar", "\uD803\uDF86", "bar", listOf(0x10F86), true),
            symKey("sym_2bar", "\uD803\uDF87", "2bar", listOf(0x10F87), true),
            symKey("sym_2dot", "\uD803\uDF88", "2dot", listOf(0x10F88), true),
            symKey("sym_4dot", "\uD803\uDF89", "4dot", listOf(0x10F89), true),
            symKey("sym_manich", "\uD802\uDEF2", "man.", listOf(0x10AF2), true),
            symKey("sym_circle", "\u25CC", "base", listOf(0x25CC), true)
        )

        val row3 = listOf(
            symKey("sym_zwj", "ZWJ", "200D", listOf(0x200D), false, isSpecial = true),
            symKey("sym_zwnj", "ZWNJ", "200C", listOf(0x200C), false, isSpecial = true),
            symKey("sym_tatweel", "ـ", "0640", listOf(0x0640), true, isSpecial = true),
            symKey("sym_nbsp", "NBSP", "00A0", listOf(0x00A0), false, isSpecial = true),
            symKey("sym_lig_kl", "\uD803\uDF77\uD803\uDF81", "K+L", listOf(0x10F77, 0x10F81), true),
            symKey("sym_lig_ko", "\uD803\uDF77\uD803\uDF73", "K+O", listOf(0x10F77, 0x10F73), true),
            symKey("sym_lig_ml", "\uD803\uDF79\uD803\uDF81", "M+L", listOf(0x10F79, 0x10F81), true),
            symKey("sym_lig_pl", "\uD803\uDF7C\uD803\uDF81", "P+L", listOf(0x10F7C, 0x10F81), true),
            symKey("sym_lig_po", "\uD803\uDF7C\uD803\uDF73", "P+O", listOf(0x10F7C, 0x10F73), true),
            MobileKeySpec(
                id = "sym_backspace",
                label = "⌫",
                action = MobileKeyAction.Backspace,
                weight = 1.25f,
                isUyghurGlyph = false,
                isSpecial = true
            )
        )

        val row4 = listOf(
            MobileKeySpec(
                id = "sym_back_alpha",
                label = "ABC",
                action = MobileKeyAction.ToggleSymbols,
                weight = 1.35f,
                isUyghurGlyph = false,
                isSpecial = true
            ),
            MobileKeySpec(
                id = "sym_dead_up",
                label = "Dead ↑",
                hint = "`",
                action = MobileKeyAction.TriggerDeadKey("dots_above"),
                weight = 1.2f,
                isUyghurGlyph = false,
                isSpecial = true
            ),
            MobileKeySpec(
                id = "sym_dead_dn",
                label = "Dead ↓",
                hint = "~",
                action = MobileKeyAction.TriggerDeadKey("dots_below"),
                weight = 1.2f,
                isUyghurGlyph = false,
                isSpecial = true
            ),
            MobileKeySpec(
                id = "sym_compose",
                label = "Cmp",
                hint = "AltGr/",
                action = MobileKeyAction.TriggerCompose,
                weight = 1.05f,
                isUyghurGlyph = false,
                isSpecial = true
            ),
            MobileKeySpec(
                id = "sym_space",
                label = "Space",
                action = MobileKeyAction.Space,
                weight = 2.3f,
                isUyghurGlyph = false
            ),
            symKey("sym_dash", "-", "_", listOf('-'.code), false, alternates = listOf(
                AlternateOption("-", "minus", listOf('-'.code), false),
                AlternateOption("_", "under", listOf('_'.code), false),
                AlternateOption("=", "eq", listOf('='.code), false),
                AlternateOption("+", "plus", listOf('+'.code), false)
            )),
            symKey("sym_slash", "/", "?", listOf('/'.code), false, alternates = listOf(
                AlternateOption("/", "slash", listOf('/'.code), false),
                AlternateOption("?", "quest", listOf('?'.code), false),
                AlternateOption("<", "lt", listOf('<'.code), false),
                AlternateOption(">", "gt", listOf('>'.code), false),
                AlternateOption("\"", "quote", listOf('"'.code), false)
            )),
            MobileKeySpec(
                id = "sym_enter",
                label = enterLabel,
                action = MobileKeyAction.Enter,
                weight = 1.35f,
                isUyghurGlyph = false,
                isSpecial = true,
                isAccent = true
            )
        )

        return listOf(row1, row2, row3, row4)
    }

    private fun symKey(
        id: String,
        label: String,
        hint: String,
        cps: List<Int>,
        isUyghur: Boolean,
        isSpecial: Boolean = false,
        alternates: List<AlternateOption> = emptyList()
    ): MobileKeySpec = MobileKeySpec(
        id = id,
        label = label,
        hint = hint,
        action = MobileKeyAction.DirectEmit(cps),
        isUyghurGlyph = isUyghur,
        isSpecial = isSpecial,
        alternates = alternates
    )

    private fun buildLetterKey(
        layout: KeyboardLayout,
        vk: String,
        shiftActive: Boolean,
        altGrActive: Boolean
    ): MobileKeySpec {
        val resolved = layout.resolve(vk, shiftActive, altGrActive, caps = false)
            ?: layout.resolve(vk, shift = false, altGr = false, caps = false)
        val cps = if (resolved?.kind == ActionKind.EMIT) resolved.output else emptyList()

        val label = formatDisplayForCodePoints(cps, fallback = vk)
        val isUyghur = cps.any { it in 0x10F70..0x10FAF || it == 0x10AF2 || it == 0x0640 }

        val alts = buildAlternatesForKey(layout, vk, cps)

        return MobileKeySpec(
            id = "key_${vk.lowercase()}",
            label = label,
            hint = vk,
            action = MobileKeyAction.VirtualKey(vk),
            isUyghurGlyph = isUyghur,
            alternates = alts
        )
    }

    private fun formatDisplayForCodePoints(cps: List<Int>, fallback: String): String {
        if (cps.isEmpty()) return fallback
        if (cps.size == 1) {
            return when (cps[0]) {
                0x200D -> "ZWJ"
                0x200C -> "ZWNJ"
                0x00A0 -> "NBSP"
                0x0640 -> "ـ"
                else -> UnicodeUtils.codePointToString(cps[0])
            }
        }
        return UnicodeUtils.codePointsToString(cps)
    }

    private fun buildAlternatesForKey(
        layout: KeyboardLayout,
        vk: String,
        primaryCps: List<Int>
    ): List<AlternateOption> {
        val result = ArrayList<AlternateOption>()
        val def = layout.key(vk)

        // Include Shift & AltGr desktop mappings automatically
        if (def != null) {
            if (def.shift.kind == ActionKind.EMIT && def.shift.output != primaryCps) {
                result.add(
                    AlternateOption(
                        label = formatDisplayForCodePoints(def.shift.output, ""),
                        hint = "Shift+$vk",
                        codePoints = def.shift.output,
                        isOldUyghurGlyph = def.shift.output.any { it >= 0x0640 }
                    )
                )
            }
            if (def.altGr.kind == ActionKind.EMIT && def.altGr.output != primaryCps) {
                val cp = def.altGr.output.firstOrNull() ?: 0
                val isControl = cp == 0x200C || cp == 0x200D || cp == 0x00A0
                result.add(
                    AlternateOption(
                        label = formatDisplayForCodePoints(def.altGr.output, ""),
                        hint = "AltGr+$vk",
                        codePoints = def.altGr.output,
                        isOldUyghurGlyph = !isControl
                    )
                )
            }
        }

        // Rich script-accurate alternates based on the primary Old Uyghur letter
        val primaryCp = primaryCps.firstOrNull()
        when (primaryCp) {
            0x10F70 -> { // ALEPH
                result.add(AlternateOption("\uD803\uDF70\uD803\uDF84", "ä / 2↑", listOf(0x10F70, 0x10F84)))
                result.add(AlternateOption("\uD803\uDF70\uD803\uDF82", "1↑", listOf(0x10F70, 0x10F82)))
            }
            0x10F72 -> { // GIMEL-HETH
                result.add(AlternateOption("\uD803\uDF72\uD803\uDF84", "q (2↑)", listOf(0x10F72, 0x10F84)))
                result.add(AlternateOption("\uD803\uDF72\uD803\uDF82", "γ (1↑)", listOf(0x10F72, 0x10F82)))
                result.add(AlternateOption("\uD803\uDF72\uD803\uDF83", "1↓", listOf(0x10F72, 0x10F83)))
            }
            0x10F74 -> { // ZAYIN
                result.add(AlternateOption("\uD803\uDF74\uD803\uDF82", "ž (1↑)", listOf(0x10F74, 0x10F82)))
                result.add(AlternateOption("\uD803\uDF74\uD803\uDF84", "2↑", listOf(0x10F74, 0x10F84)))
            }
            0x10F77 -> { // KAPH
                result.add(AlternateOption("\uD803\uDF77\uD803\uDF81", "K+L lig", listOf(0x10F77, 0x10F81)))
                result.add(AlternateOption("\uD803\uDF77\uD803\uDF73", "K+O lig", listOf(0x10F77, 0x10F73)))
            }
            0x10F79 -> { // MEM
                result.add(AlternateOption("\uD803\uDF79\uD803\uDF81", "M+L lig", listOf(0x10F79, 0x10F81)))
            }
            0x10F7A -> { // NUN
                result.add(AlternateOption("\uD803\uDF7A\uD803\uDF82", "n (1↑)", listOf(0x10F7A, 0x10F82)))
            }
            0x10F7B -> { // SAMEKH
                result.add(AlternateOption("\uD803\uDF7B\uD803\uDF85", "š (2↓)", listOf(0x10F7B, 0x10F85)))
            }
            0x10F7C -> { // PE
                result.add(AlternateOption("\uD803\uDF7C\uD803\uDF81", "P+L lig", listOf(0x10F7C, 0x10F81)))
                result.add(AlternateOption("\uD803\uDF7C\uD803\uDF73", "P+O lig", listOf(0x10F7C, 0x10F73)))
            }
            0x10F7F -> { // SHIN
                result.add(AlternateOption("\uD803\uDF7F\uD803\uDF85", "2↓", listOf(0x10F7F, 0x10F85)))
            }
            0x10F89 -> { // FOUR DOTS
                result.add(AlternateOption("\uD803\uDF88", "2 Dots", listOf(0x10F88)))
                result.add(AlternateOption("\uD803\uDF86", "Bar", listOf(0x10F86)))
                result.add(AlternateOption("\uD803\uDF87", "2 Bars", listOf(0x10F87)))
            }
        }
        return result.distinctBy { it.codePoints }
    }
}
