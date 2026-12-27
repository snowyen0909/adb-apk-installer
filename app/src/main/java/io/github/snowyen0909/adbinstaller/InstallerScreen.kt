package io.github.snowyen0909.adbinstaller

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val Gutter = 20.dp
private val Round = RoundedCornerShape(20.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstallerScreen(state: UiState, actions: Actions) {
    var showOptions by rememberSaveable { mutableStateOf(false) }
    val hasItems = state.items.isNotEmpty() || state.reading > 0

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ADB 安裝器", Modifier.padding(start = 4.dp), fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = { showOptions = true }) {
                        Icon(painterResource(R.drawable.ic_tune), contentDescription = "安裝選項")
                    }
                    Spacer(Modifier.width(8.dp))
                },
            )
        },
        bottomBar = { if (hasItems) InstallBar(state, actions) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = Gutter, end = Gutter, top = 4.dp, bottom = 24.dp),
        ) {
            item(key = "connection") { ConnectionPanel(state, actions) }
            if (!hasItems) {
                item(key = "empty") { PickArea(actions) }
            } else {
                item(key = "header") { ListHeader(state, actions) }
                items(state.items, key = { it.id }) { ItemRow(it, state, actions) }
                if (state.reading > 0) item(key = "reading") { ReadingRow(state.reading) }
            }
        }
    }
    if (showOptions) {
        ModalBottomSheet(onDismissRequest = { showOptions = false }) { OptionsContent(state, actions) }
    }
}

@Composable
private fun ConnectionPanel(state: UiState, actions: Actions) {
    if (state.connection == Connection.Ready) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
            Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
            Spacer(Modifier.width(10.dp))
            Text("已連線，使用 ${state.identity} 權限", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val current = when (state.connection) {
        Connection.NotInstalled, Connection.Outdated -> 0
        Connection.NotRunning -> 1
        else -> 2
    }
    Surface(shape = Round, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Gutter).animateContentSize()) {
            Text("先連上 adb 權限", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(16.dp))
            Step(1, "安裝 Shizuku", current,
                if (state.connection == Connection.Outdated) "目前的版本太舊，請更新" else "免費工具，負責提供 adb 權限",
                if (state.connection == Connection.Outdated) "更新 Shizuku" else "取得 Shizuku", null, actions)
            Step(2, "啟動 Shizuku", current, "在 Shizuku 裡選「透過無線偵錯啟動」。手機重新開機後要再做一次。",
                "開啟 Shizuku", null, actions)
            Step(3, "授權給 ADB 安裝器", current,
                if (state.connection == Connection.Connecting) "正在連線…" else "允許後就能開始安裝",
                if (state.connection == Connection.Connecting) "重新連線" else "授權", state.connectionError, actions)
        }
    }
}

@Composable
private fun Step(number: Int, title: String, current: Int, body: String, button: String, error: String?, actions: Actions) {
    val done = number - 1 < current
    val active = number - 1 == current
    val colors = MaterialTheme.colorScheme
    Row(Modifier.padding(vertical = 6.dp)) {
        Box(
            Modifier.size(28.dp).background(
                if (active) colors.primary else if (done) colors.primaryContainer else colors.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(painterResource(R.drawable.ic_check), "已完成", Modifier.size(16.dp), colors.onPrimaryContainer)
            else Text("$number", style = MaterialTheme.typography.labelLarge,
                color = if (active) colors.onPrimary else colors.onSurfaceVariant)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).padding(top = 3.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                color = if (active) colors.onSurface else colors.onSurfaceVariant)
            if (active) {
                Spacer(Modifier.height(2.dp))
                Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error, style = MaterialTheme.typography.bodyMedium, color = colors.error)
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = actions::connect, modifier = Modifier.heightIn(min = 48.dp)) { Text(button) }
            }
        }
    }
}

