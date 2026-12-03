package com.crazylei12.pokemonchampionsassistant

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal object StartupUpdates {
    val state = StartupUpdateState()

    fun check(context: Context) {
        state.checkOnce(AppUpdatePreferences.loadChannel(context)) { channel, callback ->
            val version = installedVersion(context).name
            val checker = AppUpdateChecker()
            checker.check(version, channel) { result ->
                try {
                    callback(result)
                } finally {
                    checker.close()
                }
            }
        }
    }
}

@Composable
internal fun StartupUpdateNotice(release: ReleaseInfo?) {
    if (release == null) return
    val context = LocalContext.current
    var showDetails by remember(release) { mutableStateOf(false) }
    var openError by remember(release) { mutableStateOf<String?>(null) }

    Card(
        onClick = { showDetails = true },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("发现新版本 ${release.tagName}", fontWeight = FontWeight.Bold)
            Text("点击查看更新说明", style = MaterialTheme.typography.bodySmall)
        }
    }

    if (showDetails) {
        AlertDialog(
            onDismissRequest = { showDetails = false },
            title = { Text("发现新版本 ${release.tagName}") },
            text = {
                Column(
                    Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(release.title, fontWeight = FontWeight.Bold)
                    Text(release.notes.trim().ifBlank { "此版本暂无更新说明。" })
                    if (release.standardApkUrl == null) {
                        Text("此版本暂无标准版 APK，更新按钮将打开发布页。")
                    }
                    openError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(startupUpdateUrl(release))))
                    }.onSuccess {
                        openError = null
                        showDetails = false
                    }.onFailure {
                        openError = "未能打开浏览器，请检查系统默认应用设置后重试。"
                    }
                }) { Text("立即更新") }
            },
            dismissButton = {
                TextButton(onClick = { showDetails = false }) { Text("稍后") }
            },
        )
    }
}
