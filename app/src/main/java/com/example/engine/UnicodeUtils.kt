package com.example.engine

/**
 * Surrogate-pair safe Unicode utilities and complete 32-codepoint catalog
 * for QochoOldUyghur-Regular v1.002 and AncientUyghurKeyboard v1.2.1.
 */
object UnicodeUtils {

    fun codePointsToString(codePoints: List<Int>): String {
        if (codePoints.isEmpty()) return ""
        val sb = StringBuilder(codePoints.size * 2)
        for (cp in codePoints) {
            if (Character.isValidCodePoint(cp)) {
                sb.appendCodePoint(cp)
            } else {
                sb.append('\uFFFD')
            }
        }
        return sb.toString()
    }

    fun codePointToString(cp: Int): String =
        if (Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else "\uFFFD"

    fun stringToCodePoints(text: CharSequence): List<Int> {
        if (text.isEmpty()) return emptyList()
        val result = ArrayList<Int>(text.length)
        var i = 0
        while (i < text.length) {
            val cp = Character.codePointAt(text, i)
            result.add(cp)
            i += Character.charCount(cp)
        }
        return result
    }

    fun utf16Length(codePoints: List<Int>): Int {
        var total = 0
        for (cp in codePoints) {
            total += if (cp > 0xFFFF) 2 else 1
        }
        return total
    }

    /**
     * Returns the UTF-16 code unit count (1 or 2) of the final Unicode codepoint in [text].
     * Essential for deleting supplementary-plane Old Uyghur characters (U+10F70..U+10F89, U+10AF2)
     * without leaving orphaned surrogates.
     */
    fun lastCodePointUtf16Length(text: CharSequence?): Int {
        if (text.isNullOrEmpty()) return 1
        val last = text[text.length - 1]
        if (Character.isLowSurrogate(last) && text.length >= 2 &&
            Character.isHighSurrogate(text[text.length - 2])
        ) {
            return 2
        }
        return 1
    }

    /**
     * Returns the UTF-16 code unit count (1 or 2) of the leading Unicode codepoint in [text].
     */
    fun firstCodePointUtf16Length(text: CharSequence?): Int {
        if (text.isNullOrEmpty()) return 1
        val first = text[0]
        if (Character.isHighSurrogate(first) && text.length >= 2 &&
            Character.isLowSurrogate(text[1])
        ) {
            return 2
        }
        return 1
    }

    fun formatCodePoint(cp: Int): String =
        "U+" + cp.toString(16).uppercase().padStart(4, '0')

    /**
     * Parses a token from desktop layout JSON:
     * - "U+10F70" / "u+10f70"
     * - "0x10F70" / "0X10F70"
     * - Literal string (one or more codepoints)
     */
    fun parseTokenToCodePoints(token: String): List<Int> {
        val trimmed = token.trim()
        if (trimmed.length >= 3 &&
            (trimmed.startsWith("U+", ignoreCase = true) || trimmed.startsWith("0x", ignoreCase = true))
        ) {
            val hex = trimmed.substring(2)
            val parsed = hex.toIntOrNull(16)
            if (parsed != null && Character.isValidCodePoint(parsed)) {
                return listOf(parsed)
            }
        }
        return stringToCodePoints(token)
    }
}

enum class GlyphCategory(val label: String) {
    LETTER("Letters (U+10F70–U+10F81)"),
    COMBINING_MARK("Combining Marks (U+10F82–U+10F85)"),
    PUNCTUATION("Punctuation (U+10F86–U+10F89, U+10AF2)"),
    SHAPING("Shaping & Layout Controls")
}

data class OldUyghurGlyphInfo(
    val codePoint: Int,
    val name: String,
    val shortLabel: String,
    val phoneticKey: String,
    val qwertyKey: String,
    val category: GlyphCategory,
    val notes: String = ""
) {
    val glyph: String get() = UnicodeUtils.codePointToString(codePoint)
    val hex: String get() = UnicodeUtils.formatCodePoint(codePoint)
}

/**
 * All 32 codepoints supported by QochoOldUyghur-Regular v1.002 & desktop v1.2.1.
 */
object OldUyghurCatalog {

