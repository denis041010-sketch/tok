package com.tok.app

import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(prefs: Preferences, web: WebView, tap: () -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    fun <T> save(key: Preferences.Key<T>, value: T) {
        tap(); scope.launch { context.store.edit { it[key] = value } }
    }
    BackHandler(onBack = back)
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            TextButton(back) { Text("Назад") }
            listOf("Системная тема", "Тёмная тема", "Светлая тема").forEachIndexed { i, name ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton((prefs[THEME] ?: 0) == i, { save(THEME, i) })
                    Text(name)
                }
            }
            Toggle("Вибрация интерфейса", prefs[VIBRO] != false) { save(VIBRO, it) }
            Toggle("Загружать TikTok при запуске", prefs[AUTO] != false) { save(AUTO, it) }
            Toggle("Сохранять последнюю страницу", prefs[RESTORE] == true) { save(RESTORE, it) }
            TextButton({ tap(); web.clearCache(true); context.toast("Кэш очищен") }) { Text("Очистить кэш") }
            TextButton({
                tap(); web.clearHistory()
                scope.launch { context.store.edit { it.remove(LAST) } }
                context.toast("История очищена")
            }) { Text("Очистить историю навигации") }
            TextButton({ tap(); confirm = true }) { Text("Удалить cookies и выйти из аккаунта") }
            Spacer(Modifier.height(16.dp))
            Text("Tok 0.1, ${RustBridge.diagnostics()}\nРазработчик: владелец проекта.\n\nКонфиденциальность: Tok не собирает и не отправляет ваши данные. Cookies хранятся в WebView на устройстве. На сайте действует политика TikTok.")
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Удалить cookies?") },
        text = { Text("Вы выйдете из аккаунта, данные сайта будут удалены.") },
        confirmButton = {
            TextButton({
                confirm = false
                WebStorage.getInstance().deleteAllData()
                CookieManager.getInstance().removeAllCookies { web.reload() }
            }) { Text("Удалить") }
        },
        dismissButton = { TextButton({ confirm = false }) { Text("Отмена") } }
    )
}

@Composable
private fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(on, change)
    }
}
