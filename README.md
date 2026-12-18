# LockGuard

Modern Material 3 (AMOLED Dark & Light) lock screen anti-tamper utility built with Jetpack Compose, AGP 9.5.3, Gradle 9.9.4, Kotlin 2.2.10, and JDK 21.

## Features
- **Power Off Menu Guard**: Detects system & OEM shutdown dialogs (`AOSP`, `Samsung`, `OnePlus/Oppo/Realme`) while locked and immediately locks the screen.
- **Quick Settings Guard**: Detects Quick Settings tiles & brightness sliders on lock screen, dismisses the shade, and enforces lock with an anti-loop cooldown.
- **Direct Boot Aware**: Syncs preferences to Device Protected Storage so protection works immediately after reboot before first unlock.
- **Floating Pill Dock Navigation**: Fast, smooth 4-tab navigation (`Home`, `Perms`, `Activity`, `Settings`).
- **Launch Permission Checklist**: 1-tap setup sheet for Device Admin, Accessibility Service, OEM Autostart, and Battery Optimization.
- **Zero Trackers**: 100% offline, no analytics, no internet permission.
