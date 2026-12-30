package com.promyth74.armax.core.common

import kotlinx.serialization.Serializable
import java.time.Instant

/**
 * Typed navigation routes for ARMAX's modular landscape shell.
 */
@Serializable
sealed interface ArmaxRoute {
    val label: String

    @Serializable
    data object Splash : ArmaxRoute { override val label = "SPLASH" }

    @Serializable
    data object Loading : ArmaxRoute { override val label = "LOADING" }

    @Serializable
    data object MainMenu : ArmaxRoute { override val label = "MENU" }

    @Serializable
    data object GameModes : ArmaxRoute { override val label = "MODES" }

    @Serializable
    data object Blaster : ArmaxRoute { override val label = "BLASTER" }

    @Serializable
    data object Profile : ArmaxRoute { override val label = "PROFILE" }

    @Serializable
    data object Settings : ArmaxRoute { override val label = "SETTINGS" }

    @Serializable
    data object HudPreview : ArmaxRoute { override val label = "HUD" }

    // Structured placeholder destinations for upcoming ARMAX prompts
    @Serializable
    data class LanLobby(val mode: GameMode) : ArmaxRoute { override val label = "LAN LOBBY" }

    @Serializable
    data object Friends : ArmaxRoute { override val label = "SQUAD" }

    @Serializable
    data object InventoryVault : ArmaxRoute { override val label = "INVENTORY" }

    @Serializable
    data object WeaponCollection : ArmaxRoute { override val label = "ARMORY" }

    @Serializable
    data class WeaponInspect(val weaponId: String) : ArmaxRoute { override val label = "INSPECT" }

    @Serializable
    data object ScopeCustom : ArmaxRoute { override val label = "SCOPES" }

    @Serializable
    data object SkinCollection : ArmaxRoute { override val label = "SKINS" }

    @Serializable
    data object CharacterCustom : ArmaxRoute { override val label = "OPERATOR" }

    @Serializable
    data object Store : ArmaxRoute { override val label = "STORE" }

    @Serializable
    data object Wallet : ArmaxRoute { override val label = "WALLET" }

    @Serializable
    data object Missions : ArmaxRoute { override val label = "MISSIONS" }

    @Serializable
    data object Rewards : ArmaxRoute { override val label = "REWARDS" }

    @Serializable
    data object BattlePass : ArmaxRoute { override val label = "PASS" }

    @Serializable
    data object HudEditor : ArmaxRoute { override val label = "HUD EDITOR" }

    @Serializable
    data object MatchLoading : ArmaxRoute { override val label = "DEPLOYING" }

    @Serializable
    data object PreMatchWaiting : ArmaxRoute { override val label = "STAGING" }

    @Serializable
    data class SettingsSection(val sectionName: String) : ArmaxRoute { override val label = "SETTINGS" }

    @Serializable
    data class MatchResults(val mode: GameMode, val score: Int = 0) : ArmaxRoute { override val label = "RESULTS" }
}

/**
 * Standardized recoverable error model across ARMAX modules.
 */
sealed class ArmaxError(
    val code: String,
    val title: String,
    val message: String,
    val recoveryHint: String,
    val isFatal: Boolean = false,
) {
    data object CameraPermissionDenied : ArmaxError(
        code = "CAM-DENIED",
        title = "Camera Permission Denied",
        message = "AR viewfinder and QR scanner require camera access.",
        recoveryHint = "Grant Camera permission or continue exploring menus offline.",
    )

    data object CameraPermissionPermanentlyDenied : ArmaxError(
        code = "CAM-BLOCKED",
        title = "Camera Permission Blocked",
        message = "Camera access was permanently denied in system settings.",
        recoveryHint = "Open Android App Settings → Permissions → Camera to enable AR.",
    )

    data object StorageAccessDenied : ArmaxError(
        code = "STG-DENIED",
        title = "Storage Selection Cancelled",
        message = "No custom asset file was accessible via Android Storage Access Framework.",
        recoveryHint = "Retry picking a .glb, .obj, or .png file using the system file picker.",
    )

    data class MissingSensor(val sensorName: String) : ArmaxError(
        code = "SNS-MISSING",
        title = "Sensor Unavailable",
        message = "$sensorName is missing on this device.",
        recoveryHint = "ARMAX automatically falls back to alternative IMU or touch aiming.",
    )

    data object ArCoreUnavailable : ArmaxError(
        code = "AR-OPTIONAL",
        title = "ARCore Unavailable",
        message = "Google Play Services for AR is not installed or unsupported on this phone.",
        recoveryHint = "No action needed — ARMAX runs in 3DoF markerless mode without ARCore.",
    )

    data object UnsupportedGraphics : ArmaxError(
        code = "GFX-FALLBACK",
        title = "Limited GPU Features",
        message = "Device does not report full OpenGL ES 3.0 capability.",
        recoveryHint = "ARMAX locks to the LOW performance profile with simplified visuals.",
    )

    data class AssetLoadFailed(val assetPath: String, val detail: String) : ArmaxError(
        code = "AST-FAIL",
        title = "Asset Load Issue",
        message = "Could not load '$assetPath': $detail",
        recoveryHint = "Verify bundled CC0 assets or re-import custom files.",
    )

    data class DatabaseError(val detail: String) : ArmaxError(
        code = "DB-ERR",
        title = "Local Storage Issue",
        message = detail,
        recoveryHint = "Local stats will retry on next launch.",
    )

    data class UnexpectedError(val detail: String) : ArmaxError(
        code = "SYS-ERR",
        title = "Unexpected Error",
        message = detail,
        recoveryHint = "Check the local diagnostics log inside Profile.",
    )
}

enum class LogLevel(val tag: String) {
    DEBUG("D"),
    INFO("I"),
    WARN("W"),
    ERROR("E"),
}

data class LogEntry(
    val timestampIso: String,
    val level: LogLevel,
    val category: String,
    val message: String,
)

/**
 * Pure-Kotlin offline structured logger with bounded in-memory ring buffer
 * and optional platform sink (Android Logcat + local rotating file).
 */
object ArmaxLogger {
    private const val MAX_RING_ENTRIES = 160
    private val lock = Any()
    private val buffer = ArrayDeque<LogEntry>(MAX_RING_ENTRIES)

    @Volatile
    private var externalSink: ((LogEntry) -> Unit)? = null

    fun attachSink(sink: (LogEntry) -> Unit) {
        externalSink = sink
    }

    fun d(category: String, message: String) = log(LogLevel.DEBUG, category, message)
    fun i(category: String, message: String) = log(LogLevel.INFO, category, message)
    fun w(category: String, message: String) = log(LogLevel.WARN, category, message)
    fun e(category: String, message: String, throwable: Throwable? = null) {
        val full = if (throwable != null) "$message | ${throwable::class.simpleName}: ${throwable.message}" else message
        log(LogLevel.ERROR, category, full)
    }

    fun log(level: LogLevel, category: String, message: String) {
        val entry = LogEntry(
            timestampIso = Instant.now().toString(),
            level = level,
            category = category,
            message = message,
        )
        synchronized(lock) {
            if (buffer.size >= MAX_RING_ENTRIES) buffer.removeFirst()
            buffer.addLast(entry)
        }
        externalSink?.invoke(entry)
    }

    fun recentEntries(limit: Int = 40): List<LogEntry> = synchronized(lock) {
        buffer.takeLast(limit).reversed()
    }

    fun clear() = synchronized(lock) { buffer.clear() }
}
