package com.promyth74.armax.core.common

/**
 * Supported asset import categories for ARMAX's Storage Access Framework (SAF) pipeline.
 * Pure Kotlin so both :core-data (validation/catalogue) and :core-render (mesh loading) share one contract.
 */
enum class AssetCategory(val label: String, val allowedExtensions: Set<String>) {
    MODEL("3D MODEL", setOf("glb", "gltf", "obj")),
    TEXTURE("TEXTURE", setOf("png", "jpg", "jpeg", "webp", "ktx2")),
    SKIN("SKIN", setOf("png", "jpg", "jpeg", "webp")),
    FONT("FONT", setOf("ttf", "otf")),
    AUDIO("AUDIO", setOf("wav", "ogg", "mp3", "flac")),
    UI_THEME("UI THEME", setOf("json")),
}

data class AssetValidationReport(
    val accepted: Boolean,
    val fileName: String,
    val extension: String,
    val category: AssetCategory?,
    val errors: List<String>,
    val warnings: List<String>,
)

/**
 * Security gate for all user-supplied / SAF-imported assets.
 * NEVER permits executable or script files. Imported scripts are never executed.
 */
object AssetSecurityValidator {
    val blockedExecutableExtensions: Set<String> = setOf(
        "js", "mjs", "ts", "py", "sh", "bash", "bat", "cmd", "ps1",
        "dex", "so", "jar", "apk", "aab", "exe", "dll", "class",
        "lua", "wasm", "php", "rb", "pl",
    )

    val meshyPostProcessSteps: List<String> = listOf(
        "1. Geometry inspection (manifold, normals, scale)",
        "2. Polygon optimization (LOD0 30k / LOD1 15k / LOD2 6k)",
        "3. UV correction & non-overlapping unwrap",
        "4. Texture preparation (512–1024px PNG / future KTX2)",
        "5. Material creation (glTF metallic-roughness)",
        "6. Rigging where required (characters/zombies)",
        "7. Animation preparation (idle, fire, reload, hit)",
        "8. LOD generation for LOW/BALANCED/HIGH profiles",
        "9. Runtime GLES 3.0 & memory compatibility testing",
    )

    fun validateFileName(
        fileName: String,
        sizeBytes: Long,
        maxBytes: Long = 25L * 1024L * 1024L,
    ): AssetValidationReport {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (ext.isBlank()) {
            errors += "File has no extension."
        } else if (ext in blockedExecutableExtensions) {
            errors += "Blocked script/executable format '.$ext'. Imported scripts are never executed."
        }

        // Guard against double-extension masquerading (e.g. "skin.png.js" is already caught, also flag "foo.sh.png")
        val lower = fileName.lowercase()
        if (errors.isEmpty() && blockedExecutableExtensions.any { lower.contains(".$it.") }) {
            warnings += "Suspicious intermediate extension in '$fileName'; treated strictly as inert data."
        }

        val matchedCategory = AssetCategory.entries.firstOrNull { ext in it.allowedExtensions }
        if (matchedCategory == null && errors.isEmpty()) {
            errors += "Unsupported asset format '.$ext'."
        }
        if (sizeBytes <= 0L) {
            errors += "File is empty."
        } else if (sizeBytes > maxBytes) {
            errors += "File exceeds ${maxBytes / (1024L * 1024L)} MB limit."
        }
        if (ext == "ktx2") {
            warnings += "KTX2 container accepted into catalogue; native Basis decoder planned in a future release."
        }
        if (ext == "flac") {
            warnings += "FLAC playback depends on device codec support; falls back to procedural audio if unsupported."
        }
        if (ext == "gltf") {
            warnings += "Standalone .gltf may reference external .bin/texture files; prefer self-contained .glb."
        }
        return AssetValidationReport(
            accepted = errors.isEmpty(),
            fileName = fileName,
            extension = ext,
            category = matchedCategory,
            errors = errors,
            warnings = warnings,
        )
    }
}
