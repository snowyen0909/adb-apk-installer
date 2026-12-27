package io.github.snowyen0909.adbinstaller

import android.os.ParcelFileDescriptor
import java.io.IOException
import kotlin.concurrent.thread

object Installer {
    class InstallFailed(message: String) : Exception(message)

    fun install(service: IInstallService, pkg: PackageFile, downgrade: Boolean, test: Boolean, onProgress: (Float) -> Unit) =
        pkg.withParts { parts ->
            val total = parts.sumOf { it.size }.coerceAtLeast(1)
            var sent = 0L
            val created = service.createSession(total, downgrade, test)
            val id = parseSessionId(created) ?: throw InstallFailed(created)
            var done = false
            try {
                parts.forEach { check(write(service, id, it) { n -> sent += n; onProgress(sent.toFloat() / total) }) }
                check(service.commit(id))
                done = true
            } finally {
                if (!done) runCatching { service.abandon(id) }
            }
        }

    private fun write(service: IInstallService, id: Int, part: PackageFile.Part, onBytes: (Int) -> Unit): String {
        val (read, write) = ParcelFileDescriptor.createPipe()
        var readError: Exception? = null
        val feeder = thread(name = "apk-feeder") {
            try {
                val input = part.open()
                ParcelFileDescriptor.AutoCloseOutputStream(write).use { out ->
                    input.use { source ->
                        val buffer = ByteArray(1 shl 16)
                        while (true) {
                            val n = try { source.read(buffer) } catch (e: IOException) { readError = e; break }
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            onBytes(n)
                        }
                    }
                }
            } catch (_: IOException) {
                // 對方提早關閉管線；以 pm 回傳的訊息為準
            } finally {
                runCatching { write.close() }
            }
        }
        val result = try {
            service.writeSplit(id, part.name, part.size, read)
        } finally {
            read.close() // 確保 feeder 不會卡住
            feeder.join()
        }
        readError?.let { throw InstallFailed("檔案損毀：${it.message}") }
        return result
    }

    private fun check(output: String) {
        if (!isSuccess(output)) throw InstallFailed(output)
    }

    fun isSuccess(output: String) = output.lineSequence().any { it.trim().startsWith("Success") }

    fun parseSessionId(output: String): Int? =
        if (isSuccess(output)) Regex("""\[(\d+)]""").find(output)?.groupValues?.get(1)?.toIntOrNull() else null

    /** 把常見錯誤碼翻成看得懂的說明 */
    fun explain(output: String): String? = when {
        "UPDATE_INCOMPATIBLE" in output -> "簽章與已安裝版本不同，需先解除安裝舊版（資料會消失）"
        "VERSION_DOWNGRADE" in output -> "版本比已安裝的舊；系統通常只允許可偵錯的 App 降版"
        "NO_MATCHING_ABIS" in output -> "不支援這台裝置的 CPU"
        "INSUFFICIENT_STORAGE" in output -> "儲存空間不足"
        "TEST_ONLY" in output -> "這是測試版 APK，請勾選「允許測試版」"
        "OLDER_SDK" in output -> "Android 版本太舊"
        "DEPRECATED_SDK_VERSION" in output -> "這個 App 的目標版本太舊，系統不允許安裝"
        "MISSING_SPLIT" in output -> "缺少 split 檔案，請改用完整的 .apks／.xapk"
        "USER_RESTRICTED" in output -> "被系統擋下；小米等品牌需在開發人員選項開啟「USB 安裝」"
        "VERIFICATION" in output -> "未通過系統的安全驗證"
        else -> null
    }
}