    val allGlyphs: List<OldUyghurGlyphInfo> = listOf(
        // 18 Old Uyghur Letters (U+10F70..U+10F81)
        OldUyghurGlyphInfo(0x10F70, "OLD UYGHUR LETTER ALEPH", "a / ä", "A", "Q / L", GlyphCategory.LETTER, "Dual-joining vowel carrier"),
        OldUyghurGlyphInfo(0x10F71, "OLD UYGHUR LETTER BETH", "v / w", "V / W", "W / Z", GlyphCategory.LETTER, "Dual-joining labial fricative"),
        OldUyghurGlyphInfo(0x10F72, "OLD UYGHUR LETTER GIMEL-HETH", "g / q / γ", "G / Q", "E / X", GlyphCategory.LETTER, "Dual-joining velar/uvular; takes dots above/below"),
        OldUyghurGlyphInfo(0x10F73, "OLD UYGHUR LETTER WAW", "o / u / ö / ü", "O / U", "R / C", GlyphCategory.LETTER, "Right-joining rounded vowel"),
        OldUyghurGlyphInfo(0x10F74, "OLD UYGHUR LETTER ZAYIN", "z", "Z", "T / V", GlyphCategory.LETTER, "Right-joining voiced sibilant"),
        OldUyghurGlyphInfo(0x10F75, "OLD UYGHUR LETTER FINAL HETH", "h (final)", "H", "Y / B", GlyphCategory.LETTER, "Final/isolated heth form"),
        OldUyghurGlyphInfo(0x10F76, "OLD UYGHUR LETTER YODH", "y / i / ï / e", "Y / I / E", "U / N", GlyphCategory.LETTER, "Dual-joining palatal/front vowel"),
        OldUyghurGlyphInfo(0x10F77, "OLD UYGHUR LETTER KAPH", "k / g", "K", "I / M", GlyphCategory.LETTER, "Dual-joining; forms ligatures with Lesh & Waw"),
        OldUyghurGlyphInfo(0x10F78, "OLD UYGHUR LETTER LAMEDH", "d / t", "D", "O", GlyphCategory.LETTER, "Dual-joining dental stop"),
        OldUyghurGlyphInfo(0x10F79, "OLD UYGHUR LETTER MEM", "m", "M", "P", GlyphCategory.LETTER, "Dual-joining nasal; forms ligature with Lesh"),
        OldUyghurGlyphInfo(0x10F7A, "OLD UYGHUR LETTER NUN", "n", "N", "A", GlyphCategory.LETTER, "Dual-joining nasal; often dotted"),
        OldUyghurGlyphInfo(0x10F7B, "OLD UYGHUR LETTER SAMEKH", "s", "S", "S", GlyphCategory.LETTER, "Dual-joining voiceless sibilant"),
        OldUyghurGlyphInfo(0x10F7C, "OLD UYGHUR LETTER PE", "p / b / f", "P / B / F", "D", GlyphCategory.LETTER, "Dual-joining; forms ligatures with Lesh & Waw"),
        OldUyghurGlyphInfo(0x10F7D, "OLD UYGHUR LETTER SADHE", "č / j", "C", "F", GlyphCategory.LETTER, "Dual-joining affricate"),
        OldUyghurGlyphInfo(0x10F7E, "OLD UYGHUR LETTER RESH", "r", "R", "G", GlyphCategory.LETTER, "Dual-joining liquid"),
        OldUyghurGlyphInfo(0x10F7F, "OLD UYGHUR LETTER SHIN", "š", "X / Shift+S", "H", GlyphCategory.LETTER, "Dual-joining postalveolar sibilant"),
        OldUyghurGlyphInfo(0x10F80, "OLD UYGHUR LETTER TAW", "t / d", "T", "J", GlyphCategory.LETTER, "Right-joining dental"),
        OldUyghurGlyphInfo(0x10F81, "OLD UYGHUR LETTER LESH", "l", "L", "K", GlyphCategory.LETTER, "Hooked resh / lateral; ligates after Kaph/Mem/Pe"),

        // 4 Combining Diacritical Marks (U+10F82..U+10F85)
        OldUyghurGlyphInfo(0x10F82, "OLD UYGHUR COMBINING DOT ABOVE", "dot ↑", "[ or ,", "[ or ,", GlyphCategory.COMBINING_MARK, "CCC=230; disambiguates n, q, ž"),
        OldUyghurGlyphInfo(0x10F83, "OLD UYGHUR COMBINING DOT BELOW", "dot ↓", "]", "]", GlyphCategory.COMBINING_MARK, "CCC=220; ordered before above marks"),
        OldUyghurGlyphInfo(0x10F84, "OLD UYGHUR COMBINING TWO DOTS ABOVE", "2 dots ↑", "Shift+[ / . / `", "Shift+[ / . / `", GlyphCategory.COMBINING_MARK, "CCC=230; q/γ or ž distinction"),
        OldUyghurGlyphInfo(0x10F85, "OLD UYGHUR COMBINING TWO DOTS BELOW", "2 dots ↓", "Shift+] / Shift+`", "Shift+] / Shift+`", GlyphCategory.COMBINING_MARK, "CCC=220; š / s distinction"),

        // 5 Punctuation Marks (U+10F86..U+10F89 + U+10AF2)
        OldUyghurGlyphInfo(0x10F86, "OLD UYGHUR PUNCTUATION BAR", "bar", "\\", "\\", GlyphCategory.PUNCTUATION, "Clause / phrase separator"),
        OldUyghurGlyphInfo(0x10F87, "OLD UYGHUR PUNCTUATION TWO BARS", "2 bars", "Shift+\\ or '", "Shift+\\ or '", GlyphCategory.PUNCTUATION, "Major sentence / verse divider"),
        OldUyghurGlyphInfo(0x10F88, "OLD UYGHUR PUNCTUATION TWO DOTS", "2 dots", ";", ";", GlyphCategory.PUNCTUATION, "Colon-like manuscript stop"),
        OldUyghurGlyphInfo(0x10F89, "OLD UYGHUR PUNCTUATION FOUR DOTS", "4 dots", "J or Shift+;", "Shift+;", GlyphCategory.PUNCTUATION, "Section / colophon terminator"),
        OldUyghurGlyphInfo(0x10AF2, "MANICHAEAN DOUBLE DOT WITHIN DOT", "manich.", "AltGr+M / AltGr+;", "AltGr+;", GlyphCategory.PUNCTUATION, "Historical Qocho/Manichaean rosette punctuation"),

        // 5 Shaping & Layout Controls
        OldUyghurGlyphInfo(0x0640, "ARABIC TATWEEL (KASHIDA)", "kashida", "AltGr+T / AltGr+\\", "AltGr+\\", GlyphCategory.SHAPING, "Baseline stroke elongation in Qocho font"),
        OldUyghurGlyphInfo(0x200D, "ZERO WIDTH JOINER (ZWJ)", "ZWJ", "AltGr+J / AltGr+=", "AltGr+=", GlyphCategory.SHAPING, "Forces contextual medial/initial/final join"),
        OldUyghurGlyphInfo(0x200C, "ZERO WIDTH NON-JOINER (ZWNJ)", "ZWNJ", "AltGr+N / AltGr+-", "AltGr+-", GlyphCategory.SHAPING, "Breaks contextual joining without space"),
        OldUyghurGlyphInfo(0x25CC, "DOTTED CIRCLE", "◌", "AltGr+[", "AltGr+[", GlyphCategory.SHAPING, "Placeholder base for standalone combining marks"),
        OldUyghurGlyphInfo(0x00A0, "NO-BREAK SPACE", "NBSP", "AltGr+Space", "AltGr+Space", GlyphCategory.SHAPING, "Calibrated 145-unit non-breaking word gap")
    )

    val requiredQochoCodePoints: Set<Int> = allGlyphs.map { it.codePoint }.toSet()

    /**
     * Classical Old Uyghur sample phrases (from Qocho / Müller 1908 Uigurica testing)
     * demonstrating contextual joining, combining marks, ligatures (K+L, P+L, M+L), and punctuation.
     */
    const val SAMPLE_TEXT: String =
        "\uD803\uDF70\uD803\uDF73\uD803\uDF76\uD803\uDF72\uD803\uDF84\uD803\uDF73\uD803\uDF7E " + // uyghur
            "\uD803\uDF7C\uD803\uDF76\uD803\uDF80\uD803\uDF76\uD803\uDF77 " + // bitig (script/book)
            "\uD803\uDF86 " + // punctuation bar
            "\uD803\uDF72\uD803\uDF84\uD803\uDF73\uD803\uDF7D\uD803\uDF73 " + // qocho
            "\uD803\uDF77\uD803\uDF81\uD803\uDF70\uD803\uDF79\uD803\uDF81\uD803\uDF7C\uD803\uDF81 " + // ligature showcase: K+L, M+L, P+L
            "\uD803\uDF89" // four dots
}
