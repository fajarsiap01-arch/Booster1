# Game Booster Android — starter project

Java Android app, SDK 35, JDK 17, Android Gradle Plugin 8.7.3. Minimum Android 8.0. Import this directory as a project in Android Studio, install SDK 35, use Gradle 8.9 and build `:app:assembleDebug`. Output: `app/build/outputs/apk/debug/app-debug.apk`. No Gradle wrapper or SDK is bundled. Internet is needed to resolve Gradle dependencies.

## Use
Open app, select a launchable installed app, grant display-over-other-apps permission, configure crosshair, launch. Tap GS for telemetry and close. The overlay may be blocked by some games or Android security policies. Crosshair is a visual overlay, not game integration; use only where permitted. Notification permission may be required for notification visibility on Android 13+.

## Implemented
- App picker and launcher, floating game-space panel, configurable crosshair (size, opacity, color).
- Battery, clock and best-effort system-wide CPU load from /proc/stat. Android may deny access; N/A is expected then.
- Overlay lifecycle cleanup.

## Not implemented / not universal
- Real per-game FPS and GPU utilization: no universal public Android API; displayed as N/A, not fabricated.
- Root activation, CPU/GPU frequency locks, refresh-rate lock, per-game downscale and ANGLE texture quality: not implemented. These depend on device-specific kernel/driver and game support. No root commands or system settings are changed. ANGLE is a graphics translation layer, not a universal texture downscaler. Frequency locks can cause overheating and instability; do not bypass thermal protection.
- Launch animation: standard Android launch transition only, no custom animation.
- Not a game modification or anti-cheat bypass. Overlay compatibility and game rules vary.

## Validation
Source only. Android SDK and Gradle were unavailable in the creation environment; APK build and device tests were not run. Check on a test device before use. No repository was modified.
