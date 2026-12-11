# MINOR v4.0.0 — AI Child-Safety & Digital Wellbeing Platform for Android

**MINOR v4.0.0** (`com.minor.app`, `versionCode = 4`, `versionName = "4.0.0"`) is a native Android child-safety and digital-wellbeing application powered by **100% offline on-device AI** and **crawl-trained multi-layer filtering**.

## Core Modules (All 8 Active & Verified)

1. **Guardian Dashboard & Master Shield**: Live pulsing Master Shield, Child Launcher toggle, real-time module health summary, and Live Protection Feed.
2. **Crawl + ML Adult Website & DNS Filter**:
   - **950,618 root/effective crawled adult domains** (`assets/blocklists/adult_domains.bin`, covering 983,477 crawled adult domains across BlocklistProject, StevenBlack Porn-Only, Sinfonietta, and ChadMayfield lists) stored in a fast SSTable-style sorted byte index.
   - **Crawl-Trained Character N-Gram Naive Bayes Domain Classifier** (`assets/models/crawl_domain_nb.json`, 99.88% held-out precision) catching brand-new zero-day adult mirror domains.
   - **Cloudflare Family DNS (`1.1.1.3` / `1.0.0.3`)** upstream resolver + **Browser URL-Bar Accessibility Shield** (catches adult URLs even when Chrome Secure DNS / DoH is enabled).
3. **YouTube, Instagram, Reels & Shorts In-App Shield**:
   - **Multi-Region On-Device TFLite NSFW Vision Classifier** (`assets/models/nsfw_model.tflite`): Scans Full Screen (Shorts/Reels), Top Video Player Crop (YouTube portrait player), and Center Post Crop (Instagram feed/carousels) every 1.5s + scroll-triggered checks.
   - **Crawl-Trained Multilingual Social & Lexical Engine** (`assets/wordlists/profanity_db.json`, 1,260+ entries): English, Hindi, Telugu, Hinglish, and Tenglish sexual search terms, NSFW hashtags (`#nsfw`, `#onlyfans`, `#18plus`, `#mmsviral`, etc.), and co-occurring softcore markers, with NCERT/CBSE/biology educational safeguards.
   - **Active Navigation Exit + Opaque Shield**: Automatically navigates back (`GLOBAL_ACTION_BACK`) so explicit video/audio stops immediately and displays the full-screen MINOR Protection Shield.
4. **Eye Care (`< 30 cm` Distance Guard)**: Calibration-free front-camera focal/FOV optics + ML Kit face geometry warning with top banner and gentle vibration whenever the phone is held closer than 30 cm, plus optional ruler fine-tuning.
5. **Ear Care (Persistent Safe Volume Guard)**: Background `EarCareMonitor` across YouTube, Instagram, Spotify, and games with automatic safe-volume ceiling (default 65%) and listening-break alerts.
6. **Screen Time & Per-App Daily Limits**: UsageStats foreground tracking, per-app daily minute limits enforced automatically, and overall daily screen-time allowance.
7. **Security & Intruder Protection**: One-tap Device Admin activation, lockscreen wrong-PIN intruder detection, and MINOR Guardian wrong-PIN logging.
8. **Kid-Safe Launcher & Salted Guardian PIN**: PBKDF2-HMAC-SHA256 salted PIN gate (`GuardianStore` / `PinCrypto`), curated Child Launcher (`MinorLauncherActivity`), and interactive first-run Permission Checklist.

## Verified Toolchain & Build Commands

- **JDK**: 17 (Temurin / OpenJDK 17)
- **Android SDK**: `compileSdk = 34`, `targetSdk = 34`, `minSdk = 26`, `build-tools;34.0.0`
- **Gradle / AGP / Kotlin**: Gradle `8.9`, Android Gradle Plugin `8.5.2`, Kotlin `2.0.20`, Compose BOM `2024.09.03`

```sh
# 1. Point to Android SDK (or set ANDROID_HOME)
echo "sdk.dir=/path/to/android-sdk" > local.properties

# 2. Run standalone Java/Python/Node core verification suite (~40,000+ assertions & fuzz checks)
python3 scripts/run_core_tests.py

# 3. Build production-signed release APK
./gradlew assembleRelease --no-daemon
# Output: app/build/outputs/apk/release/app-release.apk
```
