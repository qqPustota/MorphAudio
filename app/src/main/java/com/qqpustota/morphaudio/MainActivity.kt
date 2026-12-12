package com.qqpustota.morphaudio

import android.content.ContentValues
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MorphAudioScreen() }
    }
}

private val Ink = Color(0xFF17152B)
private val Violet = Color(0xFF7657F6)
private val Teal = Color(0xFF27C6B3)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MorphAudioScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var names by remember { mutableStateOf<List<String>>(emptyList()) }
    var format by remember { mutableStateOf("mp3") }
    var quality by remember { mutableStateOf("192k") }
    var expanded by remember { mutableStateOf(false) }
    var qualityExpanded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Выберите аудиофайлы для начала") }
    var progress by remember { mutableStateOf(0f) }
    var done by remember { mutableIntStateOf(0) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        selected = uris
        names = uris.map { uri -> uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "Аудиофайл" }
        status = if (uris.isEmpty()) "Файлы не выбраны" else "Выбрано файлов: ${uris.size}"
        done = 0
    }

    fun mimeFor(ext: String) = when (ext) {
        "mp3" -> "audio/mpeg"
        "flac" -> "audio/flac"
        "opus" -> "audio/opus"
        else -> "audio/ogg"
    }

    suspend fun convertAll() {
        busy = true
        done = 0
        progress = 0f
        var successes = 0
        val folder = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "MorphAudio")
        folder.mkdirs()
        selected.forEachIndexed { index, uri ->
            try {
                status = "Обработка ${index + 1} из ${selected.size}…"
                val input = withContext(Dispatchers.IO) {
                    val ext = context.contentResolver.getType(uri)?.substringAfter('/') ?: "audio"
                    File(context.cacheDir, "input_${System.nanoTime()}.${ext.replace("mpeg", "mp3")}")
                        .also { out -> context.contentResolver.openInputStream(uri)?.use { src -> out.outputStream().use(src::copyTo) } }
                }
                val output = File(folder, "MorphAudio_${System.currentTimeMillis()}_${index + 1}.$format")
                val args = mutableListOf("-y", "-i", input.absolutePath, "-vn")
                when (format) {
                    "mp3" -> args.addAll(listOf("-c:a", "libmp3lame", "-b:a", quality))
                    "opus" -> args.addAll(listOf("-c:a", "libopus", "-b:a", quality))
                    "ogg" -> args.addAll(listOf("-c:a", "libvorbis", "-b:a", quality))
                    "flac" -> args.addAll(listOf("-c:a", "flac", "-compression_level", "5"))
                }
                args.add(output.absolutePath)
                val session = withContext(Dispatchers.IO) {
                    FFmpegKit.execute(args.joinToString(" ") { quote(it) })
                }
                if (ReturnCode.isSuccess(session.returnCode)) {
                    withContext(Dispatchers.IO) {
                        val values = ContentValues().apply {
                            put(MediaStore.Audio.Media.DISPLAY_NAME, output.name)
                            put(MediaStore.Audio.Media.MIME_TYPE, mimeFor(format))
                            put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/MorphAudio")
                            put(MediaStore.Audio.Media.IS_PENDING, 1)
                        }
                        val dest = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                        if (dest != null) {
                            context.contentResolver.openOutputStream(dest)?.use { target -> output.inputStream().use { it.copyTo(target) } }
                            values.clear()
                            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                            context.contentResolver.update(dest, values, null, null)
                        }
                        output.delete()
                        input.delete()
                    }
                    successes++
                } else {
                    status = "Не удалось преобразовать: ${names.getOrNull(index) ?: "файл"}"
                }
            } catch (e: Exception) {
                status = "Ошибка: ${e.localizedMessage ?: "неизвестная ошибка"}"
            }
            done = index + 1
            progress = done.toFloat() / selected.size.coerceAtLeast(1)
        }
        busy = false
        status = "Готово: успешно ${successes} из ${selected.size}. Папка: Музыка/MorphAudio"
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFB7A7FF), secondary = Teal,
            background = Ink, surface = Color(0xFF24213D),
            onBackground = Color(0xFFF6F3FF), onSurface = Color(0xFFF6F3FF)
        )
    ) {
        Scaffold(containerColor = Ink) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(52.dp).background(Brush.linearGradient(listOf(Violet, Teal)), RoundedCornerShape(17.dp)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.GraphicEq, null, tint = Color.White, modifier = Modifier.size(31.dp))
                        }
                        Column {
                            Text("MorphAudio", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                            Text("OFFLINE AUDIO CONVERTER", color = Color(0xFFAAA5C5), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                item {
                    Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF49328E), Color(0xFF176B70))), RoundedCornerShape(26.dp)).padding(22.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Преобразуй звук.", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Конвертация аудио прямо на устройстве. Без загрузки файлов в интернет.", color = Color.White.copy(alpha = .85f))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF8CFFE6), modifier = Modifier.size(17.dp))
                                Text("Работает офлайн", color = Color.White, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("1. Аудиофайлы", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { picker.launch(arrayOf("audio/*", "application/ogg")) }, modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(17.dp)) {
                            Icon(Icons.Rounded.FolderOpen, null)
                            Spacer(Modifier.width(10.dp))
                            Text(if (selected.isEmpty()) "Выбрать файлы" else "Добавить / заменить файлы")
                        }
                        if (names.isNotEmpty()) {
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF24213D)), shape = RoundedCornerShape(18.dp)) {
                                Column(Modifier.padding(14.dp)) {
                                    names.forEachIndexed { i, name ->
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                                            Icon(Icons.Rounded.AudioFile, null, tint = Teal)
                                            Spacer(Modifier.width(9.dp))
                                            Text(name, maxLines = 1, modifier = Modifier.weight(1f))
                                            Text(" ${i + 1}", color = Color(0xFFAAA5C5))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("2. Формат результата", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                            OutlinedTextField(value = format.uppercase(), onValueChange = {}, readOnly = true, label = { Text("Конвертировать в") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.menuAnchor().fillMaxWidth(), shape = RoundedCornerShape(16.dp))
                            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                listOf("mp3", "flac", "opus", "ogg").forEach { f ->
                                    DropdownMenuItem(text = { Text(f.uppercase()) }, onClick = { format = f; expanded = false })
                                }
                            }
                        }
                        if (format != "flac") {
                            ExposedDropdownMenuBox(expanded = qualityExpanded, onExpandedChange = { qualityExpanded = it }) {
                                OutlinedTextField(value = quality, onValueChange = {}, readOnly = true, label = { Text("Битрейт") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(qualityExpanded) }, modifier = Modifier.menuAnchor().fillMaxWidth(), shape = RoundedCornerShape(16.dp))
                                ExposedDropdownMenu(expanded = qualityExpanded, onDismissRequest = { qualityExpanded = false }) {
                                    listOf("96k", "128k", "160k", "192k", "256k", "320k").forEach { q ->
                                        DropdownMenuItem(text = { Text(q) }, onClick = { quality = q; qualityExpanded = false })
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Button(
                        onClick = { scope.launch { convertAll() } },
                        enabled = selected.isNotEmpty() && !busy,
                        modifier = Modifier.fillMaxWidth().height(60.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Violet)
                    ) {
                        Icon(Icons.Rounded.SwapVert, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (busy) "Конвертация…" else "Конвертировать", fontWeight = FontWeight.Bold)
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF24213D)), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text("Статус", fontWeight = FontWeight.Bold)
                            Text(status, color = Color(0xFFD4D0E8))
                            if (busy) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = Teal)
                            Text("Поддерживаются FLAC · MP3 · OPUS · OGG", color = Color(0xFFAAA5C5), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                item {
                    Text("Готовые файлы сохраняются в Музыка/MorphAudio", color = Color(0xFFAAA5C5), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun quote(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
