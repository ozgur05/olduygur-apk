package com.example.ime

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.R
import com.example.data.BundledFontChoice
import com.example.data.KeyboardSettings
import com.example.data.KeyboardThemeMode
import com.example.engine.KeyboardLayout
import com.example.engine.UnicodeUtils
import com.example.ui.theme.AncientUyghurTheme
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.KbBgDark
import com.example.ui.theme.KbBgLight
import com.example.ui.theme.KbKeyDark
import com.example.ui.theme.KbKeyLight
import com.example.ui.theme.KbKeyPressedDark
import com.example.ui.theme.KbKeyPressedLight
import com.example.ui.theme.KbSpecialKeyDark
import com.example.ui.theme.KbSpecialKeyLight
import com.example.ui.theme.KbStripDark
import com.example.ui.theme.KbStripLight
import com.example.ui.theme.oldUyghurFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class ImeUiState(
    val layout: KeyboardLayout,
    val settings: KeyboardSettings,
    val layer: KeyboardLayer = KeyboardLayer.ALPHA,
    val shiftActive: Boolean = false,
    val altGrActive: Boolean = false,
    val pendingDeadKey: String = "",
    val isComposing: Boolean = false,
    val composePreview: String = "",
    val enterLabel: String = "↵"
)

interface ImeKeyCallbacks {
    fun onKeyAction(action: MobileKeyAction)
    fun onDirectAlternate(codePoints: List<Int>)
    fun onSwitchLayoutMode()
    fun onShowImePicker()
    fun onCancelPending()
    fun onMoveCursor(delta: Int)
    fun onForwardDelete()
    fun onSelectAll()
    fun onCopy()
    fun onPaste()
}

