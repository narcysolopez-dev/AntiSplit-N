package com.AntiSplitN.vip

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*
import androidx.core.content.FileProvider
import androidx.lifecycle.withResumed
import androidx.lifecycle.ViewModelProvider


private const val mime = "application/vnd.android.package-archive"

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SignatureVerifier.enforce(this)
        val session = ViewModelProvider(this)[Session::class.java]
        setContent {
            val mode = session.options.theme
            val dark = mode == 1 || (mode == 3 && isSystemInDarkTheme())
            val purple = colorResource(R.color.brand_purple)
            val background = Color(0xFF141319)
            val colors = if (dark) {
                darkColorScheme(
                    primary = purple, onPrimary = Color.White, surfaceTint = purple,
                    primaryContainer = Color(0xFF531281), onPrimaryContainer = Color(0xFFF0DBFF),
                    secondary = purple, secondaryContainer = Color(0xFF513663),
                    onSecondaryContainer = Color(0xFFF0DBFF), inversePrimary = purple,
                    background = background, surface = background
                )
            } else {
                lightColorScheme(
                    primary = purple, onPrimary = Color.White, surfaceTint = purple,
                    primaryContainer = Color(0xFFF0DBFF), onPrimaryContainer = Color(0xFF30004F),
                    secondary = purple, secondaryContainer = Color(0xFFF0DBFF),
                    onSecondaryContainer = Color(0xFF30004F), inversePrimary = Color(0xFFDCB6FF),
                    background = Color(0xFFFDFBFF), surface = Color(0xFFFDFBFF),
                    surfaceContainer = Color(0xFFEEEAF5), surfaceContainerLow = Color(0xFFF6F4FC),
                    surfaceContainerHigh = Color(0xFFECE8F3)
                )
            }
            LaunchedEffect(dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(transparent)
                    else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            MaterialTheme(colorScheme = colors) { MainScreen(session) }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun MainScreen(s: Session) {
        val colors = MaterialTheme.colorScheme
        var settings by rememberSaveable { mutableStateOf(false) }
        var picker by rememberSaveable { mutableStateOf<Int?>(null) }
        val updater = s.updater
        LaunchedEffect(Unit) { updater.checkOnLaunch(s.options.updates) }
        fun toast(id: Int) = Toast.makeText(this, id, Toast.LENGTH_SHORT).show()
        val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
            if (uri == null) s.endSave(R.string.save_cancelled) else s.saveTo(uri)
        }
        val storage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (it) s.saveTo(null) else {
                s.endSave(R.string.permission)
                s.error = getString(R.string.permission)
            }
        }
        LaunchedEffect(s.saved) {
            if (s.saved) { toast(R.string.saved); s.saved = false }
        }
        fun save() {
            val file = s.result ?: return
            if (s.options.save == 0) create.launch(file.name)
            else if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED)
                storage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            else s.saveTo(null)
        }
        LaunchedEffect(s.exportReady) { if (s.exportReady) { s.exportReady = false; save() } }
        val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(s::open) }
        Scaffold(containerColor = colors.background, topBar = {
            TopAppBar(title = { Text("AntiSplit N", fontSize = 22.sp) }, actions = {
                IconButton(onClick = { settings = true }) { Icon(Icons.Outlined.Settings,stringResource(R.string.settings)) }
            })
        }) { insets ->
            Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainerLow, shadowElevation = 1.dp) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(stringResource(R.string.intro))
                        Button(colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary), onClick = { open.launch(arrayOf("*/*")) }, enabled = !s.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.pick)) }
                        for (action in listOf(R.string.installed, R.string.extract)) {
                            OutlinedButton(
                                onClick = { picker = action },
                                enabled = !s.busy,
                                border = BorderStroke(1.dp, colors.primary),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text(stringResource(action)) }
                        }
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
        picker?.let { action ->
            InstalledDialog(action, onDismiss = { picker = null }) { app ->
                picker = null
                if (action == R.string.extract) s.extract(app) else s.installed(app)
            }
        }
        if (s.parts.isNotEmpty()) PartsDialog(s)
        s.error?.let { AlertDialog(onDismissRequest = { s.error = null },title = { Text(stringResource(R.string.error)) },
            text = { Text(it) }, confirmButton = { TextButton(colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary), onClick = { s.error = null }) { Text(stringResource(R.string.close)) } }) }
        updater.release?.let { release ->
            UpdateDialog(release.tag, updater.progress, updater::dismiss, updater::download)
        }
        fun openRelease(page: String) {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page))) }
            catch (e: RuntimeException) { s.error = e.localizedMessage }
        }
        fun install(apk: java.io.File, page: String) {
            try {
                val uri = FileProvider.getUriForFile(this, "$packageName.files", apk)
                val installIntent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val installer = listOf("com.google.android.packageinstaller", "com.android.packageinstaller")
                    .firstOrNull { candidate ->
                        val targeted = Intent(installIntent).setPackage(candidate)
                        val activity = packageManager.resolveActivity(targeted, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
                        activity?.packageName == candidate && activity.exported &&
                            (activity.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                    }
                startActivity(installIntent.setPackage(installer))
            } catch (_: RuntimeException) { openRelease(page) }
        }
        var waitingApk by rememberSaveable { mutableStateOf<String?>(null) }
        var waitingPage by rememberSaveable { mutableStateOf<String?>(null) }
        val installPermission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val path = waitingApk
            val page = waitingPage
            waitingApk = null
            waitingPage = null
            if (Build.VERSION.SDK_INT >= 26 && packageManager.canRequestPackageInstalls() && path != null && page != null) {
                install(java.io.File(path), page)
            }
        }
        val destination = updater.destination
        LaunchedEffect(destination) {
            if (destination != null) lifecycle.withResumed {
                updater.destination = null
                val apk = destination.apk
                if (apk == null) openRelease(destination.page)
                else if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
                    waitingApk = apk.path
                    waitingPage = destination.page
                    try {
                        installPermission.launch(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:$packageName")))
                    } catch (_: RuntimeException) {
                        waitingApk = null
                        waitingPage = null
                        openRelease(destination.page)
                    }
                } else install(apk, destination.page)
            }
        }
    }
}
