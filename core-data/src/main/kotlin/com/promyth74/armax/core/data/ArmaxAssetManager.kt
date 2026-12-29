package com.promyth74.armax.core.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.promyth74.armax.core.common.ArmaxError
import com.promyth74.armax.core.common.ArmaxLogger
import java.io.File

data class BundledAssetEntry(
    val path: String,
    val sizeBytes: Long,
    val category: String,
)

sealed interface AssetImportResult {
    data class Success(val localFile: File, val displayName: String, val sizeBytes: Long) : AssetImportResult
    data class Failure(val error: ArmaxError) : AssetImportResult
}

/**
 * Modern Android storage & asset management foundation:
 * - Reads bundled CC0 models & GLSL shaders from APK assets.
 * - Imports user assets strictly via Storage Access Framework (ContentResolver URI) into app-private filesDir.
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
        subFolder: String,
        maxBytes: Long = 25L * 1024L * 1024L,
    ): AssetImportResult {
        return try {
            val resolver = context.contentResolver
            val displayName = resolveDisplayName(uri) ?: "asset_${System.currentTimeMillis()}"
            val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val targetDir = File(customAssetsDir, subFolder).apply { mkdirs() }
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
            ArmaxLogger.i("ASSETS", "Imported custom asset '$safeName' ($totalBytes bytes)")
            AssetImportResult.Success(destFile, displayName, totalBytes)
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
