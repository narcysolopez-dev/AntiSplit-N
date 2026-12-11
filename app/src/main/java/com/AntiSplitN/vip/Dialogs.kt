package com.AntiSplitN.vip

import android.content.pm.ApplicationInfo
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsDialog(s: Session, close: () -> Unit) {
    val o = s.options
    var sub by rememberSaveable { mutableStateOf("") }
    Dialog(onDismissRequest = close) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.66f).dp).padding(24.dp)) {
                Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f, fill = false).padding(top = 12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Theme", color = MaterialTheme.colorScheme.primary)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.Center) {
                        val themes = listOf(
                            Triple(0, Icons.Filled.LightMode, R.string.light),
                            Triple(1, Icons.Filled.DarkMode, R.string.dark),
                            Triple(3, Icons.Filled.BrightnessAuto, R.string.system)
                        )
                        themes.forEach { (theme, icon, label) ->
                            IconToggleButton(checked = o.theme == theme, onCheckedChange = { s.update(o.copy(theme = theme)) },
                                colors = IconButtonDefaults.iconToggleButtonColors(checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer),
                                modifier = Modifier.background(if (o.theme == theme) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent, CircleShape)) {
                                Icon(icon, stringResource(label))
                            }
                        }
                    }
                    HorizontalDivider()
                    Toggle(R.string.logging,o.logs) { s.update(o.copy(logs = it)) }
                    Toggle(R.string.choose,o.choose) { s.update(o.copy(choose = it)) }
                    Toggle(R.string.automatic,o.auto) { s.update(o.copy(auto = it)) }
                    Toggle(R.string.sign,o.sign) { s.update(o.copy(sign = it)) }
                    Toggle(R.string.force,o.force) { s.update(o.copy(force = it)) }
                    Toggle(R.string.updates,o.updates) { s.update(o.copy(updates = it)) }
                    HorizontalDivider()
                    SelectMenu(stringResource(R.string.save_method),listOf(R.string.ask,R.string.downloads),o.save) { s.update(o.copy(save = it)) }
                    SelectMenu("Select compression level", listOf(R.string.default_level,R.string.none,R.string.normal,R.string.maximum),o.compression) { s.update(o.copy(compression = it)) }
                    OutlinedTextField(o.suffix,{ s.update(o.copy(suffix = it)) },Modifier.fillMaxWidth(),singleLine = true,label = { Text(stringResource(R.string.suffix)) })
                    listOf("Language","About").forEach { title -> OutlinedButton(colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary), onClick = { sub = title }, modifier = Modifier.fillMaxWidth()) { Text(if (title == "Language") stringResource(R.string.language) else title) } }
                }
                TextButton(colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary), onClick = close, modifier = Modifier.align(Alignment.End).padding(top = 12.dp)) { Text(stringResource(R.string.close)) }
            }
        }
    }
    if (sub == "Language") {
        val langs = listOf("" to stringResource(R.string.system), "es" to "Español","en" to "English")
        AlertDialog(onDismissRequest = { sub = "" },title = { Text(stringResource(R.string.language)) },text = {
            Column { langs.forEach { (tag,name) ->
                val select = { sub = ""; AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) }
                Row(Modifier.fillMaxWidth().clickable(onClick = select).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = AppCompatDelegate.getApplicationLocales().toLanguageTags() == tag,onClick = null)
                    Text(name,Modifier.padding(start = 12.dp))
                }
            } }
        },confirmButton = { TextButton(colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary), onClick = { sub = "" }) { Text(stringResource(R.string.close)) } })
    }
    if (sub == "About") AlertDialog(onDismissRequest = { sub = "" },title = { Text("AntiSplit N") },
        text = {
            Column {
                Text(BuildConfig.VERSION_NAME)
                Text("By. Narc Lopez")
            }
        },
        confirmButton = { TextButton(colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary), onClick = { sub = "" }) { Text(stringResource(R.string.close)) } })
}

