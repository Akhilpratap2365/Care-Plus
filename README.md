# Care+ — Android Health, Medicine & Yoga Companion

**Package ID:** `com.careplus.wellness`  
**Stack:** Native Android (Kotlin + Jetpack Compose + Room + ML Kit Offline OCR + Trained Offline Neural Medicine Classifier + Google Health Connect)

## How to Get Your APK from GitHub Actions
1. Create a new private (or public) GitHub repository and push this entire folder to the `main` branch.
2. Open the **Actions** tab on GitHub — the **Build Care+ Android APK & AAB** workflow runs automatically (or click **Run workflow**).
3. Once green, scroll to **Artifacts** and download:
   - **`Care+-APK`** (`Care+-debug.apk`) — install directly on your Android phone for private testing.
   - **`Care+-PlayStore-AAB`** (`Care+-release.aab`) — ready to sign and upload to Google Play Console.
4. *(Optional, same as Music+)*: Add a `DEBUG_KEYSTORE_BASE64` repository secret so future debug APKs update in place without uninstalling.

## Key Features Included
- **Branded Splash Screen** with Care+ logo and fluid wobbly animations (ColorOS 17 / iOS 26 inspired).
- **Shadow Glass UI** (ON by default) with **System Default**, **Dark Mode (Pitch-Black AMOLED)**, and **Light Mode**.
- **100% Offline Camera Medicine Scanner**: Bundled ML Kit OCR + trained offline neural classifier + Indian/Global brand & active salt database. Detects name, usage, form (Tablets/Capsules vs Syrup/Drops/Cream/Inhaler), and auto-tracks tablet stock while skipping stock for syrups.
- **Persistent Non-Swipeable Notifications & Full-Screen Call-Like Alarms**: Works when the app is closed or after phone reboot via `AlarmManager.setAlarmClock()` + `BOOT_COMPLETED`. Supports 1×, 2×, 3×, 4×, custom daily, and **weekly** schedules plus **course duration**.
- **Tap-to-Confirm & Double-Dose Guard**: Stamps exact intake time and prevents accidental double dosing.
- **Direct Home/Menu Prescription Controls**: Quick Add, Pause/Resume toggle, and Remove right from the Home screen.
- **Yoga & Pranayama Timers**: *Anulom Vilom, Kapalbhati, Bhramari, Bhastrika, Surya Namaskar*, 4-7-8 & Box breathing, and 20-20-20 eye break with wobbly breathing orb, chimes, and optional TTS voice cues.
- **Water Tracker (Message Notifications Only)** with `+250 ml` quick action & sleep quiet hours.
- **Google Health Connect** 2-way sync (Hydration, Yoga Exercise, Steps, Sleep, BP, Sugar, Weight, SpO2).
- **Hardware Step Counter**, **Vitals Charts**, **Doctor Visit PDF Export**, **Home Screen Widgets**, **Offline JSON Backup/Restore**, **Senior Large-Text Mode**, and **English / Hindi** toggle.
