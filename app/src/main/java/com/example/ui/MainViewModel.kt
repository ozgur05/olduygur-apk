package com.example.ui

import android.app.Application
import android.content.Context
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BundledFontChoice
import com.example.data.KeyboardPreferencesRepository
import com.example.data.KeyboardSettings
import com.example.data.KeyboardThemeMode
import com.example.engine.KeyboardLayout
import com.example.engine.LayoutJsonParser
import com.example.engine.OldUyghurCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImeStatus(
    val isEnabled: Boolean = false,
    val isSelected: Boolean = false
)

data class StudioUiState(
    val text: String = OldUyghurCatalog.SAMPLE_TEXT,
    val verticalPreview: Boolean = false,
    val imeStatus: ImeStatus = ImeStatus(),
    val phoneticLayout: KeyboardLayout? = null,
    val qwertyLayout: KeyboardLayout? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = KeyboardPreferencesRepository(application.applicationContext)

    val settings: StateFlow<KeyboardSettings> = prefsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = KeyboardSettings()
    )

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    init {
        val ctx = application.applicationContext
        val phonetic = runCatching {
            LayoutJsonParser.loadFromAssets(ctx, "layouts/old_uyghur.json")
        }.getOrNull()
        val qwerty = runCatching {
            LayoutJsonParser.loadFromAssets(ctx, "layouts/old_uyghur_qwerty.json")
        }.getOrNull()
        _studioState.update {
            it.copy(phoneticLayout = phonetic, qwertyLayout = qwerty)
        }
        refreshImeStatus()
    }

    fun refreshImeStatus() {
        val ctx = getApplication<Application>().applicationContext
        val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val pkgName = ctx.packageName
        val enabledList = runCatching { imm?.enabledInputMethodList.orEmpty() }.getOrDefault(emptyList())
        val isEnabled = enabledList.any { it.packageName == pkgName }

        val defaultIme = runCatching {
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        }.getOrNull().orEmpty()
        val isSelected = defaultIme.startsWith("$pkgName/")

        _studioState.update {
            it.copy(imeStatus = ImeStatus(isEnabled = isEnabled, isSelected = isSelected))
        }
    }

    fun updateText(newText: String) {
        _studioState.update { it.copy(text = newText) }
    }

    fun insertSampleText() {
        _studioState.update { it.copy(text = OldUyghurCatalog.SAMPLE_TEXT) }
    }

    fun clearText() {
        _studioState.update { it.copy(text = "") }
    }

    fun setVerticalPreview(vertical: Boolean) {
        _studioState.update { it.copy(verticalPreview = vertical) }
    }

    fun setLayoutId(layoutId: String) {
        viewModelScope.launch { prefsRepo.setLayoutId(layoutId) }
    }

    fun setFontChoice(choice: BundledFontChoice) {
        viewModelScope.launch { prefsRepo.setFontChoice(choice) }
    }

    fun setThemeMode(mode: KeyboardThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setHapticFeedback(enabled) }
    }

    fun setKeyPreviewPopup(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setKeyPreviewPopup(enabled) }
    }

    fun setShowKeyHints(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowKeyHints(enabled) }
    }
}
