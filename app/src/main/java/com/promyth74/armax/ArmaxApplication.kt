package com.promyth74.armax

import android.app.Application
import android.content.ComponentCallbacks2
import android.util.Log
import com.promyth74.armax.core.common.ArmaxIdentity
import com.promyth74.armax.core.common.ArmaxLogger
import com.promyth74.armax.core.common.LogLevel
import com.promyth74.armax.core.data.ArmaxAssetManager
import com.promyth74.armax.core.data.ArmaxLocalDatabase
import com.promyth74.armax.core.data.ArmaxSettingsStore
import com.promyth74.armax.core.data.DataStoreArmaxSettingsStore
import com.promyth74.armax.core.tracking.HardwareCapabilityMonitor
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ArmaxAppContainer(application: Application) {
    val settingsStore: ArmaxSettingsStore = DataStoreArmaxSettingsStore(application)
    val database: ArmaxLocalDatabase = ArmaxLocalDatabase(application)
    val assetManager: ArmaxAssetManager = ArmaxAssetManager(application)
    val hardwareMonitor: HardwareCapabilityMonitor = HardwareCapabilityMonitor(application)
}

class ArmaxApplication : Application() {
    lateinit var container: ArmaxAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        installOfflineLogging()
        installCrashHandler()
        container = ArmaxAppContainer(this)
        ArmaxLogger.i(
            "APP",
            "${ArmaxIdentity.APP_NAME} ${ArmaxIdentity.VERSION_NAME} initialized by ${ArmaxIdentity.DEVELOPER}",
        )
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // level >= 10 covers legacy TRIM_MEMORY_RUNNING_LOW (10) on API 30-33 and TRIM_MEMORY_BACKGROUND (40) on API 34+
        if (level >= 10) {
            ArmaxLogger.w("MEMORY", "System trim memory signal received (level=$level); refreshing hardware profile.")
            if (::container.isInitialized) {
                container.hardwareMonitor.refresh()
            }
        }
    }

    private fun installOfflineLogging() {
        val logDir = File(filesDir, "logs").apply { mkdirs() }
        val logFile = File(logDir, "armax.log")

        ArmaxLogger.attachSink { entry ->
            when (entry.level) {
                LogLevel.DEBUG -> Log.d("ARMAX/${entry.category}", entry.message)
                LogLevel.INFO -> Log.i("ARMAX/${entry.category}", entry.message)
                LogLevel.WARN -> Log.w("ARMAX/${entry.category}", entry.message)
                LogLevel.ERROR -> Log.e("ARMAX/${entry.category}", entry.message)
            }
            runCatching {
                if (logFile.exists() && logFile.length() > 512 * 1024) {
                    logFile.writeText("") // simple bounded rotation
                }
                logFile.appendText("${entry.timestampIso} [${entry.level.tag}/${entry.category}] ${entry.message}\n")
            }
        }
    }

    private fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val dir = File(filesDir, "logs").apply { mkdirs() }
                File(dir, "crash_$stamp.log").writeText("Thread: ${thread.name}\n$sw")
                ArmaxLogger.e("CRASH", "Uncaught exception saved to crash_$stamp.log", throwable)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }
}
