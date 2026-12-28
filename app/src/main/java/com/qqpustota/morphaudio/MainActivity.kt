package com.qqpustota.morphaudio

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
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
import java.io.IOException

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

    val legacyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scope.launch { convertAllFiles(context, selected, format, quality, names,
            onStatus = { status = it }, onProgress = { current, total -> done = current; progress = current.toFloat() / total.coerceAtLeast(1) },
            onBusy = { busy = it }) }
        else status = "Нужно разрешение на сохранение файлов в Download"
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        selected = uris
        names = uris.map { uri -> queryDisplayName(context, uri) }
        status = if (uris.isEmpty()) "Файлы не выбраны" else "Выбрано файлов: ${uris.size}"
        done = 0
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
                        OutlinedButton(onClick = { picker.launch(arrayOf("audio/*", "application/ogg", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(17.dp)) {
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
                                listOf("mp3", "flac", "opus", "ogg", "m4a", "wav").forEach { f ->
                                    DropdownMenuItem(text = { Text(f.uppercase()) }, onClick = { format = f; expanded = false })
                                }
                            }
                        }
                        if (format != "flac" && format != "wav") {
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
                        onClick = {
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                                context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                            ) {
                                legacyPermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            } else {
                                scope.launch {
                                    convertAllFiles(context, selected, format, quality, names,
                                        onStatus = { status = it },
                                        onProgress = { current, total -> done = current; progress = current.toFloat() / total.coerceAtLeast(1) },
                                        onBusy = { busy = it })
                                }
                            }
                        },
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
                            Text("Поддерживаются WAV · FLAC · MP3 · OPUS · OGG · M4A; FSB (импорт при поддерживаемом банке)", color = Color(0xFFAAA5C5), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                item {
                    Text("Готовые файлы сохраняются в папку Download", color = Color(0xFFAAA5C5), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String {
    val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
    context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
        val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (column >= 0 && cursor.moveToFirst()) {
            cursor.getString(column)?.takeIf { it.isNotBlank() }?.let { return it }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "Аудиофайл"
}

private fun quote(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""


private suspend fun convertAllFiles(
    context: android.content.Context,
    files: List<Uri>,
    format: String,
    quality: String,
    names: List<String>,
    onStatus: (String) -> Unit,
    onProgress: (Int, Int) -> Unit,
    onBusy: (Boolean) -> Unit
) {
    if (files.isEmpty()) return
    onBusy(true)
    var successes = 0
    val failures = mutableListOf<String>()
    try {
        files.forEachIndexed { index, uri ->
            var input: File? = null
            var output: File? = null
            try {
                onStatus("Обработка ${index + 1} из ${files.size}…")
                input = withContext(Dispatchers.IO) {
                    val temp = File(context.cacheDir, "morph_input_${System.nanoTime()}.audio")
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: throw IOException("Не удалось открыть выбранный файл")
                    stream.use { source -> temp.outputStream().use { target -> source.copyTo(target) } }
                    if (!temp.exists() || temp.length() == 0L) throw IOException("Исходный файл пуст")
                    temp
                }
                val originalName = names.getOrNull(index)?.takeIf { it.isNotBlank() } ?: "Аудиофайл"
                val baseName = originalName.substringBeforeLast('.', originalName).ifBlank { originalName }
                output = File(context.cacheDir, "$baseName.$format")
                val args = mutableListOf("-y", "-i", input.absolutePath, "-vn", "-map", "0:a:0")
                when (format) {
                    "mp3" -> args.addAll(listOf("-c:a", "libmp3lame", "-b:a", quality, "-f", "mp3"))
                    "opus" -> args.addAll(listOf("-c:a", "libopus", "-b:a", quality, "-vbr", "on", "-f", "opus"))
                    "ogg" -> args.addAll(listOf("-c:a", "libvorbis", "-b:a", quality, "-f", "ogg"))
                    "flac" -> args.addAll(listOf("-c:a", "flac", "-compression_level", "5", "-f", "flac"))
                    "m4a" -> args.addAll(listOf("-c:a", "aac", "-b:a", quality, "-f", "ipod"))
                    "wav" -> args.addAll(listOf("-c:a", "pcm_s16le", "-f", "wav"))
                }
                args.add(output.absolutePath)

                val session = withContext(Dispatchers.IO) {
                    FFmpegKit.executeWithArguments(args.toTypedArray())
                }
                if (!ReturnCode.isSuccess(session.returnCode)) {
                    val detail = session.allLogsAsString?.lineSequence()?.lastOrNull { it.isNotBlank() }
                        ?.takeLast(160) ?: "код ${session.returnCode}"
                    throw IOException("FFmpeg: $detail")
                }
                if (!output.exists() || output.length() == 0L) {
                    throw IOException("Конвертер не создал выходной файл")
                }

                withContext(Dispatchers.IO) {
                    saveIntoDownloads(context, output, mimeForFormat(format))
                }
                successes++
            } catch (e: Throwable) {
                // Also catch native-library linkage errors; Exception misses UnsatisfiedLinkError.
                val name = names.getOrNull(index) ?: "Файл ${index + 1}"
                val detail = e.message ?: e.javaClass.simpleName
                failures.add("$name: ${e.javaClass.simpleName}: $detail")
            } finally {
                withContext(Dispatchers.IO) {
                    input?.delete()
                    output?.delete()
                }
                onProgress(index + 1, files.size)
            }
        }
        onStatus(
            if (failures.isEmpty()) "Готово: успешно $successes из ${files.size}. Файлы находятся в Download."
            else "Завершено: успешно $successes из ${files.size}. Ошибок: ${failures.size}. ${failures.first()}"
        )
    } finally {
        onBusy(false)
    }
}

private fun mimeForFormat(format: String): String = when (format) {
    "mp3" -> "audio/mpeg"
    "flac" -> "audio/flac"
    "opus" -> "audio/opus"
    "m4a" -> "audio/mp4"
    "wav" -> "audio/wav"
    else -> "audio/ogg"
}

private fun saveIntoDownloads(context: android.content.Context, source: File, mimeType: String) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, source.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val destination = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Не удалось создать файл в Download")
        try {
            val output = context.contentResolver.openOutputStream(destination)
                ?: throw IOException("Не удалось записать файл в Download")
            output.use { target -> source.inputStream().use { it.copyTo(target) } }
            val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            context.contentResolver.update(destination, ready, null, null)
        } catch (error: Exception) {
            context.contentResolver.delete(destination, null, null)
            throw error
        }
    } else {
        @Suppress("DEPRECATION")
        val directory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!directory.exists() && !directory.mkdirs()) throw IOException("Не удалось создать папку Download")
        val destination = File(directory, source.name)
        source.copyTo(destination, overwrite = true)
    }
}
