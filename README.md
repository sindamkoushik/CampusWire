# CampusWire — Open-Source Android Application

[![Build & Test APK](../../actions/workflows/android-ci.yml/badge.svg)](../../actions/workflows/android-ci.yml)

An offline-first, short-form verified global education news aggregator built with **Kotlin**, **Jetpack Compose (Material 3)**, **MVVM + Hilt**, **Room + FTS4**, **DataStore**, **WorkManager**, **OkHttp/Retrofit**, **Coil**, and **Firebase (FCM + Crashlytics)**.

Works **100% out of the box with zero API keys** using:
- **16+ curated official HTTPS RSS/Atom feeds** (MIT, Stanford, Harvard, Oxford, Cambridge, UNESCO, U.S. Dept. of Education, UK DfE, PIB India Ministry of Education, ETH Zurich, ANU, Education Week, Inside Higher Ed, Times Higher Education, The PIE News, University World News).
- **GDELT Project 2.0 DOC API** — open-source, keyless public global education news index (marked Tier-2 `UNVERIFIED` unless from an official `.edu`/`.ac.uk`/`.gov` domain or corroborated by another source).

---

## Quick Start: Build the APK Directly on GitHub (Zero Keys Required)

1. **Create a new GitHub repository** and push the contents of this folder to `main`:
   ```bash
   git init
   git add .
   git commit -m "Initial commit: CampusWire Android app"
   git branch -M main
   git remote add origin https://github.com/<your-username>/<your-repo>.git
   git push -u origin main
   ```
2. Open the **Actions** tab in your GitHub repository — the **Build & Test CampusWire APK** workflow runs automatically (using Gradle 8.9 + JDK 17; no `gradlew` binary required).
3. When the workflow finishes, click the run and download **`GlobalEducationNews-debug-apk`** under **Artifacts**, unzip it, and install `app-debug.apk` on your Android device (Android 8.0 / API 26+).

---

## Optional GitHub Repository Secrets (No Fake Keys Embedded)

Add any of these under **Settings > Secrets and variables > Actions** only if you want optional extras:

| GitHub Secret | Required? | Purpose |
| :--- | :--- | :--- |
| `NEWS_API_KEY` | Optional | Optional NewsAPI.org key for the FastAPI backend |
| `BACKEND_BASE_URL` | Optional | HTTPS URL of your self-hosted FastAPI proxy (`backend/main.py`) |
| `FEEDBACK_EMAIL` | Optional | Email address for in-app source suggestions (defaults to `editorial@example.org`) |
| `GOOGLE_SERVICES_JSON` | Optional | Base64-encoded `google-services.json` from Firebase Console to enable FCM + Crashlytics |
| `SIGNING_KEYSTORE_BASE64` | Optional | Base64-encoded `.jks` release keystore (also set `SIGNING_KEY_ALIAS`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_PASSWORD`) |

---

## Architecture & Data Flow (`Source -> DB -> UI`)

```
Official RSS/Atom Feeds + Open GDELT 2.0 Index (or Optional FastAPI Backend)
        │  (FeedNetworkClient with ETag / If-Modified-Since, HTTPS-only)
        ▼
RssAtomParser (SAX) & TopicClassifier (strips HTML, 2–3 line summary, filters non-news)
        │
        ▼
DeduplicationEngine (Jaccard title clustering + Tier-1/2/3 cross-verification)
        │
        ▼
Room Database (Canonical Single Source of Truth: articles, articles_fts, sources, bookmarks)
        │  ▲
        │  └── NewsSyncWorker (WorkManager periodic sync, Wi-Fi/battery constraints)
        ▼
ViewModels (StateFlow + DataStore UserPreferences + NetworkMonitor)
        │
        ▼
Jetpack Compose Material 3 UI (Onboarding, Feed, Detail, Bookmarks, Daily Digest, Settings, Submit Source)
```

---

## Local Build & Release Signing (Android Studio)

1. Open the project in **Android Studio Ladybug (2024.2+)** with **JDK 17** and **Android SDK 35**.
2. Copy `local.properties.template` to `local.properties` and set `sdk.dir`.
3. Run **Build > Build Bundle(s) / APK(s) > Build APK(s)** for a debug APK, or **Build > Generate Signed App Bundle or APK** to create a release `.jks` keystore (`>= 25 years` validity).

---

## Coverage & License

- **Coverage Note**: The default seed registry prioritizes official English-language universities, ministries, and accredited education media. Regional and non-English gaps exist; users can suggest official feeds via **Settings > Suggest a Source or Report Correction** or via GitHub Issues.
- **License**: Released under the **MIT License** (`LICENSE`).
