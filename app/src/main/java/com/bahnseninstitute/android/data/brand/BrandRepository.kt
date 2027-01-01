package com.bahnseninstitute.android.data.brand

import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.bahnseninstitute.android.util.rethrowIfCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Properties

data class BrandSnapshot(
    val version: String = "",
    val logoHeightDp: Int = BrandMedia.DEFAULT_HEIGHT_DP,
    val logoGapDp: Int = BrandMedia.DEFAULT_GAP_DP,
    val logoFile: File? = null,
) {
    companion object {
        val BUNDLED = BrandSnapshot()
    }
}

/**
 * Fetches /preview/brand/brand.json in the background and caches the preferred
 * PNG (versioned png_512) by [BrandDto.version]. Title/subtitle stay in
 * strings; colors are never applied from remote.
 */
class BrandRepository(
    private val api: BahnsenApi,
    private val cacheDir: File,
    private val jsonUrl: String = BrandMedia.JSON_URL,
) {
    private val _brand = MutableStateFlow(loadFromDisk())
    val brand: StateFlow<BrandSnapshot> = _brand.asStateFlow()

    fun refresh() {
        cacheDir.mkdirs()
        val dto = api.fetchBrand(jsonUrl)
        val height = BrandMedia.heightDp(dto)
        val gap = BrandMedia.gapDp(dto)
        val version = dto.version.trim()
        val dest = logoFileFor(version)
        val current = _brand.value
        if (version.isNotEmpty() && version == current.version && dest.exists() && dest.length() > 0) {
            emit(version, height, gap, dest)
            return
        }
        val logoUrl = BrandMedia.preferredLogoUrl(dto)
        if (logoUrl != null) {
            try {
                api.downloadFirstSuccessful(listOf(logoUrl), dest)
            } catch (t: Throwable) {
                t.rethrowIfCancellation()
                val fallback = dest.takeIf { it.exists() && it.length() > 0 }
                    ?: current.logoFile?.takeIf { it.exists() && it.length() > 0 }
                if (fallback != null) {
                    emit(current.version.ifBlank { version }, height, gap, fallback)
                }
                return
            }
        }
        val file = dest.takeIf { it.exists() && it.length() > 0 }
            ?: current.logoFile?.takeIf { it.exists() && it.length() > 0 }
        emit(version, height, gap, file)
        pruneOldLogos(keep = dest)
    }

    private fun emit(version: String, height: Int, gap: Int, file: File?) {
        saveMeta(version, height, gap)
        _brand.value = BrandSnapshot(
            version = version,
            logoHeightDp = height,
            logoGapDp = gap,
            logoFile = file,
        )
    }

    private fun loadFromDisk(): BrandSnapshot {
        if (!cacheDir.isDirectory) return BrandSnapshot.BUNDLED
        val props = Properties()
        val meta = File(cacheDir, META_FILE)
        if (meta.exists()) {
            meta.inputStream().use { props.load(it) }
        }
        val version = props.getProperty("version").orEmpty()
        val height = props.getProperty("height")?.toIntOrNull() ?: BrandMedia.DEFAULT_HEIGHT_DP
        val gap = props.getProperty("gap")?.toIntOrNull() ?: BrandMedia.DEFAULT_GAP_DP
        val named = logoFileFor(version).takeIf { it.exists() && it.length() > 0 }
        val file = named ?: cacheDir.listFiles()
            ?.filter { it.name.startsWith("logo") && it.extension == "png" && it.length() > 0 }
            ?.maxByOrNull { it.lastModified() }
        if (file == null && version.isEmpty()) return BrandSnapshot.BUNDLED
        return BrandSnapshot(version = version, logoHeightDp = height, logoGapDp = gap, logoFile = file)
    }

    private fun saveMeta(version: String, height: Int, gap: Int) {
        cacheDir.mkdirs()
        val props = Properties()
        props.setProperty("version", version)
        props.setProperty("height", height.toString())
        props.setProperty("gap", gap.toString())
        File(cacheDir, META_FILE).outputStream().use { props.store(it, "brand cache") }
    }

    private fun logoFileFor(version: String): File {
        val safe = version.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "current" }
        return File(cacheDir, "logo-$safe.png")
    }

    private fun pruneOldLogos(keep: File) {
        cacheDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("logo-") && file.extension == "png" && file.absolutePath != keep.absolutePath) {
                file.delete()
            }
        }
    }

    companion object {
        private const val META_FILE = "meta.properties"
    }
}
