# DeedFill — Registered Deed to Bihar Bhumi Auto-Fill

Android app built with Kotlin, Jetpack Compose, and Firebase that extracts data from registered deed PDFs or photos (English / Hindi) and auto-fills the **Bihar Bhumi Online Mutation (`biharbhumi.bihar.gov.in`)** form tab by tab inside a built-in browser.

---

## Direct APK Download

[![Download DeedFill APK](https://img.shields.io/badge/Download-DeedFill%20APK-0D5C54?style=for-the-badge&logo=android&logoColor=white)](.build-outputs/app-debug.apk?raw=true)

- **Direct APK Download (latest built file in repo):** [Download DeedFill.apk](.build-outputs/app-debug.apk?raw=true)
- **Direct APK Download (GitHub Release — auto-updated by GitHub Actions):**
  `https://github.com/<USERNAME>/<REPO>/releases/latest/download/DeedFill.apk`
  *(After pushing to GitHub, replace `<USERNAME>/<REPO>` with your GitHub username and repository name to share a permanent one-click release link.)*
- **Web Page (GitHub Pages):** Ready inside `docs/index.html` — enable **Settings → Pages → Source: Deploy from a branch → Branch: `main` / Folder: `/docs`** to publish your live download website at `https://<USERNAME>.github.io/<REPO>/`.

### How to Install on Android
1. Tap the **Download DeedFill APK** button above on your phone.
2. Open the downloaded `.apk` file from your Downloads notification or file manager.
3. If prompted, allow **Install unknown apps** for your browser / file manager.
4. Tap **Install** and open **DeedFill**.

---

## Features

- **Deed Upload (PDF / Photos):** Select a registered deed PDF or up to 6 photos using the Android Photo Picker / Document Picker (no broad storage permissions required).
- **AI Extraction (English, Hindi & Hinglish):** Powered by Firebase AI Logic to extract 36+ structured fields including deed/registration details, buyer/seller names, relations, mobile/email, plot/khata numbers, boundaries, and amounts.
- **Bihar Bhumi 5-Tab Auto-Fill Browser:** Tuned for `biharbhumi.bihar.gov.in` (`Applicant Details`, `Plot Details`, `Buyer Details`, `Seller Details`, `Document Details`) with:
  - Desktop view toggle & pinch-to-zoom
  - Session cookie support for logged-in portal sessions
  - **Only Empty** mode enabled by default (protects your already logged-in Email & Mobile)
  - Automatic `Same as Present` checkbox ticking
  - Quick-Copy bottom sheet for one-tap manual pasting
  - Built-in 5-tab **Demo Mirror** for offline testing
- **Per-User Cloud Vault:** Saved deeds and custom website field-mapping templates are stored in Firebase Firestore behind Google Sign-In.

---

## Automated APK Builds (GitHub Actions)

Every push to `main` (or manual run from the **Actions** tab) triggers `.github/workflows/build-apk.yml`, which:
1. Restores `debug.keystore` (matching the Firebase SHA-1 fingerprint for Google Sign-In).
2. Builds `DeedFill.apk` using `./gradlew assembleDebug`.
3. Uploads the APK as an Actions artifact and publishes it to the **`latest` GitHub Release** for direct one-click downloads.

> **Note:** Make sure **Actions → General → Workflow permissions → Read and write permissions** is enabled in your GitHub repository settings so the workflow can publish the Release APK.

## Local Build

```bash
chmod +x gradlew
./gradlew assembleDebug
```

The generated APK will be at `app/build/outputs/apk/debug/app-debug.apk`.
