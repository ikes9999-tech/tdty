package com.tdty.app

import android.Manifest
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import java.util.zip.ZipFile

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) { TdtyApp() }
            }
        }
    }
}

enum class Screen { Home, Files, TextReader, ComicReader, Notice }

enum class OpenKind { Directory, Text, Comic, Notice }

data class OpenResult(val kind: OpenKind, val target: String, val message: String = "")

data class FileItem(val file: File, val isDirectory: Boolean = file.isDirectory)

private fun resolveOpenType(file: File): OpenResult {
    if (file.isDirectory) {
        val images = file.listFiles()?.count { it.isFile && it.extension.lowercase() in IMAGE_EXTENSIONS } ?: 0
        return if (images >= 2) OpenResult(OpenKind.Comic, file.absolutePath) else OpenResult(OpenKind.Directory, file.absolutePath)
    }

    val ext = file.extension.lowercase()
    return when (ext) {
        "txt", "md", "log" -> OpenResult(OpenKind.Text, file.absolutePath)
        "jpg", "jpeg", "png", "webp" -> OpenResult(OpenKind.Comic, file.absolutePath)
        "cbz", "zip" -> OpenResult(OpenKind.Comic, file.absolutePath)
        "pdf", "epub" -> OpenResult(
            OpenKind.Notice,
            file.absolutePath,
            "$ext 형식은 내장 렌더러 대신 외부 앱 열기를 권장합니다. 다음 버전에서 고급 렌더러를 추가하겠습니다."
        )
        else -> OpenResult(OpenKind.Notice, file.absolutePath, "지원하지 않는 형식입니다: .$ext")
    }
}

private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TdtyApp() {
    val context = LocalContext.current

    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    var currentDir by rememberSaveable { mutableStateOf(Environment.getExternalStorageDirectory().absolutePath) }
    var selectedTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var noticeMessage by rememberSaveable { mutableStateOf("") }
    var readerFocusMode by rememberSaveable { mutableStateOf(true) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    LaunchedEffect(Unit) {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms += Manifest.permission.READ_MEDIA_IMAGES
            perms += Manifest.permission.READ_MEDIA_VIDEO
            perms += Manifest.permission.READ_MEDIA_AUDIO
        } else {
            perms += Manifest.permission.READ_EXTERNAL_STORAGE
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    Scaffold(topBar = {
        if (readerFocusMode || screen == Screen.Home || screen == Screen.Files || screen == Screen.Notice) {
            TopAppBar(
                title = { Text("Tdty Reader") },
                actions = {
                    IconButton(onClick = { screen = Screen.Home }) {
                        Icon(Icons.Default.Home, contentDescription = "home")
                    }
                    IconButton(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                    }) {
                        Icon(Icons.Default.Settings, contentDescription = "permission")
                    }
                }
            )
        }
    }) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (screen) {
                Screen.Home -> HomeScreen(
                    onOpenFiles = { screen = Screen.Files },
                    onSearchNaverSeries = {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://series.naver.com/search/search.series?t=all&fs=true&q="))
                        )
                    }
                )

                Screen.Files -> FileBrowserScreen(
                    initialDir = currentDir,
                    onBack = { screen = Screen.Home },
                    onPathChanged = { currentDir = it },
                    onOpen = {
                        when (it.kind) {
                            OpenKind.Directory -> currentDir = it.target
                            OpenKind.Text -> {
                                selectedTarget = it.target
                                readerFocusMode = false
                                screen = Screen.TextReader
                            }
                            OpenKind.Comic -> {
                                selectedTarget = it.target
                                readerFocusMode = false
                                screen = Screen.ComicReader
                            }
                            OpenKind.Notice -> {
                                selectedTarget = it.target
                                noticeMessage = it.message
                                screen = Screen.Notice
                            }
                        }
                    }
                )

                Screen.TextReader -> selectedTarget?.let {
                    TextReaderScreen(filePath = it, onExit = {
                        readerFocusMode = true
                        screen = Screen.Files
                    })
                }

                Screen.ComicReader -> selectedTarget?.let {
                    ComicReaderScreen(targetPath = it, onExit = {
                        readerFocusMode = true
                        screen = Screen.Files
                    })
                }

                Screen.Notice -> NoticeScreen(message = noticeMessage, target = selectedTarget.orEmpty(), onBack = {
                    screen = Screen.Files
                })
            }
        }
    }
}

@Composable
fun HomeScreen(onOpenFiles: () -> Unit, onSearchNaverSeries: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("다용도 파일관리자 + 텍스트/만화 뷰어", style = MaterialTheme.typography.headlineSmall)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("리더 집중 모드")
                Text("본문 중심 UI를 우선으로 표시하고, 필요한 컨트롤만 노출합니다.")
                Button(onClick = onSearchNaverSeries) {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("네이버 시리즈 검색")
                }
            }
        }
        Button(onClick = onOpenFiles, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Icon(Icons.Default.Folder, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("파일 탐색 시작")
        }
    }
}

@Composable
fun NoticeScreen(message: String, target: String, onBack: () -> Unit) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text("열기 안내", style = MaterialTheme.typography.headlineSmall)
        Text(message)
        Text(target, style = MaterialTheme.typography.bodySmall)
        Button(onClick = {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", File(target))
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(intent)
        }) {
            Text("외부 앱으로 열기")
        }
        TextButton(onClick = onBack) { Text("돌아가기") }
    }
}

