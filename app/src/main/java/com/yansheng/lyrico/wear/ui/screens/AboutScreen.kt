package com.yansheng.lyrico.wear.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.OpenOnPhoneDialog
import androidx.wear.compose.material3.OpenOnPhoneDialogDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.openOnPhoneDialogCurvedText
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.yansheng.lyrico.wear.BuildConfig
import com.yansheng.lyrico.wear.ui.theme.LyricoColors
import com.yansheng.lyrico.wear.ui.wearRotaryScroll

private const val REPO_URL = "https://github.com/yansheng1014/Lyrico-WearOS"
private const val UPSTREAM_URL = "https://github.com/Replica0110/Lyrico"

@Composable
fun AboutScreen(
    onOpenDisclaimer: () -> Unit = {}
) {
    val context = LocalContext.current
    val listState = rememberScalingLazyListState()
    var showOpenOnPhone by remember { mutableStateOf(false) }

    fun openExternalUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW)
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setData(Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val remoteHelper = RemoteActivityHelper(context)
        val future = remoteHelper.startRemoteActivity(intent)
        future.addListener(
            {
                val remoteOk = runCatching { future.get(); true }.getOrDefault(false)
                if (remoteOk) {
                    showOpenOnPhone = true
                } else {
                    val localOk = runCatching {
                        context.startActivity(intent)
                        true
                    }.getOrDefault(false)
                    if (!localOk) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Lyrico URL", url))
                        Toast.makeText(context, "未检测到手机或浏览器，已复制链接", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .wearRotaryScroll(listState),
            state = listState,
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 36.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            autoCentering = AutoCenteringParams(itemIndex = 1)
        ) {
            item(key = "header") {
                ListHeader { Text("关于") }
            }

            item(key = "app") {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Lyrico", maxLines = 1) },
                    secondaryLabel = { Text("v${BuildConfig.VERSION_NAME} · Wear OS", maxLines = 1) },
                    onClick = {}
                )
            }

            item(key = "author") {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("作者", maxLines = 1) },
                    secondaryLabel = { Text("yansheng", maxLines = 1, color = LyricoColors.Primary) },
                    onClick = {}
                )
            }

            item(key = "desc") {
                TitleCard(
                    onClick = {},
                    title = { Text("项目", color = LyricoColors.Secondary) }
                ) {
                    Text(
                        text = "Wear OS 本地音乐标签、封面与逐字歌词补齐工具，支持 5 源聚合与离线落盘。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "repo") {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("开源仓库", maxLines = 1) },
                    secondaryLabel = { Text("yansheng1014/Lyrico-WearOS", maxLines = 1) },
                    onClick = { openExternalUrl(REPO_URL) }
                )
            }

            item(key = "credits") {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("致谢", maxLines = 1) },
                    secondaryLabel = { Text("Replica0110/Lyrico · MIT", maxLines = 1) },
                    onClick = { openExternalUrl(UPSTREAM_URL) }
                )
            }

            item(key = "disclaimer") {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("免责与隐私声明", maxLines = 1) },
                    secondaryLabel = { Text("查看使用规范", maxLines = 1) },
                    onClick = onOpenDisclaimer
                )
            }
        }
    }

    val curvedStyle = OpenOnPhoneDialogDefaults.curvedTextStyle
    OpenOnPhoneDialog(
        visible = showOpenOnPhone,
        onDismissRequest = { showOpenOnPhone = false },
        curvedText = { openOnPhoneDialogCurvedText(text = "已在手机上打开", style = curvedStyle) }
    )
}
