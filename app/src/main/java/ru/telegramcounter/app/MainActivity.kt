package ru.telegramcounter.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

data class MemberStat(val name: String, val count: Int, val percent: Float)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TelegramCounterScreen() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelegramCounterScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var stats by remember { mutableStateOf<List<MemberStat>>(emptyList()) }
    var total by remember { mutableIntStateOf(0) }
    var fileName by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf("Загрузите JSON-экспорт Telegram, чтобы начать.") }

    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) try {
            val jsonText = context.contentResolver.openInputStream(uri)?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            } ?: throw IllegalArgumentException("Не удалось открыть файл")
            val result = parseTelegramExport(jsonText)
            stats = result.second
            total = result.first
            fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "JSON"
            error = null
            info = "Файл обработан. Данные остаются на вашем устройстве."
        } catch (e: Exception) {
            error = e.message ?: "Не удалось прочитать JSON-файл"
        }
    }

    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) try {
            val csv = buildString {
                append("Участник,Сообщений,Доля (%)\n")
                stats.forEach { s ->
                    val safeName = s.name.replace("\"", "\"\"")
                    append("\"$safeName\",${s.count},${String.format(Locale.US, "%.1f", s.percent)}\n")
                }
            }
            context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write("\uFEFF")
                it.write(csv)
            }
            info = "CSV-файл сохранён."
        } catch (e: Exception) {
            error = "Не удалось сохранить CSV: ${e.message}"
        }
    }

    val filtered = stats.filter { it.name.contains(search, ignoreCase = true) }
    MaterialTheme(colorScheme = lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF2878D0))) {
        Scaffold(topBar = { CenterAlignedTopAppBar(title = { Text("💬 Telegram Counter", fontWeight = FontWeight.Bold) }) }) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text("Кто сколько написал?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Подсчёт сообщений участников группового чата", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Загрузить историю чата", fontWeight = FontWeight.SemiBold)
                            Text("Выберите result.json, экспортированный из Telegram Desktop.")
                            Button(onClick = { openFile.launch(arrayOf("application/json", "text/*", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Выбрать JSON-файл")
                            }
                            if (fileName.isNotBlank()) Text("Файл: $fileName", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (error != null) item { Text(error!!, color = MaterialTheme.colorScheme.error) }
                else item { Text(info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (stats.isNotEmpty()) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("Всего сообщений", total.toString(), Modifier.weight(1f))
                            MetricCard("Участников", stats.size.toString(), Modifier.weight(1f))
                        }
                    }
                    item {
                        Card(shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                Text("Самый активный участник", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(stats.first().name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("${stats.first().count} сообщений · ${"%.1f".format(Locale.US, stats.first().percent)}% от всех")
                            }
                        }
                    }
                    item {
                        OutlinedTextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Найти участника") }, singleLine = true)
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Рейтинг участников", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("${filtered.size} чел.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(filtered) { MemberRow(it) }
                    item {
                        OutlinedButton(onClick = { saveCsv.launch("telegram_message_counts.csv") }, modifier = Modifier.fillMaxWidth()) {
                            Text("Сохранить статистику в CSV")
                        }
                    }
                } else item {
                    Text("Как получить файл:\n1. Откройте Telegram Desktop.\n2. В нужной группе нажмите ⋮ → Экспорт истории чата.\n3. Выберите JSON / машиночитаемый формат.\n4. Перенесите result.json на телефон.", style = MaterialTheme.typography.bodyMedium)
                }
                item {
                    Text("Считаются обычные сообщения, в том числе сообщения с медиа. Сервисные события не учитываются.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun MemberRow(member: MemberStat) {
    Card(shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(member.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text("${member.count}", fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(progress = { member.percent / 100f }, modifier = Modifier.fillMaxWidth().height(8.dp), trackColor = MaterialTheme.colorScheme.surfaceVariant)
            Text("${"%.1f".format(Locale.US, member.percent)}% сообщений", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun parseTelegramExport(jsonText: String): Pair<Int, List<MemberStat>> {
    val root = JSONObject(jsonText)
    val messages = root.optJSONArray("messages")
        ?: throw IllegalArgumentException("В JSON нет массива messages. Нужен result.json из экспорта Telegram Desktop.")
    val counts = linkedMapOf<String, Int>()
    var total = 0
    for (i in 0 until messages.length()) {
        val message = messages.optJSONObject(i) ?: continue
        if (message.optString("type") != "message") continue
        val from = message.opt("from")
        val fromId = message.optString("from_id", "")
        val sender = (if (from is String) from else if (fromId.isNotBlank()) fromId else "Неизвестный участник")
            .ifBlank { "Неизвестный участник" }
        counts[sender] = (counts[sender] ?: 0) + 1
        total++
    }
    if (total == 0) throw IllegalArgumentException("В файле не найдено обычных сообщений.")
    return total to counts.entries.sortedByDescending { it.value }.map { (name, count) ->
        MemberStat(name, count, count * 100f / total)
    }
}
