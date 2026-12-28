package com.tok.app

import android.content.Context
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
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
    var splash by rememberSaveable { mutableStateOf(true) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (splash) { fade.animateTo(1f, tween(500)); delay(300); splash = false }
    }
    fun tap() {
        if (prefs?.get(VIBRO) != false) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
    val dark = splash || when (prefs?.get(THEME)) { 1 -> true; 2 -> false; else -> isSystemInDarkTheme() }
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
                // Сайт грузится под заставкой и не пересоздаётся при открытии настроек.
                if (prefs != null) TikTokScreen(prefs, ::tap)
                if (splash || prefs == null) Surface(Modifier.fillMaxSize()) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("TOK", Modifier.alpha(fade.value), fontSize = 56.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}
