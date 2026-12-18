package com.example.ui

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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

private data class PendingDocumentSave(
    val bytes: ByteArray,
    val filename: String
)

private class OfflineWebBridge(
    private val context: Context,
    private val onShowMessage: (String) -> Unit,
    private val onRequestCreatePng: (ByteArray, String) -> Unit,
    private val onRequestCreateDocument: (ByteArray, String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun copyToClipboard(text: String) {
        mainHandler.post {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Ancient Uyghur", text))
            onShowMessage("Copied from offline web editor")
        }
    }

    @JavascriptInterface
    fun openKeyboardPicker() {
        mainHandler.post {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        }
    }

    @JavascriptInterface
    fun savePngBase64(dataUrl: String, filename: String): Boolean {
        return try {
            val pngBytes = OfflineFileExporter.decodeDataUrlOrBase64(dataUrl)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val result = OfflineFileExporter.saveImageToGalleryApi29(context, pngBytes, filename)
                mainHandler.post {
                    result.onSuccess { onShowMessage(it) }
                        .onFailure { onShowMessage("Could not save PNG: ${it.message ?: "error"}") }
                }
                result.isSuccess
            } else {
                mainHandler.post { onRequestCreatePng(pngBytes, filename) }
                true
            }
        } catch (t: Throwable) {
            mainHandler.post { onShowMessage("Could not save PNG") }
            false
        }
    }

    @JavascriptInterface
    fun sharePngBase64(dataUrl: String, filename: String): Boolean {
        return try {
            val pngBytes = OfflineFileExporter.decodeDataUrlOrBase64(dataUrl)
            mainHandler.post {
                OfflineFileExporter.sharePng(context, pngBytes, filename)
                    .onFailure { onShowMessage("Could not share PNG") }
            }
            true
        } catch (t: Throwable) {
            mainHandler.post { onShowMessage("Could not share PNG") }
            false
        }
    }

    @JavascriptInterface
    fun saveTextFile(text: String, filename: String, mimeType: String): Boolean {
        return try {
            val safeMime = mimeType.ifBlank { "text/plain" }
            val bytes = text.toByteArray(Charsets.UTF_8)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val result = OfflineFileExporter.saveDocumentToDownloadsApi29(
                    context = context,
                    bytes = bytes,
                    filename = filename,
                    mimeType = safeMime
                )
                mainHandler.post {
                    result.onSuccess { onShowMessage(it) }
                        .onFailure { onShowMessage("Could not save file: ${it.message ?: "error"}") }
                }
                result.isSuccess
            } else {
                mainHandler.post { onRequestCreateDocument(bytes, filename) }
                true
            }
        } catch (t: Throwable) {
            mainHandler.post { onShowMessage("Could not save file") }
            false
        }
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

    // Pending SAF saves (Android 7-9 fallback) and <input type="file"> callback
    var pendingSave by remember { mutableStateOf<PendingDocumentSave?>(null) }
    var fileChooserCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val createPngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val pending = pendingSave
        pendingSave = null
        if (uri != null && pending != null) {
            OfflineFileExporter.writeBytesToUri(context, uri, pending.bytes)
                .onSuccess { onShowMessage("Saved ${pending.filename}") }
                .onFailure { onShowMessage("Could not save ${pending.filename}") }
        }
    }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val pending = pendingSave
        pendingSave = null
        if (uri != null && pending != null) {
            OfflineFileExporter.writeBytesToUri(context, uri, pending.bytes)
                .onSuccess { onShowMessage("Saved ${pending.filename}") }
                .onFailure { onShowMessage("Could not save ${pending.filename}") }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        fileChooserCallback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        fileChooserCallback = null
    }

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
                val bridge = OfflineWebBridge(
                    context = ctx,
                    onShowMessage = onShowMessage,
                    onRequestCreatePng = { bytes, filename ->
                        pendingSave = PendingDocumentSave(bytes, filename)
                        createPngLauncher.launch(OfflineFileExporter.sanitizeFilename(filename, "uyghur-image.png"))
                    },
                    onRequestCreateDocument = { bytes, filename ->
                        pendingSave = PendingDocumentSave(bytes, filename)
                        createDocLauncher.launch(OfflineFileExporter.sanitizeFilename(filename, "uyghur-note.txt"))
                    }
                )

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
                    addJavascriptInterface(bridge, "AndroidBridge")
                    setDownloadListener { url, _, contentDisposition, mimeType, _ ->
                        if (url.startsWith("data:image/png", ignoreCase = true)) {
                            val name = contentDisposition
                                ?.substringAfter("filename=", "")
                                ?.trim('"', ' ')
                                ?.ifBlank { "uyghur-image.png" }
                                ?: "uyghur-image.png"
                            bridge.savePngBase64(url, name)
                        } else if (url.startsWith("data:", ignoreCase = true)) {
                            val bytes = OfflineFileExporter.decodeDataUrlOrBase64(url)
                            val name = contentDisposition
                                ?.substringAfter("filename=", "")
                                ?.trim('"', ' ')
                                ?.ifBlank { "uyghur-export.txt" }
                                ?: "uyghur-export.txt"
                            bridge.saveTextFile(String(bytes, Charsets.UTF_8), name, mimeType ?: "text/plain")
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onShowFileChooser(
                            webView: WebView?,
                            filePathCallback: ValueCallback<Array<Uri>>?,
                            fileChooserParams: FileChooserParams?
                        ): Boolean {
                            fileChooserCallback?.onReceiveValue(null)
                            fileChooserCallback = filePathCallback
                            val acceptTypes = fileChooserParams?.acceptTypes
                                ?.filter { it.isNotBlank() }
                                ?.map { type ->
                                    when (type.lowercase()) {
                                        ".txt" -> "text/plain"
                                        ".json" -> "application/json"
                                        else -> type
                                    }
                                }
                                ?.distinct()
                                ?.toTypedArray()
                            val mimeArray = if (acceptTypes.isNullOrEmpty()) arrayOf("*/*") else acceptTypes
                            return try {
                                openDocumentLauncher.launch(mimeArray)
                                true
                            } catch (e: Exception) {
                                fileChooserCallback?.onReceiveValue(null)
                                fileChooserCallback = null
                                false
                            }
                        }
                    }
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
