# Booster One — Android / root profiles

Open this repository in GitHub and run **Actions → Build APK**. Download the debug APK artifact. Android 8+; Android 15 target compatibility is not device-tested. Source project, not a prebuilt APK.

## Use
1. Install the APK, grant display-over-other-apps permission, add a game.
2. Open **Profile** beside the game and opt in to the desired settings. Root is requested through the installed superuser manager when launching a configured game.
3. Launch the game. Expand GS for telemetry and crosshair. Stop GameSpace to restore settings. If the process was killed or the phone rebooted, open GameSpace settings and tap **Restore previous root settings**. Keep the app installed until restoration succeeds.

## Limitations and recovery
- FPS is estimated from SurfaceFlinger layer presentation timestamps; unsupported or missing layers show N/A. It is not an in-game engine counter. GPU load uses Qualcomm KGSL gpubusy; other drivers may show N/A. CPU uses /proc/stat where permitted.
- CPU/GPU locks use available frequency tables and sysfs bounds, only where writable. Thermal and power management can override them. They may increase heat and battery use; do not disable thermal protection. Stop the session if the phone gets hot. Root settings are journaled before changes; restoration can fail on reboot or driver changes. Use the restore button to retry.
- Refresh settings request the highest mode detected in dumpsys; the system may ignore it. ANGLE requests Android's per-package driver setting only when no existing ANGLE list is present; it requires a compatible installed ANGLE driver and game. This is not a texture-quality switch.
- 75% size uses `wm size` for the duration of the selected game profile. This affects the **whole display**, not just the game; it does not change game textures or guarantee FPS improvement. Some games ignore it. No universal per-game resolution or texture control is available.
- Root support depends on kernel, SELinux, vendor and superuser manager. No SELinux changes, thermal bypass or driver replacement. Not tested on physical hardware. A profile request is not proof the setting was honored.
