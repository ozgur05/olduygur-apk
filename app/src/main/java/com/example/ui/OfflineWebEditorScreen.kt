package com.example.ui

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader

private const val LOCAL_WEB_ORIGIN = "https://appassets.androidplatform.net"
private const val LOCAL_KEYBOARD_PWA_ENTRY = "$LOCAL_WEB_ORIGIN/assets/web/index.html"
private const val LOCAL_TEXT_EDITOR_ENTRY = "$LOCAL_WEB_ORIGIN/assets/web/old_uyghur_text_editor.html"

private enum class OfflineWebMode(val label: String, val url: String) {
    TEXT_EDITOR("Old Uyghur Text Editor", LOCAL_TEXT_EDITOR_ENTRY),
    VIRTUAL_KEYBOARD("Web Keyboard PWA", LOCAL_KEYBOARD_PWA_ENTRY)
}

private class OfflineClipboardBridge(
    private val context: Context,
    private val onCopied: (String) -> Unit
) {
    @JavascriptInterface
    fun copyToClipboard(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Ancient Uyghur", text))
        onCopied("Copied from offline web editor")
    }

    @JavascriptInterface
    fun openKeyboardPicker() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showInputMethodPicker()
    }
}

/**
 * Hosts both bundled offline web tools strictly from APK assets via [WebViewAssetLoader]:
 * 1. Standalone Old Uyghur Text Editor (`old_uyghur_text_editor.html`)
 * 2. Ancient Uyghur Offline Virtual Keyboard & PWA (`index.html`)
 *
 * Network loading is disabled at the WebView engine level (`blockNetworkLoads = true`).
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun OfflineWebEditorScreen(
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var mode by rememberSaveable { mutableStateOf(OfflineWebMode.TEXT_EDITOR) }

    val assetLoader = remember(context) {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .build()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("offline_web_editor_screen")
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OfflineWebMode.entries.forEach { item ->
                        FilterChip(
                            selected = mode == item,
                            onClick = { mode = item },
                            label = { Text(item.label) },
                            modifier = Modifier.testTag("web_mode_${item.name.lowercase()}")
                        )
                    }
                }

                IconButton(
                    onClick = {
                        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        imm?.showInputMethodPicker()
                    },
                    modifier = Modifier.testTag("web_editor_ime_picker_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Keyboard,
                        contentDescription = "Switch Android keyboard"
                    )
                }
            }
        }

        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    isFocusable = true
                    isFocusableInTouchMode = true
                    setOnTouchListener { v, event ->
                        if (event.action == MotionEvent.ACTION_DOWN && !v.hasFocus()) {
                            v.requestFocus()
                        }
                        false
                    }
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        allowFileAccess = false
                        allowContentAccess = false
                        blockNetworkLoads = true
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        setSupportZoom(false)
                    }
                    addJavascriptInterface(
                        OfflineClipboardBridge(ctx, onShowMessage),
                        "AndroidBridge"
                    )
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView,
                            request: WebResourceRequest
                        ): WebResourceResponse? {
                            return assetLoader.shouldInterceptRequest(request.url)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest
                        ): Boolean {
                            return !request.url.toString().startsWith(LOCAL_WEB_ORIGIN)
                        }
                    }
                    tag = mode.url
                    loadUrl(mode.url)
                }
            },
            update = { webView ->
                if (webView.tag != mode.url) {
                    webView.tag = mode.url
                    webView.scrollTo(0, 0)
                    webView.loadUrl(mode.url)
                }
            }
        )
    }
}
