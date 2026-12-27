package io.github.snowyen0909.adbinstaller

/** 從套件包裡挑出這台裝置需要的 split APK。純邏輯，方便單元測試。 */
object SplitSelector {
    private val ABIS = setOf("armeabi", "armeabi_v7a", "arm64_v8a", "x86", "x86_64", "mips", "mips64", "riscv64")
    private val DENSITIES = mapOf(
        "ldpi" to 120, "mdpi" to 160, "tvdpi" to 213, "hdpi" to 240,
        "xhdpi" to 320, "xxhdpi" to 480, "xxxhdpi" to 640,
    )

    class UnsupportedBundle(message: String) : Exception(message)

    fun select(entries: List<String>, deviceAbis: List<String>, densityDpi: Int): List<String> {
        val apks = entries.filter { it.endsWith(".apk", ignoreCase = true) && !it.startsWith("__MACOSX/") }
        if (apks.isEmpty()) throw UnsupportedBundle("套件包裡沒有 APK")
        apks.firstOrNull { it.substringAfterLast('/') == "universal.apk" }?.let { return listOf(it) }
        if ("toc.pb" in entries) {
            throw UnsupportedBundle("不支援 bundletool 產生的 .apks，請改用 --mode=universal 匯出")
        }

        val wantedAbis = deviceAbis.map { it.replace('-', '_') }
        // 同一個模組（主程式或動態功能）各自挑選最合適的 ABI 與螢幕密度
        val chosen = apks.groupBy(::moduleOf).values.flatMap { group ->
            val abiSplits = group.filter { qualifier(it) in ABIS }
            val dpiSplits = group.filter { qualifier(it) in DENSITIES }
            val others = group - abiSplits.toSet() - dpiSplits.toSet()

            val abi = wantedAbis.firstNotNullOfOrNull { w -> abiSplits.firstOrNull { qualifier(it) == w } }
            if (abiSplits.isNotEmpty() && abi == null) {
                throw UnsupportedBundle("此套件不支援這台裝置的 CPU（${deviceAbis.joinToString()}）")
            }
            val sorted = dpiSplits.sortedBy { DENSITIES.getValue(qualifier(it)) }
            val dpi = sorted.firstOrNull { DENSITIES.getValue(qualifier(it)) >= densityDpi } ?: sorted.lastOrNull()
            others + listOfNotNull(abi, dpi)
        }.toSet()
        return apks.filter { it in chosen }
    }

    /** config.arm64_v8a.apk、split_config.xxhdpi.apk、split_feature.config.x86.apk → 最後一段 */
    private fun qualifier(path: String): String {
        val name = baseName(path)
        val i = name.lastIndexOf("config.")
        return if (i < 0) "" else name.substring(i + "config.".length)
    }

    private fun moduleOf(path: String): String {
        val name = baseName(path)
        val i = name.lastIndexOf("config.")
        return if (i < 0) "" else name.substring(0, i).removePrefix("split_").trimEnd('.')
    }

    private fun baseName(path: String) = path.substringAfterLast('/').dropLast(4).lowercase()
}
