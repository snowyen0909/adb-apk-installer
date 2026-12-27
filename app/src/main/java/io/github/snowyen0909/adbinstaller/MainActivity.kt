package io.github.snowyen0909.adbinstaller

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity(), Actions {
    private val model: InstallerViewModel by viewModels()
    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { model.add(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 有其他視窗蓋住時忽略點擊，避免被騙按下安裝
        window.decorView.filterTouchesWhenObscured = true
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            AppTheme { InstallerScreen(state, this) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        model.refresh()
    }

    @Suppress("DEPRECATION")
    private fun handleIntent(intent: Intent) = model.add(when (intent.action) {
        Intent.ACTION_VIEW -> listOfNotNull(intent.data)
        Intent.ACTION_SEND -> listOfNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        Intent.ACTION_SEND_MULTIPLE ->
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty().filterNotNull()
        else -> emptyList()
    })

    private fun launch(intent: Intent?) {
        runCatching { startActivity(intent!!) }
            .onFailure { Toast.makeText(this, "無法開啟", Toast.LENGTH_SHORT).show() }
    }

    override fun connect() = when (model.state.value.connection) {
        Connection.NotInstalled, Connection.Outdated ->
            launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/")))
        Connection.NotRunning -> open(InstallerViewModel.SHIZUKU)
        Connection.NeedsPermission -> model.requestPermission()
        else -> model.refresh()
    }

    // 很多檔案管理員不認得 .apks／.xapk 的類型，所以不限制 MIME
    override fun pick() {
        runCatching { picker.launch(arrayOf("*/*")) }
            .onFailure { Toast.makeText(this, "找不到檔案選擇器", Toast.LENGTH_SHORT).show() }
    }
    override fun open(packageName: String) = launch(packageManager.getLaunchIntentForPackage(packageName))
    override fun install() = model.install()
    override fun remove(id: Long) = model.remove(id)
    override fun retry(id: Long) = model.retry(id)
    override fun clearFinished() = model.clearFinished()
    override fun setDowngrade(value: Boolean) = model.setDowngrade(value)
    override fun setTest(value: Boolean) = model.setTest(value)
}
