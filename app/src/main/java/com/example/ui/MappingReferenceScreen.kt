package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.KeyboardSettings
import com.example.engine.GlyphCategory
import com.example.engine.OldUyghurCatalog
import com.example.engine.OldUyghurGlyphInfo
import com.example.ui.theme.oldUyghurFontFamily

private enum class RefFilter(val label: String) {
    ALL("All 32"),
    LETTERS("Letters (18)"),
    MARKS("Marks (4)"),
    PUNCT("Punctuation (5)"),
    SHAPING("Shaping (5)"),
    LIGATURES("Ligatures & Dead Keys")
}

private data class ShortcutDoc(
    val title: String,
    val preview: String,
    val desktopTrigger: String,
    val mobileTrigger: String,
    val outputHex: String
)

private val DESKTOP_SHORTCUTS = listOf(
    ShortcutDoc("Dead Key: Two Dots Above", "\u25CC\uD803\uDF84", "Backtick (`), then any letter", "?123 → Dead ↑, then letter", "Letter + U+10F84"),
    ShortcutDoc("Dead Key: Two Dots Below", "\u25CC\uD803\uDF85", "Shift+Backtick (~), then letter", "?123 → Dead ↓, then letter", "Letter + U+10F85"),
    ShortcutDoc("Ligature: Kaph + Lesh", "\uD803\uDF77\uD803\uDF81", "AltGr+/ → K → L (Phonetic) / I → K (QWERTY)", "Long-press K or ?123 panel", "U+10F77 U+10F81"),
    ShortcutDoc("Ligature: Kaph + Waw", "\uD803\uDF77\uD803\uDF73", "AltGr+/ → K → O / I → R", "Long-press K or ?123 panel", "U+10F77 U+10F73"),
    ShortcutDoc("Ligature: Mem + Lesh", "\uD803\uDF79\uD803\uDF81", "AltGr+/ → M → L / P → K", "Long-press M or ?123 panel", "U+10F79 U+10F81"),
    ShortcutDoc("Ligature: Pe + Lesh", "\uD803\uDF7C\uD803\uDF81", "AltGr+/ → P → L / D → K", "Long-press P or ?123 panel", "U+10F7C U+10F81"),
    ShortcutDoc("Ligature: Pe + Waw", "\uD803\uDF7C\uD803\uDF73", "AltGr+/ → P → O / D → R", "Long-press P or ?123 panel", "U+10F7C U+10F73"),
    ShortcutDoc("Compose: Aleph + 2 Dots Above", "\uD803\uDF70\uD803\uDF84", "AltGr+/ → A → Y/I/E", "Long-press A or Cmp", "U+10F70 U+10F84"),
    ShortcutDoc("Compose: Manichaean Double Dot", "\uD802\uDEF2", "AltGr+M, AltGr+;, or AltGr+/ → M → M", "Long-press M / AltGr+M / ?123", "U+10AF2"),
    ShortcutDoc("Shaping: ZWJ / ZWNJ / Tatweel", "ـ", "AltGr+J (=), AltGr+N (-), AltGr+T (\\)", "AltGr layer, long-press, or ?123", "U+200D / U+200C / U+0640"),
    ShortcutDoc("Calibrated No-Break Space", "NBSP", "AltGr+Space (145-unit gap)", "Long-press Space or AltGr+Space", "U+00A0")
)

@Composable
fun MappingReferenceScreen(
    settings: KeyboardSettings,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uyghurFont = remember(settings.fontChoice) { oldUyghurFontFamily(settings.fontChoice) }
    var filter by remember { mutableStateOf(RefFilter.ALL) }

    val filteredGlyphs = remember(filter) {
        when (filter) {
            RefFilter.ALL -> OldUyghurCatalog.allGlyphs
            RefFilter.LETTERS -> OldUyghurCatalog.allGlyphs.filter { it.category == GlyphCategory.LETTER }
            RefFilter.MARKS -> OldUyghurCatalog.allGlyphs.filter { it.category == GlyphCategory.COMBINING_MARK }
            RefFilter.PUNCT -> OldUyghurCatalog.allGlyphs.filter { it.category == GlyphCategory.PUNCTUATION }
            RefFilter.SHAPING -> OldUyghurCatalog.allGlyphs.filter { it.category == GlyphCategory.SHAPING }
            RefFilter.LIGATURES -> emptyList()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("mapping_reference_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Text(
                    text = stringResource(R.string.reference_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.reference_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RefFilter.entries.forEach { item ->
                        FilterChip(
                            selected = filter == item,
                            onClick = { filter = item },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        }

        if (filter == RefFilter.LIGATURES) {
            items(DESKTOP_SHORTCUTS) { sc ->
                ShortcutCard(
                    shortcut = sc,
                    uyghurFont = uyghurFont,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                )
            }
        } else {
            items(filteredGlyphs, key = { it.codePoint }) { glyph ->
                GlyphMappingCard(
                    glyph = glyph,
                    uyghurFont = uyghurFont,
                    onCopy = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(glyph.name, glyph.glyph))
                        onShowMessage("Copied ${glyph.hex}")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                )
            }
        }
    }
}

@Composable
private fun GlyphMappingCard(
    glyph: OldUyghurGlyphInfo,
    uyghurFont: FontFamily,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isInvisibleControl = glyph.codePoint in listOf(0x200C, 0x200D, 0x00A0)
    val displayGlyph = when {
        glyph.category == GlyphCategory.COMBINING_MARK -> "\u25CC${glyph.glyph}"
        isInvisibleControl -> glyph.shortLabel
        else -> glyph.glyph
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier.clickable(onClick = onCopy)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = displayGlyph,
                        fontFamily = if (isInvisibleControl) MaterialTheme.typography.labelLarge.fontFamily else uyghurFont,
                        fontSize = if (isInvisibleControl) 13.sp else 28.sp,
                        fontWeight = if (isInvisibleControl) FontWeight.Bold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = glyph.hex,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = glyph.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Text(
                    text = glyph.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Phonetic: ${glyph.phoneticKey}  •  QWERTY: ${glyph.qwertyKey}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (glyph.notes.isNotEmpty()) {
                    Text(
                        text = glyph.notes,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy ${glyph.hex}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ShortcutCard(
    shortcut: ShortcutDoc,
    uyghurFont: FontFamily,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = shortcut.preview,
                        fontFamily = if (shortcut.preview == "NBSP") MaterialTheme.typography.labelLarge.fontFamily else uyghurFont,
                        fontSize = if (shortcut.preview == "NBSP") 12.sp else 24.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = shortcut.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Desktop: ${shortcut.desktopTrigger}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Mobile: ${shortcut.mobileTrigger}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Output: ${shortcut.outputHex}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
