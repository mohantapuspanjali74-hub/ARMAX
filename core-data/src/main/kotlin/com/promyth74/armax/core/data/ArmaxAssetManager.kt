package com.promyth74.armax.core.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.promyth74.armax.core.common.ArmaxError
import com.promyth74.armax.core.common.ArmaxLogger
import com.promyth74.armax.core.common.AssetCategory
import com.promyth74.armax.core.common.AssetSecurityValidator
import java.io.File

data class BundledAssetEntry(
    val path: String,
    val sizeBytes: Long,
    val category: String,
)

data class AssetCatalogueEntry(
    val displayName: String,
    val path: String,
    val category: String,
    val extension: String,
    val sizeBytes: Long,
    val isBundled: Boolean,
)

data class AssetCatalogue(
    val entries: List<AssetCatalogueEntry> = emptyList(),
) {
    val bundledCount: Int get() = entries.count { it.isBundled }
    val customCount: Int get() = entries.count { !it.isBundled }
    val totalBytes: Long get() = entries.sumOf { it.sizeBytes }
    val countsByCategory: Map<String, Int>
        get() = entries.groupingBy { it.category }.eachCount()
}

sealed interface AssetImportResult {
    data class Success(
        val localFile: File,
        val displayName: String,
        val sizeBytes: Long,
        val category: AssetCategory,
        val warnings: List<String> = emptyList(),
    ) : AssetImportResult

    data class Failure(val error: ArmaxError) : AssetImportResult
}

/**
 * Modern Android storage & asset management pipeline:
 * - Reads & catalogues bundled CC0 3D models (.glb/.obj/.mtl), shaders, and ML models from APK assets.
 * - Imports user assets (models, textures, skins, fonts, audio, UI themes) strictly via Storage Access Framework.
 * - Validates format & size via [AssetSecurityValidator]; NEVER executes imported scripts.
 * - Requires NO legacy READ/WRITE_EXTERNAL_STORAGE runtime permissions on Android 11–15.
 */
class ArmaxAssetManager(private val context: Context) {
    private val customAssetsDir: File by lazy {
        File(context.filesDir, "custom_assets").apply { mkdirs() }
    }

    fun scanBundledAssets(): List<BundledAssetEntry> = buildList {
        scanFolder("models", "MODEL", this)
        scanFolder("shaders", "SHADER", this)
        ArmaxLogger.i("ASSETS", "Verified $size bundled asset entries (models + shaders).")
    }

    fun buildCatalogue(): AssetCatalogue {
        val entries = mutableListOf<AssetCatalogueEntry>()
        val bundled = scanBundledAssets()
        for (item in bundled) {
            val ext = item.path.substringAfterLast('.', "").lowercase()
            val cat = when {
                ext == "task" -> "ML_MODEL"
                ext == "vert" || ext == "frag" -> "SHADER"
                item.path.contains("/attachments/") -> "ATTACHMENT"
                ext == "glb" || ext == "gltf" || ext == "obj" -> AssetCategory.MODEL.label
                ext == "mtl" -> "MATERIAL"
                else -> item.category
            }
            entries += AssetCatalogueEntry(
                displayName = item.path.substringAfterLast('/'),
                path = item.path,
                category = cat,
                extension = ext,
                sizeBytes = item.sizeBytes,
                isBundled = true,
            )
        }
        runCatching {
            customAssetsDir.walkTopDown().filter { it.isFile }.forEach { file ->
                val ext = file.extension.lowercase()
                val cat = AssetCategory.entries.firstOrNull { ext in it.allowedExtensions }?.label ?: "CUSTOM"
                entries += AssetCatalogueEntry(
                    displayName = file.name,
                    path = file.absolutePath,
                    category = cat,
                    extension = ext,
                    sizeBytes = file.length(),
                    isBundled = false,
                )
            }
        }
        return AssetCatalogue(entries)
    }

