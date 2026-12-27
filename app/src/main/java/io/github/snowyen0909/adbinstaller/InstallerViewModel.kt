package io.github.snowyen0909.adbinstaller

import android.app.Application
import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.IBinder
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import rikka.shizuku.Shizuku
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

class InstallerViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(UiState())
    val state = _state.asStateFlow()

    private val worker = Executors.newSingleThreadExecutor()
    private val files = ConcurrentHashMap<Long, PackageFile>()
    private val nextId = AtomicLong()
    @Volatile private var service: IInstallService? = null
    private var binding = false

    private val serviceArgs =
        Shizuku.UserServiceArgs(ComponentName(BuildConfig.APPLICATION_ID, InstallService::class.java.name))
            .daemon(false).processNameSuffix("installer")
            .debuggable(BuildConfig.DEBUG).version(BuildConfig.VERSION_CODE)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder?) {
            binding = false
            service = binder?.takeIf { it.pingBinder() }?.let(IInstallService.Stub::asInterface)
            refresh()
        }
        override fun onServiceDisconnected(name: ComponentName) = disconnected()
    }
    private val onBinder = Shizuku.OnBinderReceivedListener { refresh() }
    private val onDead = Shizuku.OnBinderDeadListener { disconnected() }
    private val onPermission = Shizuku.OnRequestPermissionResultListener { _, _ -> refresh() }

    init {
        // 清掉上次沒刪乾淨的暫存檔
        app.cacheDir.listFiles { f -> f.name.endsWith(".apk") }?.forEach { it.delete() }
        Shizuku.addBinderReceivedListenerSticky(onBinder)
        Shizuku.addBinderDeadListener(onDead)
        Shizuku.addRequestPermissionResultListener(onPermission)
        refresh()
    }

    override fun onCleared() {
        Shizuku.removeBinderReceivedListener(onBinder)
        Shizuku.removeBinderDeadListener(onDead)
        Shizuku.removeRequestPermissionResultListener(onPermission)
        worker.execute {
            files.values.forEach { it.delete() }
            if (service != null) runCatching { Shizuku.unbindUserService(serviceArgs, connection, true) }
        }
        worker.shutdown()
    }

    private fun disconnected() {
        binding = false
        service = null
        refresh()
    }

    fun refresh() {
        val now = when {
            !Shizuku.pingBinder() ->
                if (app.packageManager.getLaunchIntentForPackage(SHIZUKU) == null) Connection.NotInstalled
                else Connection.NotRunning
            Shizuku.isPreV11() -> Connection.Outdated
            runCatching { Shizuku.checkSelfPermission() }.getOrNull() != PackageManager.PERMISSION_GRANTED ->
                Connection.NeedsPermission
            service == null -> Connection.Connecting
            else -> Connection.Ready
        }
        _state.update { it.copy(connection = now, connectionError = null) }
        if (now == Connection.Connecting && !binding) {
            binding = true
            runCatching { Shizuku.bindUserService(serviceArgs, connection) }.onFailure {
                binding = false
                fail("連線失敗：${it.message}")
            }
        }
        if (now == Connection.Ready) {
            val identity = if (runCatching { Shizuku.getUid() }.getOrNull() == 0) "root" else "adb"
            _state.update { it.copy(identity = identity) }
        }
    }

    fun requestPermission() {
        if (Shizuku.shouldShowRequestPermissionRationale()) {
            fail("你先前拒絕了授權，請到 Shizuku 的「已授權應用程式」裡開啟")
        } else Shizuku.requestPermission(1)
    }

    private fun fail(message: String) = _state.update { it.copy(connectionError = message) }

    fun add(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _state.update { it.copy(reading = it.reading + uris.size) }
        uris.forEach { uri ->
            worker.execute {
                val id = nextId.incrementAndGet()
                val item = try {
                    val p = PackageFile.load(app, uri)
                    files[id] = p
                    Item(id, p.label, p.packageName, p.versionName, p.installedVersion, p.isDowngrade,
                        p.size, p.splitCount, p.hasObb, p.icon?.let(::render)?.asImageBitmap())
                } catch (e: Exception) {
                    Item(id, uri.lastPathSegment?.substringAfterLast('/') ?: "未知檔案",
                        status = Status.Failed("無法讀取這個檔案", e.message, canRetry = false))
                }
                _state.update { it.copy(reading = it.reading - 1, items = it.items + item) }
            }
        }
    }

    /** 只有使用者按下安裝鈕才會呼叫；其他 App 傳來的檔案只會先排進清單。 */
    fun install() {
        if (service == null || _state.value.installing) return
        val ids = _state.value.items.filter { it.status == Status.Waiting }.map { it.id }
        if (ids.isEmpty()) return
        _state.update { it.copy(installing = true) }
        worker.execute {
            ids.forEach(::installOne)
            _state.update { it.copy(installing = false) }
        }
    }

    private fun installOne(id: Long) {
        val file = files[id] ?: return
        setStatus(id, Status.Installing(0f))
        val options = _state.value
        val result = try {
            val target = service ?: throw Installer.InstallFailed("Shizuku 已中斷")
            var shown = 0
            Installer.install(target, file, options.allowDowngrade, options.allowTest) { p ->
                val percent = (p * 100).toInt()
                if (percent != shown) { shown = percent; setStatus(id, Status.Installing(p)) }
            }
            files.remove(id)?.delete()
            Status.Done
        } catch (e: Exception) {
            val raw = e.message ?: e.javaClass.simpleName
            val hint = Installer.explain(raw)
            Status.Failed(hint ?: "安裝失敗", raw)
        }
        setStatus(id, result)
    }

    private fun setStatus(id: Long, status: Status) = _state.update { s ->
        s.copy(items = s.items.map { if (it.id == id) it.copy(status = status) else it })
    }

    fun retry(id: Long) = setStatus(id, Status.Waiting)

    fun remove(id: Long) {
        if (_state.value.installing) return
        files.remove(id)?.delete()
        _state.update { s -> s.copy(items = s.items.filter { it.id != id }) }
    }

    fun clearFinished() = _state.value.items.filter { it.status is Status.Done || it.status is Status.Failed }
        .forEach { remove(it.id) }

    fun setDowngrade(value: Boolean) = _state.update { it.copy(allowDowngrade = value) }
    fun setTest(value: Boolean) = _state.update { it.copy(allowTest = value) }

    private fun render(icon: Drawable): Bitmap {
        val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, ICON_PX, ICON_PX)
        icon.draw(Canvas(bitmap))
        return bitmap
    }

    companion object {
        const val SHIZUKU = "moe.shizuku.privileged.api"
        private const val ICON_PX = 144
    }
}