@Composable
private fun Toggle(label: Int, value: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { change(!value) },verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label),Modifier.weight(1f).padding(end = 8.dp))
        Switch(value,change)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectMenu(label: String, choices: List<Int>, selected: Int, change: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded,{ expanded = it }) {
        OutlinedTextField(stringResource(choices[selected]), {}, Modifier.fillMaxWidth().menuAnchor(), readOnly = true,
            label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
        ExposedDropdownMenu(expanded,{ expanded = false }) {
            choices.forEachIndexed { i, title -> DropdownMenuItem(text = { Text(stringResource(title)) },onClick = { change(i); expanded = false }) }
        }
    }
}

@Composable
fun InstalledDialog(action: Int, onDismiss: () -> Unit, select: (ApplicationInfo) -> Unit) {
    val pm = LocalContext.current.packageManager
    var query by rememberSaveable { mutableStateOf("") }
    var includeSystemApps by rememberSaveable(action) { mutableStateOf(false) }
    val extracting = action == R.string.extract
    val all by produceState<List<Pair<ApplicationInfo,String>>?>(null,pm,action) {
        value = withContext(Dispatchers.IO) {
            val apps = if (extracting) {
                pm.getInstalledPackages(0).mapNotNull { pkg ->
                    pkg.applicationInfo?.takeIf { info ->
                        info.splitSourceDirs.isNullOrEmpty() && pkg.splitNames.isNullOrEmpty() &&
                            !pkg.packageName.contains(".overlay", ignoreCase = true) &&
                            !pkg.packageName.endsWith(".res", ignoreCase = true) &&
                            pm.getLaunchIntentForPackage(pkg.packageName) != null
                    }
                }
            } else {
                pm.getInstalledApplications(0).filter { !it.splitSourceDirs.isNullOrEmpty() }
            }
            apps.map { it to it.loadLabel(pm).toString() }.sortedBy { it.second.lowercase() }
        }
    }
    AlertDialog(onDismissRequest = onDismiss,title = { Text(stringResource(action)) }, text = {
        Column {
            OutlinedTextField(query,{ query = it },singleLine = true,label = { Text(stringResource(R.string.search)) })
            if (extracting) {
                Toggle(R.string.include_system, includeSystemApps) { includeSystemApps = it }
            }
            val rows = all.orEmpty().filter { (app, label) ->
                val visible = !extracting || includeSystemApps ||
                    (app.flags and ApplicationInfo.FLAG_SYSTEM) == 0
                visible && (label.contains(query, true) || app.packageName.contains(query, true))
            }
            if (all == null) LinearProgressIndicator() else if (rows.isEmpty()) Text(stringResource(if (extracting) R.string.empty_extract else R.string.empty))
            LazyColumn(Modifier.heightIn(max = 420.dp)) { items(rows,key = { it.first.packageName }) { (app,name) ->
                Row(Modifier.fillMaxWidth().clickable { select(app) }.padding(vertical = 8.dp),verticalAlignment = Alignment.CenterVertically) {
                    Image(remember(app) { app.loadIcon(pm).toBitmap(64,64).asImageBitmap() }, null, Modifier.size(36.dp))
                    Column(Modifier.padding(start = 10.dp)) { Text(name); val kind = if (app.splitSourceDirs.isNullOrEmpty()) stringResource(R.string.single_apk) else "${app.splitSourceDirs.orEmpty().size} splits"
                        Text("${app.packageName} • $kind", style = MaterialTheme.typography.bodySmall) }
                }
            } }
        }
    },confirmButton = { TextButton(colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary), onClick = onDismiss) { Text(stringResource(R.string.close)) } })
}

@Composable
fun PartsDialog(s: Session) {
    AlertDialog(onDismissRequest = s::cancel,title = { Text(stringResource(R.string.select_parts)) },text = {
        LazyColumn { items(s.parts) { p ->
            val checked = p in s.selected
            val required = p.split == null && s.parts.count { it.split == null } == 1
            val toggle = { s.selected = if (checked) s.selected - p else s.selected + p }
            Row(Modifier.fillMaxWidth().clickable(enabled = !required,onClick = toggle),verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = checked,onCheckedChange = { toggle() },enabled = !required)
                Text(p.label)
            }
        } }
    },confirmButton = { TextButton(colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary), enabled = s.selected.count { it.split == null } == 1,onClick = s::combine) { Text(stringResource(R.string.merge)) } },
        dismissButton = { TextButton(colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary), onClick = s::cancel) { Text(stringResource(R.string.close)) } })
}
