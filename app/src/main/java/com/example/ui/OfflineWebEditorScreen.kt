package com.example.ui

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader

private const val LOCAL_WEB_ORIGIN = "https://appassets.androidplatform.net"
private const val LOCAL_WEB_ENTRY = "$LOCAL_WEB_ORIGIN/assets/web/index.html"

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
}

/**
 * Hosts the bundled offline Web Keyboard & PWA strictly from APK assets via [WebViewAssetLoader].
 * Network loading is disabled at the WebView engine level (`blockNetworkLoads = true`).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfflineWebEditorScreen(
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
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
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        allowFileAccess = false
                        allowContentAccess = false
                        blockNetworkLoads = true
                        cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
                        setSupportZoom(false)
                    }
                    addJavascriptInterface(
                        OfflineClipboardBridge(ctx, onShowMessage),
                        "AndroidBridge"
                    )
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
                            // Keep navigation strictly inside bundled local assets
                            return !request.url.toString().startsWith(LOCAL_WEB_ORIGIN)
                        }
                    }
                    loadUrl(LOCAL_WEB_ENTRY)
                }
            }
        )
    }
}