@Composable
fun AncientUyghurKeyboardView(
    state: ImeUiState,
    callbacks: ImeKeyCallbacks,
    modifier: Modifier = Modifier
) {
    val isDark = when (state.settings.themeMode) {
        KeyboardThemeMode.DARK -> true
        KeyboardThemeMode.LIGHT -> false
        KeyboardThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val keyHeight = if (isLandscape) 40.dp else 50.dp
    val rowSpacing = if (isLandscape) 4.dp else 6.dp

    val uyghurFont = remember(state.settings.fontChoice) {
        oldUyghurFontFamily(state.settings.fontChoice)
    }

    var showEditToolbar by remember { mutableStateOf(false) }

    val rows = remember(state.layout, state.layer, state.shiftActive, state.altGrActive, state.enterLabel) {
        when (state.layer) {
            KeyboardLayer.ALPHA -> MobileKeyboardBuilder.buildAlphaRows(
                layout = state.layout,
                shiftActive = state.shiftActive,
                altGrActive = state.altGrActive,
                enterLabel = state.enterLabel
            )
            KeyboardLayer.SYMBOLS -> MobileKeyboardBuilder.buildSymbolRows(state.enterLabel)
        }
    }

    AncientUyghurTheme(darkTheme = isDark) {
        val bgColor = if (isDark) KbBgDark else KbBgLight
        val stripColor = if (isDark) KbStripDark else KbStripLight

        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(bgColor)
                .navigationBarsPadding()
                .padding(bottom = 4.dp)
                .testTag("ime_keyboard_root")
        ) {
            // Top Utility & Combining Mark / Status Strip
            KeyboardUtilityStrip(
                state = state,
                uyghurFont = uyghurFont,
                stripColor = stripColor,
                showEditToolbar = showEditToolbar,
                onToggleEditToolbar = { showEditToolbar = !showEditToolbar },
                callbacks = callbacks
            )

            // Expandable Cursor Navigation & Clipboard Bar
            AnimatedVisibility(visible = showEditToolbar) {
                KeyboardEditBar(
                    stripColor = stripColor,
                    callbacks = callbacks
                )
            }

            // Key Rows
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = if (isLandscape) 4.dp else 6.dp),
                verticalArrangement = Arrangement.spacedBy(rowSpacing)
            ) {
                rows.forEachIndexed { rowIndex, row ->
                    val horizontalInset = if (state.layer == KeyboardLayer.ALPHA && rowIndex == 1) 14.dp else 0.dp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalInset),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        row.forEach { keySpec ->
                            KeyboardKeyButton(
                                spec = keySpec,
                                keyHeight = keyHeight,
                                isDark = isDark,
                                showHints = state.settings.showKeyHints,
                                showPopupPreview = state.settings.keyPreviewPopup,
                                uyghurFont = uyghurFont,
                                onTap = { callbacks.onKeyAction(keySpec.action) },
                                onAlternateSelected = { callbacks.onDirectAlternate(it.codePoints) },
                                onLongPressGlobe = if (keySpec.action is MobileKeyAction.SwitchIme) {
                                    { callbacks.onShowImePicker() }
                                } else null,
                                modifier = Modifier.weight(keySpec.weight)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyboardUtilityStrip(
    state: ImeUiState,
    uyghurFont: FontFamily,
    stripColor: Color,
    showEditToolbar: Boolean,
    onToggleEditToolbar: () -> Unit,
    callbacks: ImeKeyCallbacks
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(stripColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Active Dead Key or Compose Status Indicator
        if (state.pendingDeadKey.isNotEmpty() || state.isComposing) {
            val statusText = when {
                state.isComposing -> "Compose: ${state.composePreview.ifEmpty { "…" }}"
                state.pendingDeadKey == "dots_above" -> "Dead: 2 Dots ↑"
                state.pendingDeadKey == "dots_below" -> "Dead: 2 Dots ↓"
                else -> "Dead: ${state.pendingDeadKey}"
            }
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clickable(onClick = callbacks::onCancelPending)
                    .testTag("ime_pending_indicator")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancel composition",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            // Quick-tap Combining Marks & Punctuation Strip
            MobileKeyboardBuilder.quickCombineStrip.forEach { item ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { callbacks.onDirectAlternate(item.codePoints) }
                        .testTag("ime_strip_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = item.display,
                            fontFamily = if (item.isUyghurGlyph) uyghurFont else BodyFontFamily,
                            fontSize = 19.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = item.hint,
                            fontFamily = BodyFontFamily,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Layout switcher chip (Phonetic <-> QWERTY)
        val layoutShort = if (state.layout.meta.id == "old_uyghur_qwerty") "QWRT" else "PHON"
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .height(44.dp)
                .clickable(onClick = callbacks::onSwitchLayoutMode)
                .testTag("ime_layout_toggle")
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = layoutShort,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        // Cursor & Clipboard tools toggle
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (showEditToolbar) MaterialTheme.colorScheme.primaryContainer
                    else Color.Transparent
                )
                .clickable(onClick = onToggleEditToolbar)
                .semantics {
                    contentDescription = "Cursor and clipboard tools"
                    Role.Button
                }
                .testTag("ime_tools_toggle"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = if (showEditToolbar) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun KeyboardEditBar(
    stripColor: Color,
    callbacks: ImeKeyCallbacks
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(stripColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditToolChip("◀", stringResource(R.string.cd_cursor_left), Modifier.weight(1f)) {
            callbacks.onMoveCursor(-1)
        }
        EditToolChip("▶", stringResource(R.string.cd_cursor_right), Modifier.weight(1f)) {
            callbacks.onMoveCursor(1)
        }
        EditToolChip("Del→", "Forward delete", Modifier.weight(1.1f)) {
            callbacks.onForwardDelete()
        }
        EditToolChip("All", stringResource(R.string.action_select_all), Modifier.weight(1f)) {
            callbacks.onSelectAll()
        }
        EditToolChip("Copy", stringResource(R.string.action_copy), Modifier.weight(1.1f)) {
            callbacks.onCopy()
        }
        EditToolChip("Paste", stringResource(R.string.action_paste), Modifier.weight(1.1f)) {
            callbacks.onPaste()
        }
    }
}

@Composable
private fun EditToolChip(
    label: String,
    desc: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .height(40.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = desc }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun KeyboardKeyButton(
    spec: MobileKeySpec,
    keyHeight: Dp,
    isDark: Boolean,
    showHints: Boolean,
    showPopupPreview: Boolean,
    uyghurFont: FontFamily,
    onTap: () -> Unit,
    onAlternateSelected: (AlternateOption) -> Unit,
    onLongPressGlobe: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    var showAlternatesPopup by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val backgroundColor = when {
        spec.isAccent -> MaterialTheme.colorScheme.primary
        isPressed -> if (isDark) KbKeyPressedDark else KbKeyPressedLight
        spec.isSpecial -> if (isDark) KbSpecialKeyDark else KbSpecialKeyLight
        else -> if (isDark) KbKeyDark else KbKeyLight
    }

    val contentColor = when {
        spec.isAccent -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }

    val isBackspace = spec.action is MobileKeyAction.Backspace
    val keyDesc = when (spec.action) {
        is MobileKeyAction.Backspace -> stringResource(R.string.cd_backspace)
        is MobileKeyAction.Enter -> stringResource(R.string.cd_enter)
        is MobileKeyAction.SwitchIme -> stringResource(R.string.cd_switch_ime)
        is MobileKeyAction.ToggleShift -> stringResource(R.string.cd_shift)
        is MobileKeyAction.ToggleAltGr -> stringResource(R.string.cd_altgr)
        is MobileKeyAction.ToggleSymbols -> stringResource(R.string.cd_symbols)
        else -> "${spec.label} ${spec.hint}".trim()
    }

    Box(modifier = modifier) {
        Surface(
            color = backgroundColor,
            shape = RoundedCornerShape(8.dp),
            shadowElevation = if (isPressed || spec.isSpecial) 0.dp else 1.dp,
            border = if (spec.isAccent) null else BorderStroke(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(keyHeight)
                .semantics { contentDescription = keyDesc }
                .testTag("ime_${spec.id}")
                .pointerInput(spec.id, spec.alternates, isBackspace, onLongPressGlobe) {
                    detectTapGestures(
                        onPress = {
                            isPressed = true
                            val repeatJob = if (isBackspace) {
                                scope.launch {
                                    delay(360L)
                                    while (true) {
                                        onTap()
                                        delay(55L)
                                    }
                                }
                            } else null

                            try {
                                tryAwaitRelease()
                            } finally {
                                repeatJob?.cancel()
                                isPressed = false
                            }
                        },
                        onTap = {
                            onTap()
                        },
                        onLongPress = {
                            if (onLongPressGlobe != null) {
                                onLongPressGlobe()
                            } else if (spec.alternates.isNotEmpty()) {
                                showAlternatesPopup = true
                            }
                        }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                // Subtle top-right Latin key hint or long-press dot
                if (showHints && spec.hint.isNotEmpty() && !spec.isSpecial) {
                    Text(
                        text = spec.hint,
                        fontFamily = BodyFontFamily,
                        fontSize = 9.sp,
                        color = contentColor.copy(alpha = 0.5f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 2.dp, end = 4.dp)
                    )
                }
                if (spec.alternates.isNotEmpty() && !spec.isSpecial) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = 4.dp, start = 4.dp)
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                    )
                }

                when (spec.action) {
                    is MobileKeyAction.Backspace -> Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    is MobileKeyAction.SwitchIme -> Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    else -> Text(
                        text = spec.label,
                        fontFamily = if (spec.isUyghurGlyph) uyghurFont else BodyFontFamily,
                        fontSize = when {
                            spec.isUyghurGlyph -> 23.sp
                            spec.action is MobileKeyAction.Space -> 12.sp
                            spec.label.length > 3 -> 11.sp
                            else -> 14.sp
                        },
                        fontWeight = if (spec.isSpecial || spec.isAccent) FontWeight.SemiBold else FontWeight.Normal,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Enlarged key press preview callout
        if (isPressed && showPopupPreview && !spec.isSpecial && spec.action !is MobileKeyAction.Space) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -140),
                properties = PopupProperties(focusable = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = 52.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = spec.label,
                            fontFamily = if (spec.isUyghurGlyph) uyghurFont else BodyFontFamily,
                            fontSize = 32.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Long-press alternates menu popup
        if (showAlternatesPopup && spec.alternates.isNotEmpty()) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -170),
                onDismissRequest = { showAlternatesPopup = false },
                properties = PopupProperties(focusable = true)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        spec.alternates.forEach { alt ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .widthIn(min = 48.dp)
                                    .height(50.dp)
                                    .clickable {
                                        showAlternatesPopup = false
                                        onAlternateSelected(alt)
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = alt.label,
                                        fontFamily = if (alt.isOldUyghurGlyph) uyghurFont else BodyFontFamily,
                                        fontSize = if (alt.isOldUyghurGlyph) 21.sp else 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = alt.hint,
                                        fontFamily = BodyFontFamily,
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
