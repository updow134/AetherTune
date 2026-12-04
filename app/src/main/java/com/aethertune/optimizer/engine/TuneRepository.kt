package com.aethertune.optimizer.engine

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet4Address

data class ExecResult(val code: Int, val out: String, val err: String) {
    val ok: Boolean get() = code == 0
    fun summary(limit: Int = 2400): String {
        val text = buildString {
            append("exit=").append(code)
            if (out.isNotBlank()) append('\n').append(out)
            if (err.isNotBlank()) append('\n').append(err)
        }
        return if (text.length <= limit) text else text.take(limit) + "…"
    }
}

data class AppRow(
    val label: String,
    val packageName: String,
    val isGame: Boolean,
    val batteryRestricted: Boolean,
    val autostartBlocked: Boolean,
)

class TuneRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    @Volatile var lastShellOk: Boolean = false

    var fpsEnabled: Boolean
        get() = prefs.getBoolean(KEY_FPS, false)
        set(value) = prefs.edit().putBoolean(KEY_FPS, value).apply()

    var autoGame: Boolean
        get() = prefs.getBoolean(KEY_AUTO_GAME, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_GAME, value).apply()

    var restoreOnExit: Boolean
        get() = prefs.getBoolean(KEY_RESTORE, true)
        set(value) = prefs.edit().putBoolean(KEY_RESTORE, value).apply()

    var startOnBoot: Boolean
        get() = prefs.getBoolean(KEY_BOOT, true)
        set(value) = prefs.edit().putBoolean(KEY_BOOT, value).apply()

    var overlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY, false)
        set(value) = prefs.edit().putBoolean(KEY_OVERLAY, value).apply()

    var includeHz: Boolean
        get() = prefs.getBoolean(KEY_INC_HZ, true)
        set(value) = prefs.edit().putBoolean(KEY_INC_HZ, value).apply()

    var includeTouch: Boolean
        get() = prefs.getBoolean(KEY_INC_TOUCH, true)
        set(value) = prefs.edit().putBoolean(KEY_INC_TOUCH, value).apply()

    var includeAnim: Boolean
        get() = prefs.getBoolean(KEY_INC_ANIM, true)
        set(value) = prefs.edit().putBoolean(KEY_INC_ANIM, value).apply()

    var includeDnd: Boolean
        get() = prefs.getBoolean(KEY_INC_DND, true)
        set(value) = prefs.edit().putBoolean(KEY_INC_DND, value).apply()

    var includeKill: Boolean
        get() = prefs.getBoolean(KEY_INC_KILL, true)
        set(value) = prefs.edit().putBoolean(KEY_INC_KILL, value).apply()

    var includeCache: Boolean
        get() = prefs.getBoolean(KEY_INC_CACHE, true)
        set(value) = prefs.edit().putBoolean(KEY_INC_CACHE, value).apply()

    var lockBrightnessOnPrepare: Boolean
        get() = prefs.getBoolean(KEY_INC_BRI, false)
        set(value) = prefs.edit().putBoolean(KEY_INC_BRI, value).apply()

    var brightness: Int
        get() = prefs.getInt(KEY_BRI, 180)
        set(value) = prefs.edit().putInt(KEY_BRI, value.coerceIn(1, 255)).apply()

    var animScale: String
        get() = prefs.getString(KEY_ANIM, "1") ?: "1"
        set(value) = prefs.edit().putString(KEY_ANIM, value).apply()

    var gameSession: Boolean
        get() = prefs.getBoolean(KEY_SESSION, false)
        set(value) = prefs.edit().putBoolean(KEY_SESSION, value).apply()

    var sessionOwnsRestore: Boolean
        get() = prefs.getBoolean(KEY_OWNS, false)
        set(value) = prefs.edit().putBoolean(KEY_OWNS, value).apply()

    fun games(): Set<String> = prefs.getStringSet(KEY_GAMES, emptySet()) ?: emptySet()

    fun setGame(pkg: String, on: Boolean) {
        if (!safePkg(pkg)) return
        val next = games().toMutableSet()
        if (on) next.add(pkg) else next.remove(pkg)
        prefs.edit().putStringSet(KEY_GAMES, next).apply()
    }

    fun isBatteryRestricted(pkg: String) = prefs.getBoolean("bat_$pkg", false)
    fun isAutostartBlocked(pkg: String) = prefs.getBoolean("auto_$pkg", false)

    var connectPort: Int
        get() = prefs.getInt(KEY_CONNECT_PORT, 0)
        set(value) = prefs.edit().putInt(KEY_CONNECT_PORT, value).apply()

    var pairPort: Int
        get() = prefs.getInt(KEY_PAIR_PORT, 0)
        set(value) = prefs.edit().putInt(KEY_PAIR_PORT, value).apply()

    var adbHost: String
        get() = prefs.getString(KEY_HOST, "127.0.0.1")?.ifBlank { "127.0.0.1" } ?: "127.0.0.1"
        set(value) = prefs.edit().putString(KEY_HOST, value).apply()

    fun shellReady(): Boolean = connectPort in 1..65535 && lastShellOk

    fun portSaved(): Boolean = connectPort in 1..65535

    fun shellUid(): Int = if (shellReady()) 2000 else -1

    suspend fun pairDevice(pairPortValue: Int, code: String, connectPortValue: Int, hostValue: String): String {
        val host = normalizeHost(hostValue) ?: return "IP inválido. Use 127.0.0.1 ou o IPv4 da depuração sem fio."
        if (pairPortValue !in 1..65535 || connectPortValue !in 1..65535) return "Porta inválida"
        if (code.length !in 6..8) return "O código tem 6 dígitos"
        AccessBridge.pair(host, pairPortValue, code)
        pairPort = pairPortValue
        connectPort = connectPortValue
        adbHost = host
        AccessBridge.close()
        var ping = exec("echo aether")
        if (ping.ok && "aether" in ping.out) return "Pareado. Shell em $host:$connectPortValue."
        val alt = localIpv4()
        if (alt != null && alt != host) {
            AccessBridge.close()
            adbHost = alt
            ping = exec("echo aether")
            if (ping.ok && "aether" in ping.out) return "Pareado. O loopback falhou; shell em $alt:$connectPortValue."
        }
        return "Pareou, mas a porta de conexão falhou. Confira a porta do topo da depuração sem fio. ${ping.err}"
    }

    fun openDeveloperSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.getOrElse {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun refreshRate(): Float = DeviceProbe.refreshRate(context)

    fun memoryMb(): Pair<Long, Long> {
        val values = DeviceProbe.memoryMb(context)
        return values[0] to values[1]
    }

    fun cpuPercent(): Int {
        if (DeviceProbe.localStatReadable()) return DeviceProbe.cpuPercent()
        if (!shellReady()) return -1
        val dump = exec("cat /proc/stat")
        if (!dump.ok || dump.out.isBlank()) return -1
        return DeviceProbe.consumeStat(dump.out)
    }

    fun cpuFreqMhz(): Int = DeviceProbe.cpuFreqMhz()
    fun coreCount(): Int = DeviceProbe.coreCount()
    fun thermalCenti(): Int = DeviceProbe.thermalCenti()
    fun thermalLine(): String = DeviceProbe.thermalLine()
    fun batteryPercent(): Int = DeviceProbe.batteryPercent(context)
    fun batteryLine(): String = DeviceProbe.batteryLine(context)
    fun storageMb(): Pair<Long, Long> {
        val values = DeviceProbe.storageMb()
        return values[0] to values[1]
    }
    fun deviceModel(): String = DeviceProbe.model()
    fun androidRelease(): String = DeviceProbe.androidRelease()
    fun buildId(): String = DeviceProbe.buildId()
    fun networkLine(): String = DeviceProbe.networkLine(context)

    var motion: Boolean
        get() = prefs.getBoolean(KEY_MOTION, true)
        set(value) = prefs.edit().putBoolean(KEY_MOTION, value).apply()

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun foregroundPackage(): String? {
        if (!hasUsageAccess()) return null
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 30_000, now)
        return stats?.maxByOrNull { it.lastTimeUsed }?.packageName
    }

    fun loadApps(query: String): List<AppRow> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolves = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        val q = query.trim().lowercase()
        return resolves.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
            AppRow(
                label = label,
                packageName = pkg,
                isGame = pkg in games(),
                batteryRestricted = isBatteryRestricted(pkg),
                autostartBlocked = isAutostartBlocked(pkg),
            )
        }.filter {
            q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }

    fun exec(command: String): ExecResult {
        if (connectPort !in 1..65535) return ExecResult(-1, "", "Sem pareamento. Informe a porta de conexão.")
        val result = AccessBridge.shell(adbHost, connectPort, command)
        lastShellOk = result.ok
        return result
    }

    private fun script(cmds: List<String>): String = buildString {
        appendLine("fail=0")
        cmds.forEach { appendLine("$it || fail=1") }
        append("exit ")
        append('$')
        append("fail")
    }

    private fun runCmds(cmds: List<String>): ExecResult {
        if (cmds.isEmpty()) return ExecResult(0, "Nada para aplicar", "")
        return exec(script(cmds))
    }

    fun diagnostics(): ExecResult = exec(
        "echo peak=\$(settings get system peak_refresh_rate); " +
            "echo min=\$(settings get system min_refresh_rate); " +
            "echo win=\$(settings get global window_animation_scale); " +
            "echo zen=\$(settings get global zen_mode); " +
            "id",
    )

    fun applyPrepare(): ExecResult {
        val cmds = mutableListOf<String>()
        if (includeHz || includeAnim || includeTouch || includeDnd) saveSnapshot()
        if (includeHz) {
            cmds += "settings put system peak_refresh_rate 1000"
            cmds += "settings put system min_refresh_rate 1000"
        }
        if (includeAnim) cmds += animCommands("0")
        if (includeTouch) cmds += touchCommands(true)
        if (includeDnd) cmds += "settings put global zen_mode 2"
        if (lockBrightnessOnPrepare) {
            cmds += "settings put system screen_brightness_mode 0"
            cmds += "settings put system screen_brightness $brightness"
        }
        if (includeKill) cmds += "am kill-all"
        if (includeCache) cmds += "pm trim-caches 64G"
        val result = runCmds(cmds)
        if (result.ok && includeHz) fpsEnabled = true
        return result
    }

    fun applyFps(on: Boolean): ExecResult {
        return if (on) {
            saveSnapshot()
            val result = runCmds(fpsCommands())
            if (result.ok) fpsEnabled = true
            result
        } else {
            val result = restoreSnapshot()
            if (result.ok) fpsEnabled = false
            result
        }
    }

    private fun fpsCommands(): List<String> = buildList {
        add("settings put system peak_refresh_rate 1000")
        add("settings put system min_refresh_rate 1000")
        addAll(animCommands("0"))
        addAll(touchCommands(true))
    }

    private fun animCommands(scale: String) = listOf(
        "settings put global window_animation_scale $scale",
        "settings put global transition_animation_scale $scale",
        "settings put global animator_duration_scale $scale",
    )

    private fun touchCommands(on: Boolean): List<String> = touchLevelCommands(if (on) "fast" else "off")

    fun setTouch(level: String): ExecResult {
        if (level !in setOf("off", "fast", "max")) return ExecResult(-1, "", "Modo de toque inválido")
        return runCmds(touchLevelCommands(level))
    }

    fun applyCompetitive(): ExecResult {
        saveSnapshot()
        val cmds = (fpsCommands() + touchLevelCommands("max") + listOf("settings put global zen_mode 1")).distinct()
        val result = runCmds(cmds)
        if (result.ok) fpsEnabled = true
        return result
    }

    private fun touchLevelCommands(level: String): List<String> {
        if (level == "off") {
            return listOf(
                "settings put system pointer_speed 0",
                "settings put secure long_press_timeout 400",
                "settings put secure multi_press_timeout 300",
                "settings put system high_touch_sensitivity 0",
                "settings put system high_touch_sensitivity_enable 0",
                "settings put system high_touch_sensitivity_enabled 0",
                "settings put system touch_sensitivity 0",
                "settings put system touch_sensitivity_mode 0",
                touchSweep(false),
            )
        }
        val cmds = mutableListOf(
            "settings put secure long_press_timeout 100",
            "settings put secure multi_press_timeout 50",
            "settings put system high_touch_sensitivity 1",
            "settings put system high_touch_sensitivity_enable 1",
            "settings put system high_touch_sensitivity_enabled 1",
            "settings put system touch_sensitivity 2",
            "settings put system touch_sensitivity_mode 1",
            "settings put global block_untrusted_touches 0",
            "settings put system peak_refresh_rate 1000",
            "settings put system min_refresh_rate 1000",
            "settings put secure refresh_rate_mode 2",
            "settings put global low_power 0 || true",
            "settings put global low_power_sticky 0 || true",
            touchSweep(true),
        )
        if (level == "max") {
            cmds += animCommands("0")
            cmds += "cmd power set-adaptive-power-saver-enabled false || true"
            games().take(8).forEach { pkg ->
                cmds += "cmd game mode performance $pkg || true"
            }
        }
        cmds += "echo long=\$(settings get secure long_press_timeout) multi=\$(settings get secure multi_press_timeout) sens=\$(settings get system high_touch_sensitivity) hz=\$(settings get system peak_refresh_rate)"
        return cmds
    }

    private fun touchSweep(on: Boolean): String {
        val flag = if (on) "1" else "0"
        val rate = if (on) "480" else "120"
        val script = """
            flag=$flag
            rate=$rate
            hit=0
            for p in /proc/touchpanel/game_switch /proc/touchpanel/game_mode /proc/touchpanel/report_rate_switch /sys/class/touch/touch_dev/game_mode /sys/class/touch/touch_dev/touch_game_mode /sys/devices/virtual/touch/touch_dev/game_mode; do
              if [ -e "${'$'}p" ]; then
                echo visto ${'$'}p
                if [ -w "${'$'}p" ]; then echo ${'$'}flag > "${'$'}p" && echo escrito ${'$'}p=${'$'}flag && hit=1 || echo negado ${'$'}p; else echo sem_escrita ${'$'}p; fi
              fi
            done
            if [ -w /proc/touchpanel/report_rate ]; then echo ${'$'}rate > /proc/touchpanel/report_rate && echo escrito report_rate=${'$'}rate && hit=1; fi
            if [ "${'$'}flag" = 1 ] && [ -w /proc/touchpanel/smooth_level ]; then echo 0 > /proc/touchpanel/smooth_level && echo escrito smooth_level=0 && hit=1; fi
            if [ -w /sys/class/sec/tsp/cmd ]; then
              if [ "${'$'}flag" = 1 ]; then echo glove_mode,1 > /sys/class/sec/tsp/cmd && echo escrito glove_mode; echo set_touch_mode,1 > /sys/class/sec/tsp/cmd && echo escrito set_touch_mode; else echo glove_mode,0 > /sys/class/sec/tsp/cmd; echo set_touch_mode,0 > /sys/class/sec/tsp/cmd; fi
              hit=1
            fi
            if [ "${'$'}hit" = 0 ] && [ "${'$'}flag" = 1 ] && command -v su >/dev/null 2>&1 && command -v timeout >/dev/null 2>&1; then
              timeout 2 su -c 'echo 1 > /proc/touchpanel/game_switch' && echo su_game_switch || echo su_nao_aplicou
            fi
        """.trimIndent()
        return "sh -c ${shQuote(script)} || true"
    }

    private fun shQuote(text: String): String = "'" + text.replace("'", "'\\''") + "'"

    fun setAnim(scale: String): ExecResult {
        if (scale !in setOf("0", "0.5", "1", "1.5")) return ExecResult(-1, "", "Escala inválida")
        animScale = scale
        return runCmds(animCommands(scale))
    }

    fun setBrightness(value: Int): ExecResult {
        brightness = value
        return runCmds(
            listOf(
                "settings put system screen_brightness_mode 0",
                "settings put system screen_brightness $brightness",
            ),
        )
    }

    fun setDnd(on: Boolean): ExecResult =
        runCmds(listOf("settings put global zen_mode ${if (on) 2 else 0}"))

    fun clearRam(): ExecResult = runCmds(listOf("am kill-all"))

    fun trimCaches(): ExecResult = runCmds(listOf("pm trim-caches 64G"))

    fun forceStop(pkg: String): ExecResult {
        if (!safePkg(pkg)) return ExecResult(-1, "", "Pacote inválido")
        return runCmds(listOf("am force-stop $pkg"))
    }

    fun setBattery(pkg: String, restricted: Boolean): ExecResult {
        if (!safePkg(pkg)) return ExecResult(-1, "", "Pacote inválido")
        val cmds = if (restricted) {
            listOf(
                "cmd appops set $pkg RUN_IN_BACKGROUND ignore",
                "cmd appops set $pkg RUN_ANY_IN_BACKGROUND ignore",
                "dumpsys deviceidle whitelist -$pkg",
            )
        } else {
            listOf(
                "cmd appops set $pkg RUN_IN_BACKGROUND allow",
                "cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow",
                "dumpsys deviceidle whitelist +$pkg",
            )
        }
        val result = runCmds(cmds)
        if (result.ok) prefs.edit().putBoolean("bat_$pkg", restricted).apply()
        return result
    }

    fun setAutostart(pkg: String, blocked: Boolean): ExecResult {
        if (!safePkg(pkg)) return ExecResult(-1, "", "Pacote inválido")
        val mode = if (blocked) "ignore" else "allow"
        val result = runCmds(
            listOf(
                "cmd appops set $pkg RUN_IN_BACKGROUND $mode",
                "cmd appops set $pkg RUN_ANY_IN_BACKGROUND $mode",
            ),
        )
        if (result.ok) prefs.edit().putBoolean("auto_$pkg", blocked).apply()
        return result
    }

    fun grant(pkg: String, perm: String, grant: Boolean): ExecResult {
        if (!safePkg(pkg)) return ExecResult(-1, "", "Pacote inválido")
        if (!perm.matches(Regex("^android\\.permission\\.[A-Z0-9_]+$"))) {
            return ExecResult(-1, "", "Permissão inválida")
        }
        val verb = if (grant) "grant" else "revoke"
        return runCmds(listOf("pm $verb $pkg $perm"))
    }

    fun setNight(on: Boolean): ExecResult =
        runCmds(listOf(if (on) "cmd uimode night yes" else "cmd uimode night no"))

    fun setNetwork(pkg: String, blocked: Boolean): ExecResult {
        if (!safePkg(pkg)) return ExecResult(-1, "", "Pacote inválido")
        val uid = runCatching {
            context.packageManager.getApplicationInfo(pkg, 0).uid
        }.getOrElse { return ExecResult(-1, "", "UID não encontrado") }
        val id = exec("id")
        if (!id.ok) return id
        return if (id.out.contains("uid=0")) {
            val line = if (blocked) {
                "iptables -C OUTPUT -m owner --uid-owner $uid -j DROP || iptables -I OUTPUT -m owner --uid-owner $uid -j DROP"
            } else {
                "iptables -D OUTPUT -m owner --uid-owner $uid -j DROP"
            }
            runCmds(listOf(line))
        } else {
            val rule = if (blocked) "deny" else "allow"
            runCmds(listOf("cmd connectivity firewall set-uid-rule $uid $rule"))
        }
    }

    fun hideDev(hide: Boolean): ExecResult = if (hide) {
        runCmds(
            listOf(
                "settings put global development_settings_enabled 0",
                "settings put global adb_enabled 0",
                "settings put global adb_wifi_enabled 0",
            ),
        )
    } else {
        runCmds(
            listOf(
                "settings put global development_settings_enabled 1",
                "settings put global adb_enabled 1",
            ),
        )
    }

    fun readGovernor(): ExecResult =
        exec("cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor")

    fun setGovernor(gov: String): ExecResult {
        if (!gov.matches(Regex("^[a-z0-9_]+$"))) return ExecResult(-1, "", "Governor inválido")
        return exec(
            "for p in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do echo $gov > \"\$p\" || exit 1; done",
        )
    }

    fun runUserCommand(line: String): ExecResult {
        val cmd = line.trim()
        if (cmd.isEmpty() || cmd.length > 400) return ExecResult(-1, "", "Comando vazio ou longo demais")
        if (cmd.contains('\n') || cmd.contains('\r')) return ExecResult(-1, "", "Uma linha apenas")
        return exec(cmd)
    }

    fun exportJson(): String {
        val games = JSONArray()
        games().forEach { games.put(it) }
        return JSONObject()
            .put("fps", fpsEnabled)
            .put("autoGame", autoGame)
            .put("restoreOnExit", restoreOnExit)
            .put("startOnBoot", startOnBoot)
            .put("brightness", brightness)
            .put("anim", animScale)
            .put("games", games)
            .put("includeHz", includeHz)
            .put("includeTouch", includeTouch)
            .put("includeAnim", includeAnim)
            .put("includeDnd", includeDnd)
            .put("includeKill", includeKill)
            .put("includeCache", includeCache)
            .put("lockBrightness", lockBrightnessOnPrepare)
            .toString(2)
    }

    fun importJson(raw: String): String = runCatching {
        val o = JSONObject(raw)
        prefs.edit()
            .putBoolean(KEY_FPS, o.optBoolean("fps", fpsEnabled))
            .putBoolean(KEY_AUTO_GAME, o.optBoolean("autoGame", autoGame))
            .putBoolean(KEY_RESTORE, o.optBoolean("restoreOnExit", restoreOnExit))
            .putBoolean(KEY_BOOT, o.optBoolean("startOnBoot", startOnBoot))
            .putInt(KEY_BRI, o.optInt("brightness", brightness))
            .putString(KEY_ANIM, o.optString("anim", animScale))
            .putBoolean(KEY_INC_HZ, o.optBoolean("includeHz", includeHz))
            .putBoolean(KEY_INC_TOUCH, o.optBoolean("includeTouch", includeTouch))
            .putBoolean(KEY_INC_ANIM, o.optBoolean("includeAnim", includeAnim))
            .putBoolean(KEY_INC_DND, o.optBoolean("includeDnd", includeDnd))
            .putBoolean(KEY_INC_KILL, o.optBoolean("includeKill", includeKill))
            .putBoolean(KEY_INC_CACHE, o.optBoolean("includeCache", includeCache))
            .putBoolean(KEY_INC_BRI, o.optBoolean("lockBrightness", lockBrightnessOnPrepare))
            .apply()
        if (o.has("games")) {
            val arr = o.getJSONArray("games")
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val pkg = arr.getString(i)
                if (safePkg(pkg)) set.add(pkg)
            }
            prefs.edit().putStringSet(KEY_GAMES, set).apply()
        }
        "Preferências importadas. Isso não reaplica o sistema sozinho."
    }.getOrElse { "JSON inválido: ${it.message}" }

    fun onGameTick() {
        if (!autoGame || !shellReady()) return
        val fg = foregroundPackage() ?: return
        val inGame = fg in games()
        if (inGame && !gameSession) {
            if (!fpsEnabled) {
                saveSnapshot()
                val result = runCmds(fpsCommands())
                if (result.ok) {
                    sessionOwnsRestore = true
                    gameSession = true
                }
            } else {
                sessionOwnsRestore = false
                gameSession = true
            }
        } else if (!inGame && gameSession) {
            if (restoreOnExit && sessionOwnsRestore) restoreSnapshot()
            gameSession = false
            sessionOwnsRestore = false
        }
    }

    private fun saveSnapshot() {
        if (prefs.getBoolean(KEY_HAS_SNAP, false)) return
        val result = exec(
            "echo peak=\$(settings get system peak_refresh_rate); " +
                "echo min=\$(settings get system min_refresh_rate); " +
                "echo win=\$(settings get global window_animation_scale); " +
                "echo tra=\$(settings get global transition_animation_scale); " +
                "echo ani=\$(settings get global animator_duration_scale); " +
                "echo zen=\$(settings get global zen_mode)",
        )
        if (result.out.isBlank()) return
        prefs.edit().putString(KEY_SNAP, result.out).putBoolean(KEY_HAS_SNAP, true).apply()
    }

    fun restoreSnapshot(): ExecResult {
        val map = parseSnap(prefs.getString(KEY_SNAP, null))
        fun value(key: String, fallback: String): String = sanitizeSetting(map[key] ?: fallback)
        val result = runCmds(
            listOf(
                "settings put system peak_refresh_rate ${value("peak", "120")}",
                "settings put system min_refresh_rate ${value("min", "60")}",
                "settings put global window_animation_scale ${value("win", "1")}",
                "settings put global transition_animation_scale ${value("tra", "1")}",
                "settings put global animator_duration_scale ${value("ani", "1")}",
                "settings put global zen_mode ${value("zen", "0")}",
            ) + touchCommands(false),
        )
        if (result.ok) prefs.edit().remove(KEY_SNAP).putBoolean(KEY_HAS_SNAP, false).apply()
        return result
    }

    private fun parseSnap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.lineSequence().mapNotNull { line ->
            val i = line.indexOf('=')
            if (i <= 0) null else line.substring(0, i).trim() to line.substring(i + 1).trim()
        }.toMap()
    }

    private fun sanitizeSetting(value: String): String {
        val t = value.trim()
        if (t.isEmpty() || t == "null") return "0"
        return if (t.matches(Regex("^[0-9]+(\\.[0-9]+)?$"))) t else "0"
    }

    fun openUsageAccess() {
        context.startActivity(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun openOverlaySettings() {
        context.startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun openBatterySettings() {
        context.startActivity(
            Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun readFrameStats(pkg: String): ExecResult {
        if (!safePkg(pkg)) return ExecResult(-1, "", "Pacote inválido")
        val raw = exec("dumpsys gfxinfo $pkg")
        if (!raw.ok) return raw
        val line = raw.out.lineSequence().firstOrNull {
            it.contains("Total frames rendered", true) || it.contains("Janky frames", true)
        }
        return ExecResult(0, line ?: raw.out.take(500), "")
    }

    fun appStats(pkg: String): ExecResult {
        if (!safePkg(pkg)) return ExecResult(-1, "", "Pacote inválido")
        return exec(
            "echo '== mem =='; dumpsys meminfo $pkg | head -n 14; " +
                "echo '== cpu =='; dumpsys cpuinfo | grep -F '$pkg' | head -n 6; " +
                "echo '== frames =='; dumpsys gfxinfo $pkg | grep -E 'Total frames|Janky frames' | head -n 6",
        )
    }

    private fun normalizeHost(raw: String): String? {
        val host = raw.trim().ifBlank { "127.0.0.1" }
        return if (host.matches(Regex("""^(localhost|\d{1,3}(\.\d{1,3}){3})$"""))) host else null
    }

    private fun localIpv4(): String? {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val props = cm.getLinkProperties(cm.activeNetwork) ?: return null
        return props.linkAddresses
            .mapNotNull { it.address }
            .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress
    }

    fun canOverlay(): Boolean = Settings.canDrawOverlays(context)

    companion object {
        const val PREFS = "aether_tune"
        const val REQ_PERMISSION = 1
        private const val KEY_FPS = "fps"
        private const val KEY_AUTO_GAME = "auto_game"
        private const val KEY_RESTORE = "restore_exit"
        private const val KEY_BOOT = "boot"
        private const val KEY_OVERLAY = "overlay"
        private const val KEY_INC_HZ = "inc_hz"
        private const val KEY_INC_TOUCH = "inc_touch"
        private const val KEY_INC_ANIM = "inc_anim"
        private const val KEY_INC_DND = "inc_dnd"
        private const val KEY_INC_KILL = "inc_kill"
        private const val KEY_INC_CACHE = "inc_cache"
        private const val KEY_INC_BRI = "inc_bri"
        private const val KEY_BRI = "brightness"
        private const val KEY_ANIM = "anim"
        private const val KEY_MOTION = "ui_motion"
        private const val KEY_GAMES = "games"
        private const val KEY_SESSION = "game_session"
        private const val KEY_OWNS = "session_owns"
        private const val KEY_SNAP = "snap"
        private const val KEY_HAS_SNAP = "has_snap"
        private const val KEY_CONNECT_PORT = "connect_port"
        private const val KEY_PAIR_PORT = "pair_port"
        private const val KEY_HOST = "adb_host"
    }
}

private fun safePkg(pkg: String): Boolean =
    pkg.matches(Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$"))
