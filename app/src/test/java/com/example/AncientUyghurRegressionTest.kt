package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.example.engine.Composer
import com.example.engine.KeyInput
import com.example.engine.LayoutJsonParser
import com.example.engine.Normalizer
import com.example.engine.OldUyghurCatalog
import com.example.engine.UnicodeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest

/**
 * Full desktop-parity regression tests and authentic QochoOldUyghur-Regular v1.002
 * binary font verification tests (ported from desktop `tests/test_composer.cpp` & `tests/test_v120.cpp`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AncientUyghurRegressionTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun bothDesktopLayoutsReachAll32QochoCodepoints() {
        val required = OldUyghurCatalog.requiredQochoCodePoints
        assertEquals(32, required.size)

        for (assetPath in listOf("layouts/old_uyghur.json", "layouts/old_uyghur_qwerty.json")) {
            val layout = LayoutJsonParser.loadFromAssets(context, assetPath)
            val reachable = layout.reachableCodePoints()
            for (cp in required) {
                assertTrue(
                    "Missing ${UnicodeUtils.formatCodePoint(cp)} in $assetPath",
                    cp in reachable
                )
            }
        }
    }

    @Test
    fun composerUnmappedAltGrPassesThroughAndAltGrSpaceEmitsNbsp() {
        val layout = LayoutJsonParser.loadFromAssets(context, "layouts/old_uyghur.json")
        val composer = Composer(layout)

        // A has Base=U+10F70 and NO AltGr -> AltGr+A passes through untouched
        val unmapped = composer.process(KeyInput("A", shift = false, altGr = true))
        assertFalse(unmapped.suppress)
        assertTrue(unmapped.isEmpty)

        // T has AltGr=U+0640 -> emits Tatweel even with CapsLock on
        val tatweel = composer.process(KeyInput("T", shift = false, altGr = true, caps = true))
        assertTrue(tatweel.suppress)
        assertEquals(listOf(0x0640), tatweel.insert)

        // Plain Space passes through; AltGr+Space emits U+00A0 No-Break Space
        val plainSpace = composer.process(KeyInput("SPACE", shift = false, altGr = false))
        assertFalse(plainSpace.suppress)
        assertTrue(plainSpace.isEmpty)

        val nbsp = composer.process(KeyInput("SPACE", shift = false, altGr = true))
        assertTrue(nbsp.suppress)
        assertEquals(listOf(0x00A0), nbsp.insert)
    }

    @Test
    fun composerDeadKeysComposeAndCancelCleanly() {
        val layout = LayoutJsonParser.loadFromAssets(context, "layouts/old_uyghur.json")
        val composer = Composer(layout)

        // Backtick (`) starts dots_above dead key; followed by G emits Gimel-Heth + Two Dots Above
        val dkStart = composer.process(KeyInput("OEM_3"))
        assertTrue(dkStart.suppress)
        assertTrue(composer.isDeadPending)

        val composed = composer.process(KeyInput("G"))
        assertFalse(composer.isDeadPending)
        assertEquals(listOf(0x10F72, 0x10F84), composed.insert)

        // Shift+Backtick starts dots_below on a fresh word boundary; Space flushes standalone U+10F85
        composer.resetContext()
        composer.process(KeyInput("OEM_3", shift = true))
        assertTrue(composer.isDeadPending)
        val standalone = composer.process(KeyInput("SPACE"))
        assertFalse(composer.isDeadPending)
        assertEquals(listOf(0x10F85), standalone.insert)

        // Backspace cancels pending dead key without deleting host text
        composer.process(KeyInput("OEM_3"))
        assertTrue(composer.isDeadPending)
        val bs = composer.process(KeyInput("BACK"))
        assertTrue(bs.suppress)
        assertFalse(composer.isDeadPending)
    }

    @Test
    fun composerCanonicalMarkReorderingComputesExactUtf16Backspaces() {
        val layout = LayoutJsonParser.loadFromAssets(context, "layouts/old_uyghur.json")
        val composer = Composer(layout)

        // Type Aleph (U+10F70), then Dot Above (U+10F82, CCC=230), then Dot Below (U+10F83, CCC=220).
        // Canonical order must swap marks so Below (220) precedes Above (230).
        val a = composer.process(KeyInput("A"))
        assertEquals(listOf(0x10F70), a.insert)

        val above = composer.process(KeyInput("OEM_4"))
        assertEquals(listOf(0x10F82), above.insert)
        assertEquals(0, above.backspacesUtf16)

        val below = composer.process(KeyInput("OEM_6"))
        assertEquals(1, below.backspaces)
        assertEquals(2, below.backspacesUtf16) // SMP surrogate pair = 2 UTF-16 code units!
        assertEquals(listOf(0x10F82), below.expectedDelete)
        assertEquals(listOf(0x10F83, 0x10F82), below.insert)
        assertEquals(listOf(0x10F83), below.rawCommit) // Safe fallback if cursor moved externally
    }

    @Test
    fun composerComposeSequencesMatchDesktopSpec() {
        val layout = LayoutJsonParser.loadFromAssets(context, "layouts/old_uyghur.json")
        val composer = Composer(layout)

        // AltGr+/ -> M -> M => Manichaean Double Dot (U+10AF2)
        assertTrue(composer.process(KeyInput("OEM_2", altGr = true)).suppress)
        assertTrue(composer.isComposing)
        assertTrue(composer.process(KeyInput("M")).insert.isEmpty())
        val manich = composer.process(KeyInput("M"))
        assertFalse(composer.isComposing)
        assertEquals(listOf(0x10AF2), manich.insert)

        // AltGr+/ -> J => ZWJ (U+200D)
        composer.process(KeyInput("OEM_2", altGr = true))
        val zwj = composer.process(KeyInput("J"))
        assertEquals(listOf(0x200D), zwj.insert)

        // AltGr+/ -> N => ZWNJ (U+200C)
        composer.process(KeyInput("OEM_2", altGr = true))
        val zwnj = composer.process(KeyInput("N"))
        assertEquals(listOf(0x200C), zwnj.insert)

        // AltGr+/ -> K -> L => Kaph + Lesh ligature
        composer.process(KeyInput("OEM_2", altGr = true))
        composer.process(KeyInput("K"))
        val kl = composer.process(KeyInput("L"))
        assertEquals(listOf(0x10F77, 0x10F81), kl.insert)
    }

    @Test
    fun surrogatePairDeletionLengthsAreExact() {
        val aleph = UnicodeUtils.codePointToString(0x10F70)
        assertEquals(2, aleph.length)
        assertEquals(2, UnicodeUtils.lastCodePointUtf16Length(aleph))
        assertEquals(2, UnicodeUtils.firstCodePointUtf16Length(aleph))
        assertEquals(1, UnicodeUtils.lastCodePointUtf16Length("a"))
        assertEquals(1, UnicodeUtils.lastCodePointUtf16Length(" "))
    }

    @Test
    fun bundledQochoV1002FontMatchesAuthenticSha256AndMetrics() {
        val expectedSha256 = "ab004593f93dc41a275c18cfa09d2c29e97edd1f502abee708eee12c54fac232"

        val resBytes = context.resources.openRawResource(R.font.qocho_old_uyghur_regular).use { it.readBytes() }
        val webBytes = context.assets.open("web/fonts/QochoOldUyghur-Regular.ttf").use { it.readBytes() }

        assertEquals(25768, resBytes.size)
        assertEquals(expectedSha256, sha256Hex(resBytes))
        assertEquals(expectedSha256, sha256Hex(webBytes))

        // Verify TrueType sfnt header, 1000 UPM, 109 glyphs, calibrated 145u space advances, protected glyphs
        fun u16(off: Int): Int = ((resBytes[off].toInt() and 0xFF) shl 8) or (resBytes[off + 1].toInt() and 0xFF)
        fun i16(off: Int): Int = u16(off).toShort().toInt()
        fun u32(off: Int): Long =
            ((resBytes[off].toLong() and 0xFF) shl 24) or
                ((resBytes[off + 1].toLong() and 0xFF) shl 16) or
                ((resBytes[off + 2].toLong() and 0xFF) shl 8) or
                (resBytes[off + 3].toLong() and 0xFF)

        assertEquals(0x00010000L, u32(0))
        val numTables = u16(4)
        assertTrue(numTables >= 10)

        fun findTable(tag: String): Pair<Int, Int> {
            for (i in 0 until numTables) {
                val rec = 12 + i * 16
                val t = String(resBytes, rec, 4, Charsets.US_ASCII)
                if (t == tag) return u32(rec + 8).toInt() to u32(rec + 12).toInt()
            }
            throw AssertionError("Missing OpenType table $tag")
        }

        val (headOff, _) = findTable("head")
        val (hheaOff, _) = findTable("hhea")
        val (maxpOff, _) = findTable("maxp")
        val (hmtxOff, _) = findTable("hmtx")

        assertEquals(1000, u16(headOff + 18))
        assertEquals(109, u16(maxpOff + 4))
        assertEquals(109, u16(hheaOff + 34))

        // Calibrated v1.002 space advances (U+0020 gid 92, U+00A0 gid 93) == 145
        assertEquals(145, u16(hmtxOff + 92 * 4))
        assertEquals(0, i16(hmtxOff + 92 * 4 + 2))
        assertEquals(145, u16(hmtxOff + 93 * 4))
        assertEquals(0, i16(hmtxOff + 93 * 4 + 2))

        // Protected glyphs byte-for-byte unchanged
        assertEquals(515, u16(hmtxOff + 70 * 4)) // peuyg.fina
        assertEquals(49, i16(hmtxOff + 70 * 4 + 2))
        assertEquals(604, u16(hmtxOff + 54 * 4)) // kaphuyg.fina_leshuyg.fina
        assertEquals(42, i16(hmtxOff + 54 * 4 + 2))
        assertEquals(612, u16(hmtxOff + 83 * 4)) // peuyg.fina_leshuyg.fina
        assertEquals(37, i16(hmtxOff + 83 * 4 + 2))
    }

    @Test
    fun offlineManifestAndBundledWebPwaIntegrity() {
        assertEquals("Ancient Uyghur", context.getString(R.string.app_name))

        // Guarantee zero INTERNET permission declared (strict offline operation)
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val perms = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertFalse("App must not declare INTERNET permission", Manifest.permission.INTERNET in perms)

        // Verify all offline PWA web assets are bundled inside APK
        val requiredAssets = listOf(
            "web/index.html",
            "web/old_uyghur_text_editor.html",
            "web/styles.css",
            "web/engine.js",
            "web/app.js",
            "web/sw.js",
            "web/manifest.webmanifest",
            "web/fonts/QochoOldUyghur-Regular.ttf",
            "web/fonts/NotoSerifOldUyghur-Regular.ttf",
            "web/icons/icon-192.png",
            "web/icons/icon-512.png",
            "layouts/old_uyghur.json",
            "layouts/old_uyghur_qwerty.json"
        )
        for (path in requiredAssets) {
            context.assets.open(path).use { stream ->
                assertTrue("Asset $path is empty", stream.readBytes().isNotEmpty())
            }
        }
    }

    @Test
    fun normalizerOrdersOldUyghurCombiningMarksCanonically() {
        val input = listOf(0x10F72, 0x10F84, 0x10F83) // Gimel-Heth + Two Dots Above (230) + Dot Below (220)
        val expected = listOf(0x10F72, 0x10F83, 0x10F84)
        assertEquals(expected, Normalizer.toNFC(input))
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
