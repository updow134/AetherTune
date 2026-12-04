package com.aethertune.optimizer.engine;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.display.DisplayManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.view.Display;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

/** Local device readings that do not need a privileged shell. */
public final class DeviceProbe {
    private static long prevIdle = -1L;
    private static long prevTotal = -1L;
    private static int lastPercent = -1;

    private DeviceProbe() {}

    public static long[] memoryMb(Context context) {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return new long[] {0L, 0L};
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(info);
        return new long[] {info.availMem / (1024L * 1024L), info.totalMem / (1024L * 1024L)};
    }

    public static float refreshRate(Context context) {
        DisplayManager dm = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
        if (dm == null) return 0f;
        Display display = dm.getDisplay(Display.DEFAULT_DISPLAY);
        return display == null ? 0f : display.getRefreshRate();
    }

    public static boolean localStatReadable() {
        return readText("/proc/stat") != null;
    }
    public static int cpuPercent() {
        String text = readText("/proc/stat");
        return text == null ? -1 : consumeStat(text);
    }

    /** Parses a `cat /proc/stat` dump. Keeps the previous counters. */
    public static int consumeStat(String text) {
        if (text == null || text.isEmpty()) return lastPercent;
        String cpu = null;
        for (String line : text.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("cpu ") || trimmed.equals("cpu") || trimmed.startsWith("cpu\t")) {
                cpu = trimmed;
                break;
            }
        }
        if (cpu == null) return lastPercent;
        String[] parts = cpu.split("\\s+");
        if (parts.length < 5) return lastPercent;
        try {
            long idle = Long.parseLong(parts[4]);
            long io = parts.length > 5 ? Long.parseLong(parts[5]) : 0L;
            long total = 0L;
            for (int i = 1; i < parts.length; i++) total += Long.parseLong(parts[i]);
            if (prevTotal >= 0L && total > prevTotal) {
                long dTotal = total - prevTotal;
                long dIdle = (idle + io) - prevIdle;
                int percent = (int) ((dTotal - dIdle) * 100L / dTotal);
                if (percent < 0) percent = 0;
                if (percent > 100) percent = 100;
                lastPercent = percent;
            }
            prevIdle = idle + io;
            prevTotal = total;
            return lastPercent;
        } catch (NumberFormatException ignored) {
            return lastPercent;
        }
    }

    public static int coreCount() {
        int n = Runtime.getRuntime().availableProcessors();
        File dir = new File("/sys/devices/system/cpu");
        File[] cpus = dir.listFiles((d, name) -> name.matches("cpu[0-9]+"));
        if (cpus != null && cpus.length > n) n = cpus.length;
        return Math.max(1, n);
    }

    /** Current frequency of cpu0 in MHz, or -1. */
    public static int cpuFreqMhz() {
        String raw = readText("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq");
        if (raw == null) raw = readText("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_cur_freq");
        if (raw == null) return -1;
        try {
            long khz = Long.parseLong(raw.trim().split("\\s+")[0]);
            return (int) (khz / 1000L);
        } catch (Exception ignored) {
            return -1;
        }
    }

    /** First readable thermal zone, in decidegrees Celsius, or -1. */
    public static int thermalCenti() {
        File root = new File("/sys/class/thermal");
        File[] zones = root.listFiles((d, name) -> name.startsWith("thermal_zone"));
        if (zones == null) return -1;
        for (File zone : zones) {
            String raw = readText(new File(zone, "temp").getAbsolutePath());
            if (raw == null) continue;
            try {
                long value = Long.parseLong(raw.trim().split("\\s+")[0]);
                if (value > 1000) return (int) (value / 10L);
                if (value > 0) return (int) (value * 100L);
            } catch (Exception ignored) {
            }
        }
        return -1;
    }

    public static int batteryPercent(Context context) {
        Intent battery = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery == null) return -1;
        int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        if (level < 0 || scale <= 0) return -1;
        return level * 100 / scale;
    }

    /** Percent, temperature, voltage, signed current and health. Empty if unavailable. */
    public static String batteryLine(Context context) {
        Intent battery = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery == null) return "";
        int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        int temp = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
        int mv = battery.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
        int health = battery.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
        StringBuilder sb = new StringBuilder();
        if (level >= 0 && scale > 0) sb.append(level * 100 / scale).append('%');
        if (temp > 0) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(temp / 10).append('.').append(Math.abs(temp % 10)).append("°C");
        }
        if (mv > 0) {
            if (sb.length() > 0) sb.append(" · ");
            int frac = (mv % 1000) / 10;
            sb.append(mv / 1000).append('.').append(frac < 10 ? "0" : "").append(frac).append(" V");
        }
        BatteryManager bm = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);
        if (bm != null) {
            int ua = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            if (ua != Integer.MIN_VALUE && ua != 0) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(ua / 1000).append(" mA");
            }
        }
        String healthName = healthName(health);
        if (!healthName.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(healthName);
        }
        return sb.toString();
    }

    /** Up to four readable thermal zones: type and whole degrees. */
    public static String thermalLine() {
        File root = new File("/sys/class/thermal");
        File[] zones = root.listFiles((d, name) -> name.startsWith("thermal_zone"));
        if (zones == null) return "";
        java.util.Arrays.sort(zones);
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (File zone : zones) {
            if (shown >= 4) break;
            String type = readText(new File(zone, "type").getAbsolutePath());
            String raw = readText(new File(zone, "temp").getAbsolutePath());
            if (type == null || raw == null) continue;
            String name = type.trim().split("\\s+")[0];
            if (name.isEmpty()) continue;
            try {
                long value = Long.parseLong(raw.trim().split("\\s+")[0]);
                int celsius = value > 1000L ? (int) (value / 1000L) : (int) value;
                if (celsius <= 0 || celsius > 150) continue;
                if (sb.length() > 0) sb.append(" · ");
                sb.append(name).append(' ').append(celsius).append("°C");
                shown++;
            } catch (Exception ignored) {
            }
        }
        return sb.toString();
    }

    private static String healthName(int health) {
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD:
                return "saúde boa";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT:
                return "quente";
            case BatteryManager.BATTERY_HEALTH_DEAD:
                return "morta";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE:
                return "sobretensão";
            case BatteryManager.BATTERY_HEALTH_COLD:
                return "fria";
            default:
                return "";
        }
    }

    /** usedMb, totalMb of internal data storage. */
    public static long[] storageMb() {
        try {
            StatFs fs = new StatFs(Environment.getDataDirectory().getAbsolutePath());
            long total = fs.getTotalBytes() / (1024L * 1024L);
            long free = fs.getAvailableBytes() / (1024L * 1024L);
            return new long[] {Math.max(0L, total - free), total};
        } catch (Exception ignored) {
            return new long[] {0L, 0L};
        }
    }

    public static String model() {
        String maker = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER;
        String model = Build.MODEL == null ? "" : Build.MODEL;
        String text = (maker + " " + model).trim();
        return text.isEmpty() ? "Desconhecido" : text;
    }

    public static String buildId() {
        return Build.DISPLAY == null ? "" : Build.DISPLAY;
    }

    /** Active transport only. No invented signal strength. */
    public static String networkLine(Context context) {
        android.net.ConnectivityManager cm =
                (android.net.ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return "rede indisponível";
        android.net.Network net = cm.getActiveNetwork();
        if (net == null) return "sem rede";
        android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(net);
        if (caps == null) return "rede ativa";
        if (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi conectado";
        if (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)) return "dados móveis ativos";
        if (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)) return "ethernet";
        return "rede ativa";
    }

    public static String androidRelease() {
        return Build.VERSION.RELEASE == null ? "?" : Build.VERSION.RELEASE;
    }

    private static String readText(String path) {
        try (BufferedReader reader = new BufferedReader(new FileReader(path))) {
            StringBuilder out = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                out.append(line).append('\n');
            }
            return out.length() == 0 ? null : out.toString();
        } catch (Exception ignored) {
            return null;
        }
    }
}