@Composable
private fun PickArea(actions: Actions) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.padding(top = 16.dp).fillMaxWidth().clip(Round)
            .background(colors.primaryContainer)
            .clickable(role = Role.Button, onClick = actions::pick)
            .padding(horizontal = 24.dp, vertical = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(R.drawable.ic_add_file), null, Modifier.size(44.dp), colors.onPrimaryContainer)
        Spacer(Modifier.height(16.dp))
        Text("選擇安裝檔", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
            color = colors.onPrimaryContainer)
        Spacer(Modifier.height(6.dp))
        Text("APK、APKS、XAPK、APKM，可一次選多個", style = MaterialTheme.typography.bodyMedium,
            color = colors.onPrimaryContainer, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ListHeader(state: UiState, actions: Actions) {
    val finished = state.items.any { it.status is Status.Done || it.status is Status.Failed }
    Row(Modifier.padding(top = 12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("安裝清單", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (finished && !state.installing) TextButton(onClick = actions::clearFinished) { Text("清除已結束") }
        TextButton(onClick = actions::pick) { Text("加入檔案") }
    }
}

@Composable
private fun ItemRow(item: Item, state: UiState, actions: Actions) {
    val colors = MaterialTheme.colorScheme
    val small = MaterialTheme.typography.bodySmall
    val status = item.status
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(item)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(item.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (status !is Status.Failed || status.canRetry) {
                    Text(versionLine(item), style = small, color = colors.onSurfaceVariant)
                    Text(item.packageName ?: "無法辨識套件，請確認來源", style = small,
                        fontFamily = if (item.packageName != null) FontFamily.Monospace else null,
                        color = if (item.packageName != null) colors.onSurfaceVariant else colors.error,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.width(8.dp))
            when (status) {
                is Status.Installing -> Text("${(status.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge, color = colors.primary)
                Status.Done -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_check), "安裝完成", Modifier.size(20.dp), colors.primary)
                    item.packageName?.let { TextButton(onClick = { actions.open(it) }) { Text("開啟") } }
                }
                else -> if (!state.installing) IconButton(onClick = { actions.remove(item.id) }) {
                    Icon(painterResource(R.drawable.ic_close), "移除 ${item.label}", Modifier.size(20.dp), colors.onSurfaceVariant)
                }
            }
        }
        if (status is Status.Installing) {
            Spacer(Modifier.height(10.dp))
            // 傳完檔案後系統還要驗證與最佳化，這段沒有進度可回報
            if (status.progress < 1f) LinearProgressIndicator({ status.progress }, Modifier.fillMaxWidth(), trackColor = colors.surfaceVariant)
            else LinearProgressIndicator(Modifier.fillMaxWidth(), trackColor = colors.surfaceVariant)
        }
        if (status == Status.Waiting) {
            if (item.isDowngrade && !state.allowDowngrade) Note("比已安裝的版本舊，需在安裝選項開啟「允許降版」")
            if (item.hasObb) Note("內含 OBB 資料，需要自行複製")
        }
        if (status is Status.Failed) FailurePanel(item, status, state, actions)
    }
    HorizontalDivider(color = colors.outlineVariant)
}

@Composable
private fun AppIcon(item: Item) {
    val shape = RoundedCornerShape(12.dp)
    if (item.icon != null) Image(item.icon, null, Modifier.size(48.dp).clip(shape))
    else Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.surfaceVariant, shape), Alignment.Center) {
        Icon(painterResource(R.drawable.ic_add_file), null, Modifier.size(24.dp), MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Note(text: String) = Text(text, Modifier.padding(start = 62.dp, top = 6.dp),
    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)

@Composable
private fun FailurePanel(item: Item, status: Status.Failed, state: UiState, actions: Actions) {
    var expanded by rememberSaveable(item.id) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 10.dp).fillMaxWidth().background(colors.errorContainer, RoundedCornerShape(12.dp))
        .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 4.dp)) {
        Text(status.reason, Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium, color = colors.onErrorContainer)
        if (expanded && status.detail != null) {
            Spacer(Modifier.height(6.dp))
            Text(status.detail, Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace, color = colors.onErrorContainer)
        }
        Row(Modifier.align(Alignment.End)) {
            val tint = ButtonDefaults.textButtonColors(contentColor = colors.onErrorContainer)
            if (status.detail != null) TextButton({ expanded = !expanded }, colors = tint) {
                Text(if (expanded) "收起" else "詳細訊息")
            }
            if (status.canRetry && !state.installing) TextButton({ actions.retry(item.id) }, colors = tint) { Text("重試") }
        }
    }
}

@Composable
private fun ReadingRow(count: Int) = Row(Modifier.padding(vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
    Spacer(Modifier.width(14.dp))
    Text("正在讀取 $count 個檔案…", color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun InstallBar(state: UiState, actions: Actions) {
    val label = when {
        state.installing -> "安裝中…"
        state.connection != Connection.Ready -> "先完成上方的連線步驟"
        state.waiting == 0 -> "沒有等待安裝的檔案"
        else -> "安裝 ${state.waiting} 個 App"
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Button(
            onClick = actions::install,
            enabled = !state.installing && state.connection == Connection.Ready && state.waiting > 0,
            colors = ButtonDefaults.buttonColors(disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            modifier = Modifier.navigationBarsPadding().padding(horizontal = Gutter, vertical = 12.dp)
                .fillMaxWidth().heightIn(min = 56.dp),
        ) { Text(label, style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
fun OptionsContent(state: UiState, actions: Actions) {
    Column(Modifier.padding(bottom = 24.dp)) {
        Text("安裝選項", Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Option("允許降版", "安裝比目前更舊的版本。系統通常只允許可偵錯的 App。", state.allowDowngrade, actions::setDowngrade)
        Option("允許測試版", "安裝標示為 testOnly 的開發用 APK。", state.allowTest, actions::setTest)
    }
}

@Composable
private fun Option(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange)
        .padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked, null)
    }
}

private fun versionLine(item: Item): String {
    val version = item.version ?: "?"
    val change = if (item.installedVersion != null && item.status != Status.Done) "${item.installedVersion} → $version" else version
    val size = "%.1f MB".format(item.size / 1048576f)
    return listOfNotNull(change, size, "${item.splitCount} 個分割檔".takeIf { item.splitCount > 1 }).joinToString("　")
}
