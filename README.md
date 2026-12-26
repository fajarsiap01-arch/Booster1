# SpaceX — Adaptive Shizuku Android project

Android target range: Android 10 through Android 17 (API 29+). The app detects the runtime Android release, API level, primary ABI, display refresh rate, and availability of selected platform capabilities, then reports a compatibility profile.

## Build on GitHub
1. Create a GitHub repository and upload the contents of this ZIP.
2. Open Actions and run **Build SpaceX APK**, or push to `main`.
3. Download `SpaceX-debug-apk` from the workflow run.

## Shizuku setup
1. Install Shizuku from its official distribution.
2. Start its service using Wireless debugging or a supported root start method.
3. Open SpaceX, tap Connect, and grant permission.

## Implemented in this starter
- Adaptive runtime profile detection (Android/API, ABI, refresh rate, selected platform capability flags).
- Shizuku binder and permission status.
- Installed app list, search, and launch.
- Android Game Mode command invocation through Shizuku.
- On-demand live diagnostics through Shizuku: online CPU cores, readable CPU frequency, memory totals, battery state, thermal service output, and readable GPU frequency nodes.
- Dark SpaceX dashboard and original panel-name selectors.
- Android settings shortcuts.
- Working screen-center crosshair overlay using Android `TYPE_APPLICATION_OVERLAY` (requires user-granted overlay permission).
- Working floating SpaceX status label overlay; it does not report game FPS.

## Important compatibility note
`minSdk=29` enables installation on Android 10 and later. The current build compiles against Android SDK 35; that does not prevent installation on later Android versions, but APIs introduced after SDK 35 are not directly referenced. Android 16/17 compatibility is best-effort runtime compatibility, not certification on every vendor ROM.

This remains a clean-room starter, not a 1:1 clone of the supplied APK. The original native daemon, Zygisk hooks, kernel touch driver, macro engine, native game-FPS telemetry, CPU/GPU tuning engine, AI Trigger and integrity engine are not reproduced here. The screen-center crosshair and floating status label are independent Android overlays, not the original native implementations. The added diagnostics read only values exposed by Android/procfs/sysfs to the Shizuku shell; unavailable nodes are omitted and no performance values are fabricated. Do not mistake the independent Android overlays for the original native game overlay engine. Shizuku cannot grant kernel/root capabilities that the device does not expose to its shell UID.

No device testing or successful APK compilation is claimed by this archive.


## Original Game Space payload included

This bundle now carries selected original resources extracted from the user-provided APK under `app/src/main/assets/original_gamespace/` (audio, fonts, images, JSON/XML assets). It also packages the original non-Zygisk ARM native libraries under `app/src/main/jniLibs/` for both ABIs where present. `libgamespace_zygisk.so` is deliberately excluded.

**Important:** packaging these files increases bundle/APK size but does not make the original native features operational. The copied `.so` files are not called by SpaceX yet; JNI entry points, initialization, permissions, daemon lifecycle, and Shizuku compatibility still require reverse engineering and implementation. Some original libraries may expect the original app package/signature or privileged environment. Do not treat their presence as a working backend.

## Native library loading integration

The Tools screen now has an on-demand native loader. It selects the ABI packaged by Android and loads these non-Zygisk shared libraries in order: `libandroidx.graphics.path.so`, `libdatastore_shared_counter.so`, `libgamespace_core.so`, `libgamespace_daemon.so`, `libgamespace_touch.so`, `libzkm_engine.so`, and `libzkmintegrity.so`. The loader reports each linker result and caches the result for the process lifetime.

The original `libgamespace_core.so` and `libgamespace_touch.so` export JNI methods under the original package `com.zkmnext.gamespace`. Export names alone do not establish JNI parameter/return descriptors or lifecycle requirements. SpaceX therefore does not call those undocumented methods, start the original daemon, or invoke integrity/exit routines with guessed signatures. The native libraries are loaded, but touch capture/injection, daemon services, macros, FPS/crosshair overlays, performance tuning, AI Trigger, and integrity verification remain inactive until their exact contracts and privilege requirements are reconstructed. Shizuku cannot grant kernel permissions absent from the shell UID.


## AI Trigger (1.4.0)

The AI Trigger now uses bundled Google ML Kit object detection in stream mode. It requests Android MediaProjection permission, captures the screen in a foreground service, and reports detected object labels/confidence in the app. This is a genuine live visual detector, but it is **not** a game-specific enemy model and does not auto-aim, auto-fire, or inject touch events. Android displays the screen-capture consent prompt each time capture starts.

The feature requires the device to download/run the bundled ML Kit model successfully and the user to approve screen capture. OEM screen-capture restrictions and performance may affect detection. Stop the feature from the Tools page to release capture resources.
