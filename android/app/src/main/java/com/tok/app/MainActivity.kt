package com.tok.app

import android.content.*
import android.net.Uri
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.*

val Context.store by preferencesDataStore("tok")
val THEME = intPreferencesKey("theme")
val VIBRO = booleanPreferencesKey("vibro")
val AUTO = booleanPreferencesKey("auto")
val RESTORE = booleanPreferencesKey("restore")
val LAST = stringPreferencesKey("last")

fun Context.openExternal(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { TokApp() }
    }
}

@Composable
fun TokApp() {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val prefs = context.store.data.collectAsState(null).value
    var screen by rememberSaveable { mutableStateOf("splash") }
    var waited by remember { mutableStateOf(false) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) { fade.animateTo(1f, tween(700)); delay(500); waited = true }
    LaunchedEffect(waited, prefs != null) {
        if (screen == "splash" && waited && prefs != null) screen =
            if (prefs[AUTO] == true || (prefs[RESTORE] == true && prefs[LAST] == "web")) "web" else "home"
    }
    fun tap() {
        if (prefs?.get(VIBRO) != false) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
    fun go(to: String) {
        tap(); screen = to
        scope.launch { context.store.edit { it[LAST] = to } }
    }
    val dark = screen == "splash" || when (prefs?.get(THEME)) { 1 -> true; 2 -> false; else -> isSystemInDarkTheme() }
    SideEffect {
        val bars = WindowCompat.getInsetsController((context as ComponentActivity).window, view)
        bars.isAppearanceLightStatusBars = !dark
        bars.isAppearanceLightNavigationBars = !dark
    }
    val accent = Color(0xFFFE2C55)
    val colors = if (dark) darkColorScheme(
        primary = accent, onPrimary = Color.White, background = Color(0xFF0B0B0B),
        surface = Color(0xFF171717), surfaceContainerHigh = Color(0xFF171717),
        onBackground = Color.White, onSurface = Color.White, onSurfaceVariant = Color(0xFFA0A0A0)
    ) else lightColorScheme(primary = accent)
    MaterialTheme(colors) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.safeDrawingPadding()) {
                when (screen) {
                    "splash", "home" -> Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                        Text("TOK", Modifier.alpha(fade.value), fontSize = 56.sp, fontWeight = FontWeight.Black)
                        Spacer(Modifier.height(32.dp))
                        if (screen == "splash") LinearProgressIndicator(Modifier.width(96.dp)) else {
                            Button({ go("web") }) { Text("Открыть TikTok") }
                            TextButton({ go("settings") }) { Text("Настройки") }
                            Text("Версия 0.1", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    "web" -> TikTokScreen { go("home") }
                    else -> Settings(prefs, ::tap) { go("home") }
                }
            }
        }
    }
}

@Composable
fun Settings(p: Preferences?, tap: () -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun <T> save(key: Preferences.Key<T>, value: T) {
        tap(); scope.launch { context.store.edit { it[key] = value } }
    }
    BackHandler(onBack = back)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TextButton(back) { Text("Назад") }
        Text("Тема")
        listOf("Системная", "Тёмная", "Светлая").forEachIndexed { i, name ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton((p?.get(THEME) ?: 0) == i, { save(THEME, i) })
                Text(name)
            }
        }
        Toggle("Вибрация интерфейса", p?.get(VIBRO) != false) { save(VIBRO, it) }
        Toggle("Сразу открывать TikTok", p?.get(AUTO) == true) { save(AUTO, it) }
        Toggle("Открывать последний экран", p?.get(RESTORE) == true) { save(RESTORE, it) }
        Button({ tap(); WebView(context).apply { clearCache(true); destroy() } }) { Text("Очистить кэш WebView") }
        Spacer(Modifier.height(24.dp))
        Text("Tok 0.1. Разработчик: владелец проекта.\n\nКонфиденциальность: Tok не собирает и не отправляет ваши данные. Cookies хранит WebView на устройстве. На сайте TikTok действует политика TikTok.")
    }
}

@Composable
fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(on, change)
    }
}
