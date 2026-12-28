package com.tok.app

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect

private const val HOME = "https://www.tiktok.com/"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TikTokScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var external by remember { mutableStateOf<String?>(null) }
    val web = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(-1, -1)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    if (!request.isForMainFrame) return false
                    val url = request.url.toString()
                    val kind = RustBridge.classify(url)
                    if (kind == 1) external = url
                    return kind != 0
                }
                override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) { failed = false }
                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) failed = true
                }
            }
            loadUrl(HOME)
        }
    }
    BackHandler { if (web.canGoBack()) web.goBack() else onClose() }
    DisposableEffect(web) { onDispose { web.destroy() } }
    LifecycleResumeEffect(web) { web.onResume(); onPauseOrDispose { web.onPause() } }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            TextButton(onClose) { Text("Домой") }
            TextButton({ web.reload() }) { Text("Обновить") }
            TextButton({ context.openExternal(web.url ?: HOME) }) { Text("Открыть вне Tok") }
        }
        if (progress < 100) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
        Box(Modifier.weight(1f)) {
            AndroidView({ web }, Modifier.fillMaxSize())
            if (failed) Column(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                Arrangement.Center, Alignment.CenterHorizontally
            ) {
                Text("Страница не загрузилась. Проверьте интернет.")
                Button({ failed = false; web.reload() }) { Text("Повторить") }
            }
        }
    }
    external?.let { url ->
        AlertDialog(
            onDismissRequest = { external = null },
            title = { Text("Открыть внешний сайт?") },
            text = { Text(Uri.parse(url).host ?: url) },
            confirmButton = { TextButton({ external = null; context.openExternal(url) }) { Text("Открыть") } },
            dismissButton = { TextButton({ external = null }) { Text("Отмена") } }
        )
    }
}
