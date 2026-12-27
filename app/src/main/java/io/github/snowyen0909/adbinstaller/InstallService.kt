package io.github.snowyen0909.adbinstaller

import android.os.ParcelFileDescriptor
import java.io.IOException
import kotlin.system.exitProcess

/** 由 Shizuku 以 shell（adb）身分啟動，只提供安裝所需的固定指令，不接受任意指令。 */
class InstallService : IInstallService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun createSession(totalSize: Long, allowDowngrade: Boolean, allowTest: Boolean): String {
        val args = mutableListOf("install-create", "-r", "-S", totalSize.toString())
        if (allowDowngrade) args += "-d"
        if (allowTest) args += "-t"
        return pm(args)
    }

    override fun writeSplit(sessionId: Int, name: String, size: Long, data: ParcelFileDescriptor): String =
        pm(listOf("install-write", "-S", size.toString(), sessionId.toString(), name, "-"), data)

    override fun commit(sessionId: Int): String = pm(listOf("install-commit", sessionId.toString()))

    override fun abandon(sessionId: Int): String = pm(listOf("install-abandon", sessionId.toString()))

    private fun pm(args: List<String>, stdin: ParcelFileDescriptor? = null): String = try {
        val process = ProcessBuilder(listOf("pm") + args).redirectErrorStream(true).start()
        try {
            process.outputStream.use { out ->
                if (stdin != null) {
                    ParcelFileDescriptor.AutoCloseInputStream(stdin).use { it.copyTo(out, 1 shl 16) }
                }
            }
        } catch (_: IOException) {
            // pm 提前結束時管線會中斷，真正的原因在下面的輸出裡
        }
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        val code = process.waitFor()
        output.ifEmpty { if (code == 0) "Success" else "Failure [exit $code]" }
    } catch (e: Exception) {
        "Failure [${e.message}]"
    }
}
