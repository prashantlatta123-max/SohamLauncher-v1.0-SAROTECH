# Soham Launcher (सोऽहम् लॉन्चर)

**Brand / Company:** SAROTECH  
**Developer:** Prashant Latta (प्रशांत लट्टा)  
**Package:** `com.sarotech.sohamlauncher`  
**Target Size:** Ultra-lightweight (< 3–5 MB R8-optimized APK) • Offline-First • Zero Ads • Zero Trackers

## Key Features
- **Bezel-less Immersive App Drawer:** Pure `#000000` edges melting into OLED/AMOLED bezels, centered pre-softened ambient wallpaper glow with radial vignette mask, frameless floating search, and soft bottom dissolving scroll fade.
- **Unified Aura Glow Icon Engine (Home + Drawer Sync):** Built-in dominant-color radial aura halo + subtle glass rim highlight rendered off-screen and cached (`LruCache` + disk WebP) for smooth, lag-free scrolling.
- **Global & Per-App Customization:** Icon shape (`Circle`, `Squircle`, `Rounded Square`, `Teardrop`, `Pebble`, `Hexagon`, `Original`), size (`70%–130%`), inner scale, icon & backplate opacity, monochrome/saturation filter, external icon pack (`appfilter.xml`) support, auto-fit 2-line labels, per-app rename/size/opacity/glow color, swipe-up secondary app, and one-tap look presets.
- **Universal Offline Search:** Fuzzy & T9 app search, built-in calculator (`450*18`, `15% of 2400`), unit converter (`5km to m`, `80kg to lb`, `37c to f`), `@g` / `@yt` web shortcuts, system shortcuts (`wifi`, `bt`, `battery`), and `.vault` Biometric Private Vault.
- **Personal Custom Widget Studio:** Screen Time card, Sankalpa focus card, Minimal Clock, and Battery Pulse card with customizable corner radius, background opacity, and aura border.
- **4 Inbuilt Aesthetic Wallpapers:** Golden Aura Silk, Cosmic Indigo Breath, Moonlight Glass Mist, and Emerald Shadow Aura (ultra-compact WebP, ~38 KB total).
- **Daily-Driver Polish:** 3-second Breath Focus Gate, Layout Profiles (`Normal`, `Study / Focus`, `Night Zen`), One-Handed Reach, Layout Lock, Double-Tap Lock, Aura Pulse unread dots, Battery-Saver auto-throttling, Crash-Safe Mode, JSON Backup/Restore, and Live Diagnostics.

## Build APK on GitHub Actions
1. Create a new repository on GitHub (e.g., `SohamLauncher`).
2. Extract `SohamLauncher-v1.0-SAROTECH.zip` and upload/push all files inside the `SohamLauncher/` folder to your repository root (so `.github/workflows/build-apk.yml` is at the repo root).
3. Open the **Actions** tab on GitHub — **Build Soham Launcher APK** runs automatically (or click **Run workflow**).
4. Download **SohamLauncher-Release-APK** from the workflow Artifacts and install on Android 8.0+ (Android 12+ ready).
