package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.KeyboardThemeMode
import com.example.ui.MainViewModel
import com.example.ui.MappingReferenceScreen
import com.example.ui.OfflineWebEditorScreen
import com.example.ui.SettingsScreen
import com.example.ui.StudioScreen
import com.example.ui.theme.AncientUyghurTheme
import kotlinx.coroutines.launch

enum class AppDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    STUDIO("studio", R.string.nav_studio, Icons.Rounded.EditNote, Icons.Outlined.EditNote),
    WEB_EDITOR("web_editor", R.string.nav_web_editor, Icons.Rounded.Language, Icons.Outlined.Language),
    REFERENCE("reference", R.string.nav_reference, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val studioState by viewModel.studioState.collectAsStateWithLifecycle()

            val darkTheme = when (settings.themeMode) {
                KeyboardThemeMode.DARK -> true
                KeyboardThemeMode.LIGHT -> false
                KeyboardThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            // Refresh Android IME enabled/active status whenever user returns from System Settings
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshImeStatus()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            AncientUyghurTheme(darkTheme = darkTheme) {
                AncientUyghurAppShell(
                    viewModel = viewModel,
                    studioState = studioState,
                    settings = settings
                )
            }
        }
    }
}

@Composable
private fun AncientUyghurAppShell(
    viewModel: MainViewModel,
    studioState: com.example.ui.StudioUiState,
    settings: com.example.data.KeyboardSettings
) {
    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.STUDIO) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val showMessage: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    // Handle system Back cleanly from secondary tabs back to Studio
    BackHandler(enabled = currentDestination != AppDestination.STUDIO) {
        currentDestination = AppDestination.STUDIO
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentDestination) {
                        AppDestination.STUDIO -> StudioScreen(
                            studioState = studioState,
                            settings = settings,
                            onTextChange = viewModel::updateText,
                            onInsertSample = viewModel::insertSampleText,
                            onClearText = viewModel::clearText,
                            onSetVerticalMode = viewModel::setVerticalPreview,
                            onShowMessage = showMessage
                        )
                        AppDestination.WEB_EDITOR -> OfflineWebEditorScreen(
                            onShowMessage = showMessage
                        )
                        AppDestination.REFERENCE -> MappingReferenceScreen(
                            settings = settings,
                            onShowMessage = showMessage
                        )
                        AppDestination.SETTINGS -> SettingsScreen(
                            settings = settings,
                            onSelectLayout = viewModel::setLayoutId,
                            onSelectFont = viewModel::setFontChoice,
                            onSelectTheme = viewModel::setThemeMode,
                            onToggleHaptics = viewModel::setHapticFeedback,
                            onTogglePopup = viewModel::setKeyPreviewPopup,
                            onToggleHints = viewModel::setShowKeyHints
                        )
                    }
                }
            }
        }
    }
}
