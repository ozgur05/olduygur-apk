package com.example.ime

import android.content.Context
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.data.KeyboardPreferencesRepository
import com.example.data.KeyboardSettings
import com.example.engine.Composer
import com.example.engine.EmitOp
import com.example.engine.KeyInput
import com.example.engine.KeyboardLayout
import com.example.engine.LayoutJsonParser
import com.example.engine.UnicodeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Native Android Input Method Editor (IME) for Classical/Ancient Uyghur.
 *
 * Works system-wide across Google Chrome, Android browsers, messaging apps,
 * notes, and documents completely offline without root access.
 */
class AncientUyghurImeService : InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner,
    ImeKeyCallbacks {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private lateinit var preferencesRepo: KeyboardPreferencesRepository
    private lateinit var phoneticLayout: KeyboardLayout
    private lateinit var qwertyLayout: KeyboardLayout
    private lateinit var composer: Composer
    private lateinit var uiState: MutableStateFlow<ImeUiState>

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        preferencesRepo = KeyboardPreferencesRepository(applicationContext)
        phoneticLayout = LayoutJsonParser.loadFromAssets(this, "layouts/old_uyghur.json")
        qwertyLayout = LayoutJsonParser.loadFromAssets(this, "layouts/old_uyghur_qwerty.json")
        composer = Composer(phoneticLayout)

        uiState = MutableStateFlow(
            ImeUiState(
                layout = phoneticLayout,
                settings = KeyboardSettings()
            )
        )

        serviceScope.launch {
            preferencesRepo.settingsFlow.collect { newSettings ->
                val targetLayout = layoutForId(newSettings.layoutId)
                if (composer.layout?.meta?.id != targetLayout.meta.id) {
                    composer.layout = targetLayout
                }
                uiState.update { current ->
                    current.copy(
                        layout = targetLayout,
                        settings = newSettings,
                        pendingDeadKey = composer.activeDeadKeyName,
                        isComposing = composer.isComposing,
                        composePreview = UnicodeUtils.codePointsToString(composer.composeBuffer)
                    )
                }
            }
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        val decorView = window?.window?.decorView
        decorView?.setViewTreeLifecycleOwner(this)
        decorView?.setViewTreeViewModelStoreOwner(this)
        decorView?.setViewTreeSavedStateRegistryOwner(this)

        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        return ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@AncientUyghurImeService)
            setViewTreeViewModelStoreOwner(this@AncientUyghurImeService)
            setViewTreeSavedStateRegistryOwner(this@AncientUyghurImeService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val state by uiState.collectAsState()
                AncientUyghurKeyboardView(
                    state = state,
                    callbacks = this@AncientUyghurImeService
                )
            }
        }
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        composer.reset()
        val enterLabel = resolveEnterLabel(attribute)
        uiState.update {
            it.copy(
                shiftActive = false,
                altGrActive = false,
                pendingDeadKey = "",
                isComposing = false,
                composePreview = "",
                enterLabel = enterLabel
            )
        }
    }

    override fun onCurrentInputMethodSubtypeChanged(newSubtype: InputMethodSubtype?) {
        super.onCurrentInputMethodSubtypeChanged(newSubtype)
        val extra = newSubtype?.extraValue ?: return
        val layoutId = when {
            extra.contains("old_uyghur_qwerty") -> KeyboardSettings.LAYOUT_QWERTY
            extra.contains("old_uyghur") -> KeyboardSettings.LAYOUT_PHONETIC
            else -> return
        }
        val targetLayout = layoutForId(layoutId)
        composer.layout = targetLayout
        uiState.update {
            it.copy(
                layout = targetLayout,
                pendingDeadKey = "",
                isComposing = false,
                composePreview = ""
            )
        }
    }

    override fun onWindowShown() {
        super.onWindowShown()
        if (lifecycleRegistry.currentState != Lifecycle.State.RESUMED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        if (lifecycleRegistry.currentState == Lifecycle.State.RESUMED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    // ---- Hardware keyboard passthrough via desktop-parity Composer ----

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && !event.isCtrlPressed && !event.isMetaPressed) {
            val vk = mapHardwareKeyCodeToVk(keyCode)
            if (vk != null) {
                val shift = event.isShiftPressed
                val altGr = event.isAltPressed
                val op = composer.process(KeyInput(vk = vk, shift = shift, altGr = altGr))
                syncComposerStatus()
                if (op.suppress) {
                    applyEmitOp(op)
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    // ---- Virtual keyboard callbacks ----

    override fun onKeyAction(action: MobileKeyAction) {
        performHapticIfEnabled()
        val state = uiState.value

        when (action) {
            is MobileKeyAction.VirtualKey -> {
                val op = composer.process(
                    KeyInput(
                        vk = action.vk,
                        shift = state.shiftActive,
                        altGr = state.altGrActive
                    )
                )
                applyEmitOp(op)
                // One-shot modifier release after typing a key
                uiState.update {
                    it.copy(
                        shiftActive = false,
                        altGrActive = false,
                        pendingDeadKey = composer.activeDeadKeyName,
                        isComposing = composer.isComposing,
                        composePreview = UnicodeUtils.codePointsToString(composer.composeBuffer)
                    )
                }
            }

            is MobileKeyAction.DirectEmit -> {
                val op = composer.commitDirect(action.codePoints)
                applyEmitOp(op)
                syncComposerStatus()
            }

            is MobileKeyAction.TriggerDeadKey -> {
                val op = composer.triggerDeadKey(action.name)
                applyEmitOp(op)
                uiState.update { it.copy(layer = KeyboardLayer.ALPHA) }
                syncComposerStatus()
            }

            MobileKeyAction.TriggerCompose -> {
                val op = composer.triggerCompose()
                applyEmitOp(op)
                uiState.update { it.copy(layer = KeyboardLayer.ALPHA) }
                syncComposerStatus()
            }

            MobileKeyAction.ToggleShift -> {
                uiState.update { it.copy(shiftActive = !it.shiftActive) }
            }

            MobileKeyAction.ToggleAltGr -> {
                uiState.update { it.copy(altGrActive = !it.altGrActive) }
            }

            MobileKeyAction.ToggleSymbols -> {
                uiState.update {
                    it.copy(
                        layer = if (it.layer == KeyboardLayer.ALPHA) KeyboardLayer.SYMBOLS else KeyboardLayer.ALPHA,
                        shiftActive = false,
                        altGrActive = false
                    )
                }
            }

            MobileKeyAction.Backspace -> handleBackspace()

            MobileKeyAction.Space -> {
                val op = composer.process(
                    KeyInput(vk = "SPACE", shift = state.shiftActive, altGr = state.altGrActive)
                )
                if (op.suppress) {
                    applyEmitOp(op)
                } else {
                    currentInputConnection?.commitText(" ", 1)
                }
                uiState.update { it.copy(shiftActive = false, altGrActive = false) }
                syncComposerStatus()
            }

            MobileKeyAction.Enter -> handleEnter()

            MobileKeyAction.SwitchIme -> switchToNextKeyboard()
        }
    }

    override fun onDirectAlternate(codePoints: List<Int>) {
        performHapticIfEnabled()
        val op = composer.commitDirect(codePoints)
        applyEmitOp(op)
        uiState.update { it.copy(shiftActive = false, altGrActive = false) }
        syncComposerStatus()
    }

    override fun onSwitchLayoutMode() {
        performHapticIfEnabled()
        val nextId = if (uiState.value.layout.meta.id == KeyboardSettings.LAYOUT_QWERTY) {
            KeyboardSettings.LAYOUT_PHONETIC
        } else {
            KeyboardSettings.LAYOUT_QWERTY
        }
        val nextLayout = layoutForId(nextId)
        composer.layout = nextLayout
        uiState.update {
            it.copy(
                layout = nextLayout,
                shiftActive = false,
                altGrActive = false,
                pendingDeadKey = "",
                isComposing = false,
                composePreview = ""
            )
        }
        serviceScope.launch {
            preferencesRepo.setLayoutId(nextId)
        }
    }

    override fun onShowImePicker() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showInputMethodPicker()
    }

    override fun onCancelPending() {
        performHapticIfEnabled()
        composer.cancelPending()
        syncComposerStatus()
    }

    override fun onMoveCursor(delta: Int) {
        performHapticIfEnabled()
        composer.resetContext()
        val keyCode = if (delta < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        sendDownUpKeyEvents(keyCode)
    }

    override fun onForwardDelete() {
        performHapticIfEnabled()
        composer.resetContext()
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        val after = ic.getTextAfterCursor(2, 0)
        if (!after.isNullOrEmpty()) {
            val len = UnicodeUtils.firstCodePointUtf16Length(after)
            ic.deleteSurroundingText(0, len)
        }
    }

    override fun onSelectAll() {
        performHapticIfEnabled()
        composer.resetContext()
        currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
    }

    override fun onCopy() {
        performHapticIfEnabled()
        currentInputConnection?.performContextMenuAction(android.R.id.copy)
    }

    override fun onPaste() {
        performHapticIfEnabled()
        composer.resetContext()
        currentInputConnection?.performContextMenuAction(android.R.id.paste)
    }

    // ---- InputConnection application helpers ----

    private fun applyEmitOp(op: EmitOp) {
        val ic = currentInputConnection ?: return
        if (op.isEmpty) return

        ic.beginBatchEdit()
        try {
            if (op.backspacesUtf16 > 0) {
                val actualBefore = ic.getTextBeforeCursor(op.backspacesUtf16, 0)?.toString()
                if (actualBefore == op.expectedDeleteText) {
                    ic.deleteSurroundingText(op.backspacesUtf16, 0)
                    if (op.insert.isNotEmpty()) {
                        ic.commitText(op.insertText, 1)
                    }
                } else {
                    // Cursor moved externally (e.g., user tapped elsewhere in Chrome):
                    // commit standalone normalized output without touching unrelated text.
                    composer.resetContext()
                    if (op.rawCommit.isNotEmpty()) {
                        ic.commitText(op.rawCommitText, 1)
                    }
                }
            } else if (op.insert.isNotEmpty()) {
                ic.commitText(op.insertText, 1)
            }
        } finally {
            ic.endBatchEdit()
        }
    }

    private fun handleBackspace() {
        val op = composer.process(KeyInput(vk = "BACK"))
        syncComposerStatus()
        if (op.suppress) return

        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        val before = ic.getTextBeforeCursor(2, 0)
        if (!before.isNullOrEmpty()) {
            val len = UnicodeUtils.lastCodePointUtf16Length(before)
            ic.deleteSurroundingText(len, 0)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        }
    }

    private fun handleEnter() {
        val op = composer.process(KeyInput(vk = "ENTER"))
        applyEmitOp(op)
        syncComposerStatus()

        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val actionId = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val isMultiLine = info != null && (info.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        val noEnterAction = info != null && (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0

        if (!isMultiLine && !noEnterAction &&
            actionId in listOf(
                EditorInfo.IME_ACTION_GO,
                EditorInfo.IME_ACTION_SEARCH,
                EditorInfo.IME_ACTION_SEND,
                EditorInfo.IME_ACTION_NEXT,
                EditorInfo.IME_ACTION_DONE
            )
        ) {
            ic.performEditorAction(actionId)
        } else {
            ic.commitText("\n", 1)
        }
    }

    private fun switchToNextKeyboard() {
        val switched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            switchToNextInputMethod(false)
        } else {
            @Suppress("DEPRECATION")
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            val token = window?.window?.attributes?.token
            @Suppress("DEPRECATION")
            if (imm != null && token != null) imm.switchToNextInputMethod(token, false) else false
        }
        if (!switched) {
            onShowImePicker()
        }
    }

    private fun resolveEnterLabel(info: EditorInfo?): String {
        if (info == null) return "↵"
        val isMultiLine = (info.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        if (isMultiLine) return "↵"
        return when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> "Search"
            EditorInfo.IME_ACTION_GO -> "Go"
            EditorInfo.IME_ACTION_SEND -> "Send"
            EditorInfo.IME_ACTION_NEXT -> "Next"
            EditorInfo.IME_ACTION_DONE -> "Done"
            else -> "↵"
        }
    }

    private fun syncComposerStatus() {
        uiState.update {
            it.copy(
                pendingDeadKey = composer.activeDeadKeyName,
                isComposing = composer.isComposing,
                composePreview = UnicodeUtils.codePointsToString(composer.composeBuffer)
            )
        }
    }

    private fun layoutForId(id: String): KeyboardLayout =
        if (id == KeyboardSettings.LAYOUT_QWERTY) qwertyLayout else phoneticLayout

    private fun performHapticIfEnabled() {
        if (!uiState.value.settings.hapticFeedback) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(12L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(12L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(12L)
                }
            }
        } catch (_: SecurityException) {
            // Safe fallback if vibrator is unavailable on device
        }
    }

    private fun mapHardwareKeyCodeToVk(keyCode: Int): String? = when (keyCode) {
        in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z ->
            ('A' + (keyCode - KeyEvent.KEYCODE_A)).toString()
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 ->
            ('0' + (keyCode - KeyEvent.KEYCODE_0)).toString()
        KeyEvent.KEYCODE_LEFT_BRACKET -> "OEM_4"
        KeyEvent.KEYCODE_RIGHT_BRACKET -> "OEM_6"
        KeyEvent.KEYCODE_BACKSLASH -> "OEM_5"
        KeyEvent.KEYCODE_SEMICOLON -> "OEM_1"
        KeyEvent.KEYCODE_COMMA -> "OEM_COMMA"
        KeyEvent.KEYCODE_PERIOD -> "OEM_PERIOD"
        KeyEvent.KEYCODE_APOSTROPHE -> "OEM_7"
        KeyEvent.KEYCODE_SLASH -> "OEM_2"
        KeyEvent.KEYCODE_MINUS -> "OEM_MINUS"
        KeyEvent.KEYCODE_EQUALS -> "OEM_PLUS"
        KeyEvent.KEYCODE_GRAVE -> "OEM_3"
        KeyEvent.KEYCODE_SPACE -> "SPACE"
        KeyEvent.KEYCODE_DEL -> "BACK"
        else -> null
    }
}
