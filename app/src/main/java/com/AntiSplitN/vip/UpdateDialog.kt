package com.AntiSplitN.vip

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
fun UpdateDialog(tag: String, progress: Int?, dismiss: () -> Unit, download: () -> Unit) {
    val purple = Color(0xFF971FFD)
    Dialog(onDismissRequest = dismiss) {
        Surface(
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF201D26),
            border = BorderStroke(1.dp, Color(0xFF45404B))
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.size(76.dp).background(Color(0xFF2A2631), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Download, null, Modifier.size(40.dp), tint = purple)
                }
                Spacer(Modifier.height(18.dp))
                Text(stringResource(R.string.new_version, tag), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.new_features), color = Color(0xFFB9B5C0), textAlign = TextAlign.Center)
                Spacer(Modifier.height(28.dp))
                if (progress != null) {
                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth(), color = purple)
                    Text("$progress%", color = Color.White)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = dismiss, modifier = Modifier.weight(1f), shape = CircleShape,
                            border = BorderStroke(1.dp, Color(0xFF918B99)), contentPadding = PaddingValues(8.dp)) {
                            Text(stringResource(R.string.later), color = Color(0xFFDBD6DF))
                        }
                        Button(onClick = download, modifier = Modifier.weight(1f), shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = purple), contentPadding = PaddingValues(8.dp)) {
                            Text(stringResource(R.string.update_now), color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
