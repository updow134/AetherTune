# AetherTune

Android optimizer for display, touch, memory and per-app control.

`com.aethertune.optimizer` · 1.3.0 · minSdk 24 · targetSdk 36

Privileged actions run through wireless debugging paired inside the app. No external manager is required.

## Features

- Max refresh rate and animation scale
- Touch response profile (panel rate, long-press delay, capacitive gain and kernel game-mode nodes when the device allows writes)
- One-tap prepare for games
- RAM and cache trim
- Per-app battery, autostart, force-stop, permission grant
- Game profiles with optional restore on exit
- Brightness lock, DND, global dark
- Overlay with refresh, RAM and foreground app
- Quick Settings FPS tile
- Foreground watchdog and boot start
- Preference export/import

## Languages

| Part | Language |
|---|---|
| UI, navigation, ViewModel | Kotlin |
| Device probe (memory, display) | Java |
| Tune profiles | Shell |
| Native memory reader | C |

## Build

GitHub Actions (`.github/workflows/android.yml`) produces `app-debug.apk` and an unsigned release APK as the `AetherTune-apk` artifact.

Local:

```bash
./gradlew :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`
