# Supplied APK analysis notes

Archive inspected: `app-release.apk` (25,817,761 bytes; 808 ZIP entries).

Native library names observed in both arm64-v8a and armeabi-v7a:
- libgamespace_core.so
- libgamespace_daemon.so
- libgamespace_touch.so
- libgamespace_zygisk.so
- libzkm_engine.so
- libzkmintegrity.so

Feature/UI strings observed include:
- UI modes: Explore, Handheld, Gamepad
- In-game panel styles: Energy Cube, X Mode, Compact, Nostalgia
- FPS/CPU/GPU/RAM telemetry, CPU/GPU plans, refresh rate, brightness
- Crosshair settings, DND, overlay, touch sensitivity
- Macro recording/playback, recordings, screenshot/screen recording
- Gamepad and keyboard/mouse mapping, AI Trigger, screen extraction
- Game sessions and performance profiles

Strings also show explicit Root/Shizuku/Axeron access paths and multiple root-specific sysfs/procfs nodes. This establishes that not every original function can be assumed to work through Shizuku alone.


## Native exports confirmed by ELF symbol inspection (arm64-v8a)

`libgamespace_core.so` exports JNI methods for `RustCore` CPU update/free, display plan, GPU frequency parsing/table conversion, frame FPS parsing, memory percentage, SurfaceFlinger timestamps, thread snapshots, recording mix/time statistics, and `RustTouchWriter`/`RustTouchCapture` open/heartbeat/snapshot/close operations.

`libgamespace_touch.so` exports JNI methods for `NativeTouchCapture` and `NativeTouchWriter` open/heartbeat/snapshot/close/error. This confirms that the original touch path is a native input-device subsystem, not a normal Android UI preference. Replacing it requires device-specific input access and permissions; Shizuku shell access does not guarantee access to `/dev/input` on retail ROMs.

The SpaceX project now implements read-only system diagnostics through Shizuku where readable. It does not copy or ship the original proprietary native binaries and does not claim parity for the native touch, FPS, macro, integrity, or injection subsystems.


## Resource payload bundled in SpaceX

Selected original APK assets/resources (JSON/XML, audio, fonts, WebP/PNG/JPEG) are copied into `app/src/main/assets/original_gamespace/`. Non-Zygisk native libraries for `arm64-v8a` and `armeabi-v7a` are copied into `app/src/main/jniLibs/`. The Zygisk library is excluded by design. These binaries are preserved as payload only; they are not integrated or invoked by the current Kotlin app.

## Native loader integration update

SpaceX includes an on-demand Kotlin loader for all packaged non-Zygisk shared objects on the active ABI. It loads support libraries first, followed by Game Space core, daemon, touch, engine, and integrity libraries. The app reports linker success/failure per library. JNI methods are not invoked: the ELF export names do not reveal the full JNI descriptors, object lifecycle, or required privileges. Calling them with guessed signatures could crash the process or trigger proprietary integrity/exit behavior.