@Composable
fun FileBrowserScreen(
    initialDir: String,
    onBack: () -> Unit,
    onPathChanged: (String) -> Unit,
    onOpen: (OpenResult) -> Unit
) {
    var currentPath by rememberSaveable { mutableStateOf(initialDir) }
    val files = remember(currentPath) {
        val dir = File(currentPath)
        val all = dir.listFiles()?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() }) ?: emptyList()
        all.map { FileItem(it) }
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("홈") }
            Text(currentPath, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                TextButton(onClick = {
                    File(currentPath).parentFile?.let {
                        currentPath = it.absolutePath
                        onPathChanged(currentPath)
                    }
                }) { Text(".. 상위 폴더") }
            }
            items(files) { item ->
                Card(modifier = Modifier.fillMaxWidth().clickable {
                    val result = resolveOpenType(item.file)
                    if (result.kind == OpenKind.Directory) {
                        currentPath = result.target
                        onPathChanged(currentPath)
                    } else {
                        onOpen(result)
                    }
                }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(if (item.isDirectory) Icons.Default.Folder else Icons.Default.MenuBook, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(item.file.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun TextReaderScreen(filePath: String, onExit: () -> Unit) {
    var rawText by remember(filePath) {
        mutableStateOf(
            runCatching { File(filePath).bufferedReader().use { it.readText() } }
                .getOrElse { "파일을 읽을 수 없습니다: ${it.message}" }
        )
    }

    var fontSize by rememberSaveable { mutableFloatStateOf(18f) }
    var lineSpacing by rememberSaveable { mutableFloatStateOf(1.45f) }
    var query by rememberSaveable { mutableStateOf("") }
    var pageChars by rememberSaveable { mutableIntStateOf(2600) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var matchIndex by rememberSaveable { mutableIntStateOf(0) }

    val pages = remember(rawText, pageChars) { rawText.chunked(pageChars.coerceAtLeast(600)) }
    val matches = remember(rawText, query) {
        if (query.isBlank()) emptyList() else Regex(Regex.escape(query), RegexOption.IGNORE_CASE).findAll(rawText).map { it.range.first }.toList()
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onExit) { Text("닫기") }
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    matchIndex = 0
                },
                singleLine = true,
                modifier = Modifier.weight(1f),
                label = { Text("단어 찾기") }
            )
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                if (matches.isNotEmpty()) {
                    matchIndex = (matchIndex - 1).mod(matches.size)
                    page = (matches[matchIndex] / pageChars).coerceIn(0, pages.lastIndex)
                }
            }) { Text("이전") }
            TextButton(onClick = {
                if (matches.isNotEmpty()) {
                    matchIndex = (matchIndex + 1).mod(matches.size)
                    page = (matches[matchIndex] / pageChars).coerceIn(0, pages.lastIndex)
                }
            }) { Text("다음") }
            Spacer(Modifier.width(8.dp))
            Text("${if (matches.isEmpty()) 0 else matchIndex + 1}/${matches.size}")
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("페이지 ${page + 1}/${pages.size}")
            Slider(
                value = page.toFloat(),
                onValueChange = { page = it.toInt().coerceIn(0, pages.lastIndex.coerceAtLeast(0)) },
                valueRange = 0f..pages.lastIndex.coerceAtLeast(0).toFloat(),
                modifier = Modifier.weight(1f)
            )
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("글자")
            Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 12f..34f, modifier = Modifier.weight(1f))
            Text("${fontSize.toInt()}")
        }
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("공백")
            Slider(value = lineSpacing, onValueChange = { lineSpacing = it }, valueRange = 1f..2.4f, modifier = Modifier.weight(1f))
            Text(String.format("%.2f", lineSpacing))
        }

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                text = pages.getOrNull(page).orEmpty(),
                fontSize = fontSize.sp,
                lineHeight = (fontSize * lineSpacing).sp
            )
        }
    }
}

@Composable
fun ComicReaderScreen(targetPath: String, onExit: () -> Unit) {
    val tempDir = LocalContext.current.cacheDir.resolve("comic_unpacked").apply { mkdirs() }
    val imagePaths = remember(targetPath) {
        val file = File(targetPath)
        if (file.isFile && file.extension.lowercase() in setOf("zip", "cbz")) {
            unzipComicImages(file, tempDir)
        } else {
            val dir = if (file.isDirectory) file else file.parentFile
            dir?.listFiles()
                ?.filter { it.isFile && it.extension.lowercase() in IMAGE_EXTENSIONS }
                ?.sortedBy { it.name }
                ?.map { it.absolutePath }
                ?: emptyList()
        }
    }

    if (imagePaths.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("이미지 페이지를 찾지 못했습니다")
            Button(onClick = onExit) { Text("돌아가기") }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { imagePaths.size })
    var uiVisible by rememberSaveable { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().clickable { uiVisible = !uiVisible }) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val bitmap = remember(imagePaths[page]) { BitmapFactory.decodeFile(imagePaths[page]) }
            bitmap?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (uiVisible) {
            Card(
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onExit) { Text("닫기") }
                    Text("${pagerState.currentPage + 1}/${imagePaths.size}")
                }
            }
        }
    }
}

private fun unzipComicImages(zipFile: File, outputDir: File): List<String> {
    val zipScopedDir = outputDir.resolve(zipFile.nameWithoutExtension).apply {
        if (exists()) deleteRecursively()
        mkdirs()
    }

    ZipFile(zipFile).use { zf ->
        zf.entries().asSequence()
            .filter { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS }
            .forEach { entry ->
                val safeName = entry.name.substringAfterLast('/').ifBlank { "page_${System.nanoTime()}.jpg" }
                val out = zipScopedDir.resolve(safeName)
                zf.getInputStream(entry).use { input -> out.outputStream().buffered().use { input.copyTo(it) } }
            }
    }

    return zipScopedDir.listFiles()
        ?.filter { it.isFile && it.extension.lowercase() in IMAGE_EXTENSIONS }
        ?.sortedBy { it.name }
        ?.map { it.absolutePath }
        ?: emptyList()
}
