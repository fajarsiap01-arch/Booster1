# Booster1
Android launcher and GameSpace overlay, Java 17, Android SDK 35.

## Build
Upload the CONTENTS of this folder to the repository root, including `.github/workflows/build.yml`. In GitHub Actions run Build APK (or push a commit). Download the `Booster1-debug-apk` artifact. The APK is debug signed. Local build: Gradle 8.9, JDK 17, Android SDK 35: `gradle :app:assembleDebug`.

## Usage
Add an installed app, grant display-over-other-apps permission in settings, configure crosshair, then launch. Tap B to open the overlay; close it to stop the service. The app list includes launchable apps, not only games. Overlay permission is optional. Some games block overlays.

## Limits
This is a partial implementation. Battery and clock are available; FPS, CPU and GPU usage are not implemented. No root activation, CPU/GPU frequency locks, refresh-rate lock, per-game downscaling, or ANGLE texture changes are implemented. The launch splash is a simple fade. No universal support for all games is claimed. Overlay settings are applied when the service starts; stop the overlay before changing crosshair settings. Android may stop the background service. Device testing and Android build have not been performed in this environment.
