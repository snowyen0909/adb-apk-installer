package io.github.snowyen0909.adbinstaller

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.ProgressBar
import android.widget.TextView
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var status: TextView
    private lateinit var setup: Button
    private lateinit var pick: Button
    private lateinit var downgrade: CheckBox
    private lateinit var test: CheckBox
    private lateinit var progress: ProgressBar
    private lateinit var log: TextView

    private var service: IInstallService? = null
    private var busy = false
    private var pending: List<Uri> = emptyList() // Shizuku 就緒前先記住要安裝的檔案

    private val serviceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(BuildConfig.APPLICATION_ID, InstallService::class.java.name))
            .daemon(false).processNameSuffix("installer")
            .debuggable(BuildConfig.DEBUG).version(BuildConfig.VERSION_CODE)
    }
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) service = IInstallService.Stub.asInterface(binder)
            refresh()
        }
        override fun onServiceDisconnected(name: ComponentName) { service = null; refresh() }
    }
    private val onBinder = Shizuku.OnBinderReceivedListener { refresh() }
    private val onDead = Shizuku.OnBinderDeadListener { service = null; refresh() }
    private val onPermission = Shizuku.OnRequestPermissionResultListener { _, _ -> refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        status = findViewById(R.id.status)
        setup = findViewById(R.id.setup)
        pick = findViewById(R.id.pick)
        downgrade = findViewById(R.id.downgrade)
        test = findViewById(R.id.test)
        progress = findViewById(R.id.progress)
        log = findViewById(R.id.log)
        pick.setOnClickListener { openPicker() }

        Shizuku.addBinderReceivedListenerSticky(onBinder)
        Shizuku.addBinderDeadListener(onDead)
        Shizuku.addRequestPermissionResultListener(onPermission)
        if (savedInstanceState == null) handleIntent(intent)
        refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(onBinder)
        Shizuku.removeBinderDeadListener(onDead)
        Shizuku.removeRequestPermissionResultListener(onPermission)
        // 只中斷連線；daemon(false) 會讓服務隨 App 結束
        if (service != null) runCatching { Shizuku.unbindUserService(serviceArgs, connection, false) }
        worker.shutdown()
        super.onDestroy()
    }

    private fun refresh(): Unit = runOnUiThread {
        if (isDestroyed) return@runOnUiThread
        val running = Shizuku.pingBinder()
        val granted = running && !Shizuku.isPreV11() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        setup.visibility = View.VISIBLE
        when {
            !running -> {
                val launch = packageManager.getLaunchIntentForPackage(SHIZUKU)
                status.setText(if (launch == null) R.string.need_shizuku else R.string.start_shizuku)
                setup.setText(if (launch == null) R.string.get_shizuku else R.string.open_shizuku)
                setup.setOnClickListener {
                    val intent = launch ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/"))
                    runCatching { startActivity(intent) }.onFailure { append("無法開啟：${it.message}") }
                }
            }
            Shizuku.isPreV11() -> { status.setText(R.string.old_shizuku); setup.visibility = View.GONE }
            !granted -> {
                status.setText(R.string.need_permission)
                setup.setText(R.string.grant)
                setup.setOnClickListener {
                    if (Shizuku.shouldShowRequestPermissionRationale()) {
                        append("你先前拒絕了授權，請到 Shizuku 的「已授權應用程式」裡開啟")
                    } else Shizuku.requestPermission(1)
                }
            }
            service == null -> {
                status.setText(R.string.connecting)
                setup.visibility = View.GONE
                runCatching { Shizuku.bindUserService(serviceArgs, connection) }
                    .onFailure { append("連線失敗：${it.message}") }
            }
            else -> {
                val identity = if (Shizuku.getUid() == 0) "root" else "adb"
                status.text = getString(R.string.ready, identity)
                setup.visibility = View.GONE
            }
        }
        pick.isEnabled = service != null && !busy
        progress.visibility = if (busy) View.VISIBLE else View.GONE
        if (service != null && !busy && pending.isNotEmpty()) {
            val uris = pending
            pending = emptyList()
            prepare(uris)
        }
    }

    private fun openPicker() {
        // 很多檔案管理員不認得 .apks／.xapk 的類型，所以不限制 MIME
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        runCatching { startActivityForResult(intent, PICK) }.onFailure { append("找不到檔案選擇器") }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != PICK || resultCode != RESULT_OK || data == null) return
        val clip = data.clipData
        enqueue(if (clip != null) (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
                else listOfNotNull(data.data))
    }

    @Suppress("DEPRECATION")
    private fun handleIntent(intent: Intent) {
        enqueue(when (intent.action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            Intent.ACTION_SEND -> listOfNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
            Intent.ACTION_SEND_MULTIPLE ->
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty().filterNotNull()
            else -> emptyList()
        })
    }

    private fun enqueue(uris: List<Uri>) {
        if (uris.isEmpty()) return
        pending = pending + uris
        refresh()
    }

    private fun prepare(uris: List<Uri>) {
        busy = true
        refresh()
        worker.execute {
            val packages = uris.mapNotNull { uri ->
                try { PackageFile.load(this, uri) }
                catch (e: Exception) { append("✗ 無法讀取：${e.message}"); null }
            }
            runOnUiThread { if (isDestroyed) packages.forEach { it.delete() } else confirm(packages) }
        }
    }

    /** 任何來源（包含其他 App 傳來的檔案）都必須經過使用者確認。 */
    private fun confirm(packages: List<PackageFile>) {
        if (packages.isEmpty()) { finishBatch(packages); return }
        val message = packages.joinToString("\n\n") { p ->
            buildString {
                append(p.label).append(' ').append(p.versionName ?: "")
                append('\n').append(p.packageName ?: "無法辨識套件，請確認檔案來源")
                p.installedVersion?.let { append("\n更新：目前版本 ").append(it) }
                if (p.hasObb) append("\n注意：內含 OBB 資料，不會自動複製")
            }
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.confirm_title, packages.size))
            .setMessage(message)
            .setPositiveButton(R.string.install) { _, _ -> run(packages) }
            .setNegativeButton(android.R.string.cancel) { _, _ -> finishBatch(packages) }
            .setOnCancelListener { finishBatch(packages) }
            .show()
        // 有其他視窗蓋住時忽略點擊，避免被騙按下安裝
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).filterTouchesWhenObscured = true
    }

    private fun run(packages: List<PackageFile>) {
        val target = service
        if (target == null) { append("Shizuku 已中斷，請重試"); finishBatch(packages); return }
        val allowDowngrade = downgrade.isChecked
        val allowTest = test.isChecked
        worker.execute {
            for (p in packages) {
                append("… 正在安裝 ${p.label}")
                try {
                    Installer.install(target, p, allowDowngrade, allowTest)
                    append("✓ ${p.label} 安裝完成")
                } catch (e: Exception) {
                    append("✗ ${p.label}\n${Installer.explain(e.message ?: e.toString())}")
                }
            }
            runOnUiThread { finishBatch(packages) }
        }
    }

    private fun finishBatch(packages: List<PackageFile>) {
        packages.forEach { it.delete() }
        busy = false
        refresh()
    }

    private fun append(line: String) = runOnUiThread { log.append("$line\n\n") }

    private companion object {
        const val PICK = 1
        const val SHIZUKU = "moe.shizuku.privileged.api"
    }
}
