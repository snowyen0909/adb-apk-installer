package io.github.snowyen0909.adbinstaller

import android.content.Context
import android.content.pm.PackageInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

/** 已複製到快取並檢查過的安裝檔（單一 APK 或 split 套件包）。 */
class PackageFile private constructor(
    val displayName: String,
    private val file: File,
    private val splits: List<String>?, // null 代表單一 APK
    val hasObb: Boolean,
) {
    class Part(val name: String, val size: Long, val open: () -> InputStream)

    var label = displayName; private set
    var packageName: String? = null; private set
    var versionName: String? = null; private set
    var installedVersion: String? = null; private set
    var isDowngrade = false; private set
    var icon: Drawable? = null; private set
    val size: Long get() = file.length()
    val splitCount: Int get() = splits?.size ?: 1

    fun <T> withParts(block: (List<Part>) -> T): T {
        val names = splits ?: return block(listOf(Part("0.apk", file.length()) { file.inputStream() }))
        return ZipFile(file).use { zip ->
            block(names.mapIndexed { i, n ->
                val entry = zip.getEntry(n)
                Part("$i.apk", entry.size) { zip.getInputStream(entry) }
            })
        }
    }

    fun delete() { file.delete() }

    private fun readInfo(context: Context) {
        val pm = context.packageManager
        fun inspect(apk: File) {
            val info = pm.getPackageArchiveInfo(apk.path, 0) ?: return
            val app = info.applicationInfo ?: return
            app.sourceDir = apk.path
            app.publicSourceDir = apk.path
            packageName = info.packageName
            versionName = info.versionName
            label = app.loadLabel(pm).toString()
            icon = runCatching { app.loadIcon(pm) }.getOrNull()
            val current = runCatching { pm.getPackageInfo(info.packageName, 0) }.getOrNull()
            installedVersion = current?.let { it.versionName ?: "?" }
            isDowngrade = current != null && code(info) < code(current)
        }
        if (splits == null) return inspect(file)
        // 主 APK 是唯一能單獨解析的，逐一嘗試非 config 的檔案
        val tmp = File.createTempFile("base", ".apk", context.cacheDir)
        try {
            ZipFile(file).use { zip ->
                for (n in splits.filter { "config." !in it.substringAfterLast('/') }) {
                    zip.getInputStream(zip.getEntry(n)).use { i -> tmp.outputStream().use { i.copyTo(it) } }
                    inspect(tmp)
                    if (packageName != null) break
                }
            }
        } finally { tmp.delete() }
    }

    @Suppress("DEPRECATION")
    private fun code(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

    companion object {
        fun load(context: Context, uri: Uri): PackageFile {
            require(uri.scheme == "content") { "不支援的檔案來源" }
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "package.apk"
            val file = File.createTempFile("pkg", ".apk", context.cacheDir)
            try {
                val input = context.contentResolver.openInputStream(uri) ?: error("無法讀取檔案")
                input.use { i -> file.outputStream().use { i.copyTo(it, 1 shl 16) } }
                val entries = ZipFile(file).use { z -> z.entries().asSequence().map { it.name }.toList() }
                val splits = if ("AndroidManifest.xml" in entries) null else SplitSelector.select(
                    entries, Build.SUPPORTED_ABIS.toList(), context.resources.displayMetrics.densityDpi,
                )
                return PackageFile(name, file, splits, entries.any { it.endsWith(".obb", true) })
                    .apply { readInfo(context) }
            } catch (e: Exception) {
                file.delete()
                throw e
            }
        }
    }
}
