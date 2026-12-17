package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BundledFontChoice
import com.example.data.KeyboardSettings
import com.example.data.KeyboardThemeMode

@Composable
fun SettingsScreen(
    settings: KeyboardSettings,
    onSelectLayout: (String) -> Unit,
    onSelectFont: (BundledFontChoice) -> Unit,
    onSelectTheme: (KeyboardThemeMode) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onTogglePopup: (Boolean) -> Unit,
    onToggleHints: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            // Layout Selection
            SectionCard(title = stringResource(R.string.settings_layout_title)) {
                RadioRow(
                    title = "Old Uyghur (Phonetic Complete)",
                    subtitle = "Desktop old_uyghur.json v7 — A=Aleph, G/Q=Gimel-Heth, O/U=Waw",
                    selected = settings.layoutId == KeyboardSettings.LAYOUT_PHONETIC,
                    onClick = { onSelectLayout(KeyboardSettings.LAYOUT_PHONETIC) },
                    tag = "radio_layout_phonetic"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                RadioRow(
                    title = "Old Uyghur (QWERTY Complete)",
                    subtitle = "Desktop old_uyghur_qwerty.json v4 — Sequential positional order",
                    selected = settings.layoutId == KeyboardSettings.LAYOUT_QWERTY,
                    onClick = { onSelectLayout(KeyboardSettings.LAYOUT_QWERTY) },
                    tag = "radio_layout_qwerty"
                )
            }

            // Bundled Font Selection
            SectionCard(title = stringResource(R.string.settings_font_title)) {
                BundledFontChoice.entries.forEachIndexed { idx, font ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    RadioRow(
                        title = font.displayName,
                        subtitle = font.versionBadge,
                        selected = settings.fontChoice == font,
                        onClick = { onSelectFont(font) },
                        tag = "radio_font_${font.id}"
                    )
                }
            }

            // Theme Selection
            SectionCard(title = stringResource(R.string.settings_theme_title)) {
                KeyboardThemeMode.entries.forEachIndexed { idx, mode ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    RadioRow(
                        title = mode.label,
                        subtitle = when (mode) {
                            KeyboardThemeMode.SYSTEM -> "Follows Android system dark/light mode"
                            KeyboardThemeMode.LIGHT -> "Warm Qocho Parchment & Cinnabar"
                            KeyboardThemeMode.DARK -> "Obsidian Inkstone & Glowing Cinnabar"
                        },
                        selected = settings.themeMode == mode,
                        onClick = { onSelectTheme(mode) },
                        tag = "radio_theme_${mode.id}"
                    )
                }
            }

            // Interaction Toggles
            SectionCard(title = "Typing Interaction") {
                SwitchRow(
                    title = stringResource(R.string.settings_haptics_title),
                    subtitle = stringResource(R.string.settings_haptics_desc),
                    checked = settings.hapticFeedback,
                    onCheckedChange = onToggleHaptics,
                    tag = "switch_haptics"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow(
                    title = stringResource(R.string.settings_popup_title),
                    subtitle = stringResource(R.string.settings_popup_desc),
                    checked = settings.keyPreviewPopup,
                    onCheckedChange = onTogglePopup,
                    tag = "switch_popup"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow(
                    title = "Show Desktop Key Hints",
                    subtitle = "Display subtle Latin QWERTY letters in keycap corners",
                    checked = settings.showKeyHints,
                    onCheckedChange = onToggleHints,
                    tag = "switch_hints"
                )
            }

            // Bundled Font Verification & Offline Guarantee
            SectionCard(title = "Authentic Font & Offline Integrity") {
                Text(
                    text = "QochoOldUyghur-Regular v1.002 (Bundled Offline)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "• TrueType sfnt • 25,768 bytes • 109 glyphs • 1000 UPM\n" +
                        "• Calibrated word spacing: U+0020 & U+00A0 = 145 units (Müller 1908)\n" +
                        "• SHA-256: ab004593f93dc41a…08eee12c54fac232\n" +
                        "• Permissions: Zero INTERNET permission declared (strictly offline)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Setup & Chrome Instructions
            SectionCard(title = stringResource(R.string.settings_guide_title)) {
                Text(
                    text = "1. Open Studio and tap Enable Keyboard to activate Ancient Uyghur in Android Settings.\n" +
                        "2. Tap Switch Keyboard (or the 🌐 globe key on your keyboard) and choose Ancient Uyghur.\n" +
                        "3. Open Google Chrome, Notes, or Messaging and tap any text field to type in Classical Uyghur.\n" +
                        "4. Long-press keys with a corner dot for Shift, AltGr, shaping controls (ZWJ/ZWNJ/Tatweel), and ligatures.\n" +
                        "5. Use the Web Editor tab anytime for a standalone offline PWA editor with Undo/Redo and Vertical Manuscript view.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun RadioRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