    private fun scanFolder(folder: String, category: String, out: MutableList<BundledAssetEntry>) {
        runCatching {
            val items = context.assets.list(folder) ?: return
            for (name in items) {
                val fullPath = "$folder/$name"
                val children = context.assets.list(fullPath)
                if (!children.isNullOrEmpty()) {
                    scanFolder(fullPath, category, out)
                } else {
                    val size = runCatching {
                        context.assets.open(fullPath).use { it.available().toLong() }
                    }.getOrDefault(0L)
                    out += BundledAssetEntry(fullPath, size, category)
                }
            }
        }.onFailure { err ->
            ArmaxLogger.w("ASSETS", "Unable to list assets/$folder: ${err.message}")
        }
    }

    fun readBundledText(path: String): Result<String> = runCatching {
        context.assets.open(path).bufferedReader().use { it.readText() }
    }.onFailure { err ->
        ArmaxLogger.e("ASSETS", "Failed reading bundled asset: $path", err)
    }

    fun importFromSafUri(
        uri: Uri,
        subFolder: String = "imported",
        maxBytes: Long = 25L * 1024L * 1024L,
    ): AssetImportResult {
        return try {
            val resolver = context.contentResolver
            val displayName = resolveDisplayName(uri) ?: "asset_${System.currentTimeMillis()}"
            // Pre-validate extension & block scripts before reading a single byte
            val preCheck = AssetSecurityValidator.validateFileName(displayName, sizeBytes = 1L, maxBytes = maxBytes)
            if (!preCheck.accepted || preCheck.category == null) {
                val reason = preCheck.errors.joinToString(" ").ifBlank { "Unsupported format." }
                ArmaxLogger.w("ASSETS", "Rejected SAF import '$displayName': $reason")
                return AssetImportResult.Failure(ArmaxError.AssetLoadFailed(displayName, reason))
            }

            val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val categoryFolder = preCheck.category!!.name.lowercase()
            val targetDir = File(customAssetsDir, "$subFolder/$categoryFolder").apply { mkdirs() }
            val destFile = File(targetDir, safeName)

            val input = resolver.openInputStream(uri)
                ?: return AssetImportResult.Failure(ArmaxError.StorageAccessDenied)

            var totalBytes = 0L
            input.use { inStream ->
                destFile.outputStream().use { outStream ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = inStream.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > maxBytes) {
                            destFile.delete()
                            return AssetImportResult.Failure(
                                ArmaxError.AssetLoadFailed(displayName, "File exceeds ${maxBytes / (1024 * 1024)} MB limit."),
                            )
                        }
                        outStream.write(buffer, 0, read)
                    }
                }
            }

            val finalCheck = AssetSecurityValidator.validateFileName(displayName, sizeBytes = totalBytes, maxBytes = maxBytes)
            if (!finalCheck.accepted || finalCheck.category == null) {
                destFile.delete()
                return AssetImportResult.Failure(
                    ArmaxError.AssetLoadFailed(displayName, finalCheck.errors.joinToString(" ")),
                )
            }

            ArmaxLogger.i("ASSETS", "Imported ${finalCheck.category!!.label} asset '$safeName' ($totalBytes bytes)")
            AssetImportResult.Success(
                localFile = destFile,
                displayName = displayName,
                sizeBytes = totalBytes,
                category = finalCheck.category!!,
                warnings = finalCheck.warnings,
            )
        } catch (se: SecurityException) {
            ArmaxLogger.w("ASSETS", "SAF security denial importing asset: ${se.message}")
            AssetImportResult.Failure(ArmaxError.StorageAccessDenied)
        } catch (t: Throwable) {
            ArmaxLogger.e("ASSETS", "Custom asset import failed", t)
            AssetImportResult.Failure(ArmaxError.AssetLoadFailed(uri.toString(), t.message ?: "unknown error"))
        }
    }

    fun customAssetsBytes(): Long = runCatching {
        customAssetsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }.getOrDefault(0L)

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}
