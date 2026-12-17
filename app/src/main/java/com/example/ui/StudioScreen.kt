package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.rotate
import com.example.R
import com.example.data.KeyboardSettings
import com.example.engine.UnicodeUtils
import com.example.ui.theme.oldUyghurFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    studioState: StudioUiState,
    settings: KeyboardSettings,
    onTextChange: (String) -> Unit,
    onInsertSample: () -> Unit,
    onClearText: () -> Unit,
    onSetVerticalMode: (Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uyghurFont = remember(settings.fontChoice) { oldUyghurFontFamily(settings.fontChoice) }
    val codePoints = remember(studioState.text) { UnicodeUtils.stringToCodePoints(studioState.text) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Editorial Hero Banner Card
            HeroBannerCard(uyghurFont = uyghurFont)

            // 2. Native Android IME Status & Activation Controls
            ImeActivationCard(
                status = studioState.imeStatus,
                onEnableClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                    }.onFailure {
                        onShowMessage("Open Android Settings → System → Languages & input → On-screen keyboard")
                    }
                },
                onSwitchClick = {
                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showInputMethodPicker()
                }
            )

            // 3. Live Native Scratchpad + Horizontal / Vertical Manuscript Preview
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.editor_section_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${settings.fontChoice.displayName} • ${codePoints.size} codepoints",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Horizontal RTL vs Traditional Vertical Manuscript Mode Toggle
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !studioState.verticalPreview,
                            onClick = { onSetVerticalMode(false) },
                            label = { Text(stringResource(R.string.mode_horizontal)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ViewStream,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("mode_horizontal_chip")
                        )
                        FilterChip(
                            selected = studioState.verticalPreview,
                            onClick = { onSetVerticalMode(true) },
                            label = { Text(stringResource(R.string.mode_vertical)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ViewColumn,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("mode_vertical_chip")
                        )
                    }

                    if (!studioState.verticalPreview) {
                        // Horizontal RTL native input field rendered in authentic Qocho font
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            OutlinedTextField(
                                value = studioState.text,
                                onValueChange = onTextChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 148.dp)
                                    .testTag("native_scratchpad_input"),
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.editor_placeholder),
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                },
                                textStyle = TextStyle(
                                    fontFamily = uyghurFont,
                                    fontSize = 30.sp,
                                    lineHeight = 46.sp,
                                    textAlign = TextAlign.Start,
                                    textDirection = TextDirection.Rtl,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                shape = MaterialTheme.shapes.medium,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )
                        }
                    } else {
                        // Traditional Vertical Manuscript Folio Preview (Top-to-Bottom, Columns Left-to-Right)
                        VerticalManuscriptCard(
                            text = studioState.text,
                            uyghurFont = uyghurFont
                        )
                    }

                    // Clipboard & Quick Sample Actions
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Ancient Uyghur", studioState.text))
                                onShowMessage(context.getString(R.string.copied_feedback))
                            },
                            modifier = Modifier.testTag("scratchpad_copy_btn")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_copy))
                        }

                        FilledTonalButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                if (!clip.isNullOrEmpty()) {
                                    onTextChange(studioState.text + clip)
                                    onShowMessage(context.getString(R.string.pasted_feedback))
                                }
                            },
                            modifier = Modifier.testTag("scratchpad_paste_btn")
                        ) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_paste))
                        }

                        OutlinedButton(
                            onClick = onInsertSample,
                            modifier = Modifier.testTag("scratchpad_sample_btn")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_sample))
                        }

                        OutlinedButton(
                            onClick = onClearText,
                            modifier = Modifier.testTag("scratchpad_clear_btn")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_clear))
                        }
                    }

                    // Logical Unicode Sequence Inspector (verifies exact logical order with zero reversal)
                    if (codePoints.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Logical Unicode Sequence (first ${minOf(codePoints.size, 18)} of ${codePoints.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = codePoints.take(18).joinToString(" ") { UnicodeUtils.formatCodePoint(it) },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun HeroBannerCard(uyghurFont: FontFamily) {
    Card(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_qocho_banner),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xE61A1511),
                                Color(0xBB1A1511),
                                Color(0x441A1511)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = Color(0xCCA63A2B),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = stringResource(R.string.status_offline_badge),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFFF8F0),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Column {
                    Text(
                        text = stringResource(R.string.hero_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color(0xFFFFF8F0)
                    )
                    Text(
                        text = "\uD803\uDF70\uD803\uDF73\uD803\uDF76\uD803\uDF72\uD803\uDF84\uD803\uDF73\uD803\uDF7E \uD803\uDF7C\uD803\uDF76\uD803\uDF80\uD803\uDF76\uD803\uDF77",
                        fontFamily = uyghurFont,
                        fontSize = 24.sp,
                        color = Color(0xFFE6C78A)
                    )
                    Text(
                        text = stringResource(R.string.hero_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE0D6C8)
                    )
                }
            }
        }
    }
}

@Composable
private fun ImeActivationCard(
    status: ImeStatus,
    onEnableClick: () -> Unit,
    onSwitchClick: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (status.isSelected) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (status.isSelected) Icons.Rounded.CheckCircle
                            else Icons.Rounded.Keyboard,
                            contentDescription = null,
                            tint = if (status.isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ime_status_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            status.isSelected -> stringResource(R.string.ime_status_active)
                            status.isEnabled -> stringResource(R.string.ime_status_inactive)
                            else -> stringResource(R.string.ime_status_disabled)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onEnableClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_enable_ime")
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_enable_keyboard), maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onSwitchClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_switch_ime")
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_switch_keyboard), maxLines = 1)
                }
            }
        }
    }
}

/**
 * Renders Classical Qocho vertical manuscript columns:
 * Each logical line is shaped horizontally RTL by HarfBuzz using QochoOldUyghur-Regular v1.002,
 * then rotated -90° so reading flows Top-to-Bottom, with successive columns Left-to-Right.
 */
@Composable
private fun VerticalManuscriptCard(
    text: String,
    uyghurFont: FontFamily
) {
    val lines = remember(text) {
        val raw = text.ifBlank { "\uD803\uDF70\uD803\uDF73\uD803\uDF76\uD803\uDF72\uD803\uDF84\uD803\uDF73\uD803\uDF7E" }
        raw.split('\n')
    }
    val ruleColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .testTag("vertical_manuscript_preview")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle traditional manuscript ruling lines
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                val step = 56.dp.toPx()
                var x = step
                while (x < size.width) {
                    drawLine(
                        color = ruleColor,
                        start = Offset(x, 12.dp.toPx()),
                        end = Offset(x, size.height - 12.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dash
                    )
                    x += step
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(rememberScrollState())
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.Top
            ) {
                lines.forEach { line ->
                    Box(
                        modifier = Modifier
                            .layout { measurable, constraints ->
                                // Measure horizontally with vertical height as available line width
                                val placeable = measurable.measure(
                                    constraints.copy(
                                        minWidth = 0,
                                        maxWidth = constraints.maxHeight.coerceAtLeast(180),
                                        minHeight = 0,
                                        maxHeight = constraints.maxWidth
                                    )
                                )
                                layout(placeable.height, placeable.width) {
                                    placeable.place(
                                        x = -(placeable.width - placeable.height) / 2,
                                        y = (placeable.width - placeable.height) / 2
                                    )
                                }
                            }
                            .rotate(-90f)
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Text(
                                text = line.ifEmpty { " " },
                                fontFamily = uyghurFont,
                                fontSize = 28.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(textDirection = TextDirection.Rtl)
                            )
                        }
                    }
                }
            }
        }
    }
}
