package com.tunisianprayertimes.mosqueadmin

import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream

/** Only this device's loopback proxy is reachable from the dashboard. */
@Composable
internal fun DashboardView(proxy: DashboardProxy, section: String, modifier: Modifier, onBack: () -> Unit) {
    var widget by remember { mutableStateOf<WebView?>(null) }
    var fileResult by remember { mutableStateOf<ValueCallback<Array<android.net.Uri>>?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files ->
        fileResult?.onReceiveValue(files.takeIf { it.isNotEmpty() }?.toTypedArray())
        fileResult = null
    }
    val fontScale = LocalConfiguration.current.fontScale
    BackHandler { widget?.takeIf { it.canGoBack() }?.goBack() ?: onBack() }
    DisposableEffect(proxy) {
        onDispose {
            fileResult?.onReceiveValue(null)
            widget?.apply { stopLoading(); destroy() }
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.useWideViewPort = true
                settings.textZoom = 100
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.setSupportMultipleWindows(false)
                settings.javaScriptCanOpenWindowsAutomatically = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame || !allowed(request)) return true
                        if (section == "mosque" && request.url.path == "/setup-done") {
                            onBack()
                            return true
                        }
                        return false
                    }

                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                        if (allowed(request)) null else WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden",
                            emptyMap(), ByteArrayInputStream(ByteArray(0)))

                    private fun allowed(request: WebResourceRequest): Boolean {
                        val address = request.url
                        return address.scheme == "http" && address.encodedAuthority == proxy.origin.removePrefix("http://")
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onShowFileChooser(
                        view: WebView,
                        result: ValueCallback<Array<android.net.Uri>>,
                        params: FileChooserParams,
                    ): Boolean {
                        fileResult?.onReceiveValue(null)
                        fileResult = result
                        picker.launch(arrayOf("image/jpeg", "image/png", "image/webp"))
                        return true
                    }
                }
                widget = this
                loadUrl(proxy.url(section, fontScale))
            }
        },
    )
}
