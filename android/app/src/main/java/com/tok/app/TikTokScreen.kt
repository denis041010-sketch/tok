package com.tok.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.*
import android.webkit.*
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.*
import androidx.datastore.preferences.core.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.launch

private const val HOME = "https://www.tiktok.com/"

fun Context.toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

// Селектор ограничивает выбор браузерами, чтобы ссылку не перехватило другое приложение.
private fun Context.openInBrowser(url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    intent.selector = Intent(Intent.ACTION_VIEW, Uri.parse("https://")).addCategory(Intent.CATEGORY_BROWSABLE)
    runCatching { startActivity(intent) }.onFailure { toast("Браузер не найден") }
}

// Прячет кнопки, зовущие в приложение TikTok. Ищет по тексту, потому что имена классов на сайте меняются.
private const val HIDE_PROMO = """
(() => {
  if (window.__tok || !document.body) return;
  window.__tok = true;
  const re = /^(смотреть|открыть|дивитися|переглянути|відкрити|watch|open|get|use)\s+((в|у|на|on|in|the)\s+)?(tiktok|app|приложени\S+|застосун\S+|додат\S+)$/i;
  const hide = () => {
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
    let node;
    while ((node = walker.nextNode())) {
      if (!re.test(node.nodeValue.trim())) continue;
      const el = node.parentElement.closest('button,a,[role=button]') || node.parentElement;
      el.style.setProperty('display', 'none', 'important');
    }
  };
  let timer;
  new MutationObserver(() => {
    if (!timer) timer = setTimeout(() => { timer = 0; hide(); }, 300);
  }).observe(document.body, { childList: true, subtree: true, characterData: true });
  hide();
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TikTokScreen(prefs: Preferences, tap: () -> Unit) {
    val activity = LocalContext.current as ComponentActivity
    val scope = rememberCoroutineScope()
    val restore by rememberUpdatedState(prefs[RESTORE] == true)
    val start = remember { RustBridge.startUrl(if (prefs[RESTORE] == true) prefs[LAST].orEmpty() else "") }
    var started by remember { mutableStateOf(prefs[AUTO] != false) }
    var progress by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var canBack by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var external by remember { mutableStateOf<String?>(null) }
    var custom by remember { mutableStateOf<View?>(null) }
    var callback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val web = remember {
        WebView(activity).apply {
            layoutParams = ViewGroup.LayoutParams(-1, -1)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress }
                override fun onShowCustomView(view: View, cb: CustomViewCallback) {
                    custom = view
                    callback = cb
                    view.setBackgroundColor(android.graphics.Color.BLACK)
                    val window = activity.window
                    (window.decorView as ViewGroup).addView(view, ViewGroup.LayoutParams(-1, -1))
                    val bars = WindowCompat.getInsetsController(window, window.decorView)
                    bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    bars.hide(WindowInsetsCompat.Type.systemBars())
                }
                override fun onHideCustomView() {
                    val window = activity.window
                    custom?.let { (window.decorView as ViewGroup).removeView(it) }
                    custom = null
                    WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
                }
            }
            webViewClient = object : WebViewClient() {
                // true: WebView никуда не переходит. Наружу ссылки TikTok не передаются.
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    if (!request.isForMainFrame) return false
                    val url = request.url.toString()
                    if (request.url.host == "accounts.google.com") {
                        activity.toast("Вход через Google здесь не работает. Войдите по телефону, почте или имени.")
                        return true
                    }
                    val kind = RustBridge.classify(url)
                    if (kind == 1) external = url
                    if (kind == 2 && request.hasGesture()) activity.toast("Это доступно только вне Tok, переход отменён")
                    return kind != 0
                }
                override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) { failed = false }
                override fun onPageFinished(view: WebView, url: String?) {
                    if (url != null && RustBridge.classify(url) == 0) view.evaluateJavascript(HIDE_PROMO, null)
                }
                override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                    canBack = view.canGoBack()
                    canForward = view.canGoForward()
                    if (restore && url != null && RustBridge.classify(url) == 0) {
                        scope.launch { activity.store.edit { it[LAST] = url } }
                    }
                }
                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) failed = true
                }
            }
            if (started) loadUrl(start)
        }
    }

    DisposableEffect(web) { onDispose { web.destroy() } }
    LifecycleResumeEffect(web) {
        web.onResume()
        onPauseOrDispose { web.onPause(); CookieManager.getInstance().flush() }
    }
    LaunchedEffect(showSettings) { if (showSettings) web.onPause() else web.onResume() }
    BackHandler(enabled = custom != null || canBack) {
        if (custom != null) callback?.onCustomViewHidden() else web.goBack()
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
            Box(Modifier.weight(1f)) {
                AndroidView({ web }, Modifier.fillMaxSize())
                if (!started || failed) Column(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                    Arrangement.Center, Alignment.CenterHorizontally
                ) {
                    if (failed) Text("Страница не загрузилась. Проверьте интернет.")
                    Button({
                        if (started) web.reload() else web.loadUrl(start)
                        started = true
                        failed = false
                    }) { Text(if (failed) "Повторить" else "Открыть TikTok") }
                }
            }
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface), Arrangement.SpaceAround) {
                Nav(Icons.AutoMirrored.Filled.ArrowBack, "Назад", canBack) { tap(); web.goBack() }
                Nav(Icons.AutoMirrored.Filled.ArrowForward, "Вперёд", canForward) { tap(); web.goForward() }
                Nav(Icons.Filled.Refresh, "Обновить") { tap(); web.reload() }
                Nav(Icons.Filled.Home, "Домой") { tap(); started = true; web.loadUrl(HOME) }
                Nav(Icons.Filled.Settings, "Настройки") { tap(); showSettings = true }
            }
        }
        if (showSettings) SettingsScreen(prefs, web, tap) {
            showSettings = false
            canBack = web.canGoBack()
            canForward = web.canGoForward()
        }
    }
    external?.let { url ->
        AlertDialog(
            onDismissRequest = { external = null },
            title = { Text("Открыть в браузере?") },
            text = { Text(Uri.parse(url).host ?: url) },
            confirmButton = { TextButton({ external = null; activity.openInBrowser(url) }) { Text("Открыть") } },
            dismissButton = { TextButton({ external = null }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun Nav(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick, enabled = enabled) { Icon(icon, label) }
}
