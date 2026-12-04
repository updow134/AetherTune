package com.aethertune.optimizer.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aethertune.optimizer.engine.AppRow
import com.aethertune.optimizer.engine.ExecResult
import com.aethertune.optimizer.engine.TuneRepository
import com.aethertune.optimizer.service.WatchdogService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val portSaved: Boolean = false,
    val paired: Boolean = false,
    val pairedHost: String = "127.0.0.1",
    val pairPort: Int = 0,
    val connectPort: Int = 0,
    val cpuHist: List<Int> = emptyList(),
    val uid: Int = -1,
    val hz: Float = 0f,
    val availMb: Long = 0,
    val totalMb: Long = 0,
    val fps: Boolean = false,
    val autoGame: Boolean = false,
    val restoreOnExit: Boolean = true,
    val startOnBoot: Boolean = true,
    val overlay: Boolean = false,
    val usageAccess: Boolean = false,
    val overlayPerm: Boolean = false,
    val includeHz: Boolean = true,
    val includeTouch: Boolean = true,
    val includeAnim: Boolean = true,
    val includeDnd: Boolean = true,
    val includeKill: Boolean = true,
    val includeCache: Boolean = true,
    val lockBrightness: Boolean = false,
    val brightness: Int = 180,
    val anim: String = "1",
    val cpu: Int = -1,
    val cpuMhz: Int = -1,
    val cores: Int = 0,
    val thermalCenti: Int = -1,
    val thermalLine: String = "",
    val battery: Int = -1,
    val batteryLine: String = "",
    val storageUsedMb: Long = 0,
    val storageTotalMb: Long = 0,
    val model: String = "",
    val androidVersion: String = "",
    val buildId: String = "",
    val networkLine: String = "",
    val motion: Boolean = true,
    val apps: List<AppRow> = emptyList(),
    val query: String = "",
    val selected: String? = null,
    val log: String = "Aguardando.",
    val busy: Boolean = false,
)

class OptimizerViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = TuneRepository(app)
    var state by mutableStateOf(UiState())
        private set

    init {
        refreshLocal()
        viewModelScope.launch {
            delay(700)
            withContext(Dispatchers.IO) {
                if (repo.portSaved()) repo.exec("echo aether")
                refreshLocal()
            }
            while (true) {
                delay(2000)
                withContext(Dispatchers.IO) { refreshLocal() }
            }
        }
    }

    fun refreshLocal() {
        val mem = repo.memoryMb()
        val disk = repo.storageMb()
        val cpu = repo.cpuPercent()
        state = state.copy(
            portSaved = repo.portSaved(),
            paired = repo.shellReady(),
            pairedHost = repo.adbHost,
            uid = repo.shellUid(),
            pairPort = repo.pairPort,
            connectPort = repo.connectPort,
            cpuHist = (state.cpuHist + if (cpu >= 0) listOf(cpu) else emptyList()).takeLast(32),
            hz = repo.refreshRate(),
            availMb = mem.first,
            totalMb = mem.second,
            cpu = cpu,
            cpuMhz = repo.cpuFreqMhz(),
            cores = repo.coreCount(),
            thermalCenti = repo.thermalCenti(),
            thermalLine = repo.thermalLine(),
            battery = repo.batteryPercent(),
            batteryLine = repo.batteryLine(),
            storageUsedMb = disk.first,
            storageTotalMb = disk.second,
            model = repo.deviceModel(),
            androidVersion = repo.androidRelease(),
            buildId = repo.buildId(),
            networkLine = repo.networkLine(),
            motion = repo.motion,
            fps = repo.fpsEnabled,
            autoGame = repo.autoGame,
            restoreOnExit = repo.restoreOnExit,
            startOnBoot = repo.startOnBoot,
            overlay = repo.overlayEnabled,
            usageAccess = repo.hasUsageAccess(),
            overlayPerm = repo.canOverlay(),
            includeHz = repo.includeHz,
            includeTouch = repo.includeTouch,
            includeAnim = repo.includeAnim,
            includeDnd = repo.includeDnd,
            includeKill = repo.includeKill,
            includeCache = repo.includeCache,
            lockBrightness = repo.lockBrightnessOnPrepare,
            brightness = repo.brightness,
            anim = repo.animScale,
        )
    }

    fun onPermissionResult(granted: Boolean) {
        state = state.copy(paired = granted)
        refreshLocal()
    }

    fun openDeveloper() = repo.openDeveloperSettings()

    fun pair(pairPort: String, code: String, connectPort: String, host: String) {
        if (state.busy) return
        state = state.copy(busy = true)
        viewModelScope.launch {
            val message = withContext(Dispatchers.IO) {
                runCatching {
                    repo.pairDevice(pairPort.trim().toInt(), code.trim(), connectPort.trim().toInt(), host)
                }.getOrElse { it.message ?: "Falha no pareamento" }
            }
            state = state.copy(busy = false, log = message)
            refreshLocal()
        }
    }

    fun frames(pkg: String) = op { repo.readFrameStats(pkg) }
    fun appStats(pkg: String) = op { repo.appStats(pkg) }
    fun openUsage() = repo.openUsageAccess()
    fun openOverlayPerm() = repo.openOverlaySettings()
    fun openBattery() = repo.openBatterySettings()

    fun ensureService() = WatchdogService.start(getApplication())

    fun prepare() = op { repo.applyPrepare() }
    fun compete() = op { repo.applyCompetitive() }
    fun toggleFps(on: Boolean) = op { repo.applyFps(on) }
    fun touch(level: String) = op { repo.setTouch(level) }
    fun anim(scale: String) = op { repo.setAnim(scale) }
    fun dnd(on: Boolean) = op { repo.setDnd(on) }
    fun ram() = op { repo.clearRam() }
    fun caches() = op { repo.trimCaches() }
    fun diag() = op { repo.diagnostics() }
    fun night(on: Boolean) = op { repo.setNight(on) }
    fun hideDev(hide: Boolean) = op { repo.hideDev(hide) }
    fun governor(gov: String) = op { repo.setGovernor(gov) }
    fun readGovernor() = op { repo.readGovernor() }
    fun restore() = op { repo.restoreSnapshot() }
    fun userCommand(line: String) = op { repo.runUserCommand(line) }
    fun brightness(value: Int) = op { repo.setBrightness(value) }

    fun setQuery(value: String) {
        state = state.copy(query = value)
    }

    fun loadApps() {
        viewModelScope.launch {
            val rows = withContext(Dispatchers.Default) { repo.loadApps(state.query) }
            state = state.copy(apps = rows)
        }
    }

    fun select(pkg: String) {
        state = state.copy(selected = pkg)
    }

    fun setGame(pkg: String, on: Boolean) {
        repo.setGame(pkg, on)
        loadApps()
    }

    fun battery(pkg: String, on: Boolean) = op({ repo.setBattery(pkg, on) }) { loadApps() }
    fun autostart(pkg: String, on: Boolean) = op({ repo.setAutostart(pkg, on) }) { loadApps() }
    fun stopApp(pkg: String) = op { repo.forceStop(pkg) }
    fun firewall(pkg: String, blocked: Boolean) = op { repo.setNetwork(pkg, blocked) }
    fun perm(pkg: String, permission: String, grant: Boolean) = op { repo.grant(pkg, permission, grant) }

    fun setAutoGame(on: Boolean) {
        repo.autoGame = on
        refreshLocal()
        ensureService()
    }

    fun setRestore(on: Boolean) {
        repo.restoreOnExit = on
        refreshLocal()
    }

    fun setBoot(on: Boolean) {
        repo.startOnBoot = on
        refreshLocal()
    }

    fun setOverlay(on: Boolean) {
        repo.overlayEnabled = on
        refreshLocal()
        ensureService()
    }

    fun setMotion(on: Boolean) {
        repo.motion = on
        refreshLocal()
    }

    fun setInclude(key: String, on: Boolean) {
        when (key) {
            "hz" -> repo.includeHz = on
            "touch" -> repo.includeTouch = on
            "anim" -> repo.includeAnim = on
            "dnd" -> repo.includeDnd = on
            "kill" -> repo.includeKill = on
            "cache" -> repo.includeCache = on
            "bri" -> repo.lockBrightnessOnPrepare = on
        }
        refreshLocal()
    }

    fun exportJson(): String = repo.exportJson()

    fun importJson(raw: String) {
        state = state.copy(log = repo.importJson(raw))
        refreshLocal()
        loadApps()
    }

    private fun op(block: () -> ExecResult) = op(block) {}

    private fun op(block: () -> ExecResult, after: () -> Unit) {
        if (state.busy) return
        state = state.copy(busy = true)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { block() }.getOrElse { ExecResult(-1, "", it.message ?: "erro") } }
            state = state.copy(busy = false, log = result.summary())
            refreshLocal()
            after()
        }
    }
}
