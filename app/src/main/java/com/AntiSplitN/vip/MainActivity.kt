package com.AntiSplitN.vip

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.launch

private const val mime = "application/vnd.android.package-archive"

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = ViewModelProvider(this)[Session::class.java]
        setContent {
            val mode = session.options.theme
            val dark = mode == 1 || mode == 2 || (mode == 3 && isSystemInDarkTheme())
            val colors = if (dark) darkColorScheme(primary = Color(0xffb7c4ff),
                background = if (mode == 2) Color.Black else Color(0xff141319),
                surface = if (mode == 2) Color.Black else Color(0xff141319))
            else lightColorScheme(primary = Color(0xff4657ae), background = Color(0xfffdfbff),
                surface = Color(0xfffdfbff), surfaceContainer = Color(0xffeeeaf5),
                surfaceContainerLow = Color(0xfff6f4fc), surfaceContainerHigh = Color(0xffece8f3))
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MaterialTheme(colorScheme = colors) { MainScreen(session) }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun MainScreen(s: Session) {
        val scope = rememberCoroutineScope()
        val colors = MaterialTheme.colorScheme
        var settings by rememberSaveable { mutableStateOf(false) }
        var apps by rememberSaveable { mutableStateOf(false) }
        var release by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(s.options.updates) { release = if (s.options.updates) s.newerRelease() else null }
        fun toast(id: Int) = Toast.makeText(this, id, Toast.LENGTH_SHORT).show()
        fun export(uri: Uri?) {
            val file = s.result ?: return
            scope.launch { try { s.export(uri,file); toast(R.string.saved) } catch (e: Exception) { s.error = e.message } }
        }
        val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { if (it != null) export(it) }
        val storage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (it) export(null) else s.error = getString(R.string.permission)
        }
        fun save() {
            val file = s.result ?: return
            if (s.options.save == 0) create.launch(file.name)
            else if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED)
                storage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            else export(null)
        }
        LaunchedEffect(s.exportReady) { if (s.exportReady) { s.exportReady = false; save() } }
        val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(s::open) }
        fun install() {
            val file = s.result ?: return
            try {
                val uri = FileProvider.getUriForFile(this,"$packageName.files", file)
                startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            } catch (e: Exception) { s.error = e.message }
        }
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (Build.VERSION.SDK_INT < 26 || packageManager.canRequestPackageInstalls()) install()
        }

        Scaffold(topBar = {
            TopAppBar(title = { Text("AntiSplit N", fontSize = 22.sp) }, actions = {
                IconButton(onClick = { settings = true }) { Icon(Icons.Outlined.Settings,stringResource(R.string.settings)) }
            })
        }, bottomBar = {
            Row(Modifier.fillMaxWidth().background(colors.surfaceContainer).navigationBarsPadding().height(64.dp).padding(end = 8.dp),
                horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                IconButton(enabled = s.options.logs && s.lines.isNotEmpty(), onClick = {
                    getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("AntiSplit N",s.lines.joinToString("\n")))
                    toast(R.string.copied)
                }) { Icon(Icons.Outlined.ContentCopy,stringResource(R.string.copy)) }
                IconButton(enabled = s.result != null && !s.busy, onClick = {
                    if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls())
                        permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                    else install()
                }) { Icon(Icons.Outlined.FileDownload,stringResource(R.string.install)) }
                IconButton(enabled = s.result != null && !s.busy, onClick = { save() }) { Icon(Icons.Outlined.Save,stringResource(R.string.save)) }
            }
        }) { insets ->
            Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainerLow, shadowElevation = 1.dp) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(stringResource(R.string.intro))
                        Button(onClick = { open.launch(arrayOf("*/*")) }, enabled = !s.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.pick)) }
                        OutlinedButton(onClick = { apps = true }, enabled = !s.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.installed)) }
                    }
                }
                if (s.busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                if (s.options.logs) {
                    val scroll = rememberScrollState()
                    LaunchedEffect(s.lines.size) { scroll.scrollTo(scroll.maxValue) }
                    Box(Modifier.fillMaxWidth().height(116.dp).border(1.dp,colors.outlineVariant, RoundedCornerShape(16.dp)).padding(16.dp)) {
                        Text(s.lines.joinToString("\n"), Modifier.verticalScroll(scroll), fontSize = 13.sp, lineHeight = 16.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
        if (settings) SettingsDialog(s) { settings = false }
        if (apps) InstalledDialog(onDismiss = { apps = false }) { apps = false; s.installed(it) }
        if (s.parts.isNotEmpty()) PartsDialog(s)
        s.error?.let { AlertDialog(onDismissRequest = { s.error = null },title = { Text(stringResource(R.string.error)) },
            text = { Text(it) }, confirmButton = { TextButton(onClick = { s.error = null }) { Text(stringResource(R.string.close)) } }) }
        release?.let { tag -> AlertDialog(onDismissRequest = { release = null }, title = { Text(stringResource(R.string.update)) },text = { Text(tag) },
            confirmButton = { TextButton(onClick = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$repository/releases/latest"))); release = null }) { Text(stringResource(R.string.open_release)) } }) }
    }
}
