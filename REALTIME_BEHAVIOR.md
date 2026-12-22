# Real-Time Runtime Behavior — CampusWire APK

When installed on Android 8.0+ (API 26–35), the APK runs completely standalone with zero API keys required:

1. **Onboarding & Permissions (First Run)**:
   - Lets the user choose preferred regions and languages (stored locally in Jetpack DataStore; no account or login).
   - Requests Android 13+ `POST_NOTIFICATIONS` permission for Breaking News, Policy Alerts, and Daily Digest notifications.

2. **Live Aggregation & Foreground Auto-Refresh**:
   - Seeds 16 curated official HTTPS RSS/Atom feeds (`app/src/main/assets/education_sources.json`) plus the keyless open-source GDELT 2.0 global education index.
   - Fetches in parallel using conditional `ETag` / `If-Modified-Since` headers, strips HTML into concise summaries, filters out non-news noise, classifies topics, clusters duplicates, and labels every story **Verified** or **Unverified** and **Official** or **Independent**.
   - Automatically refreshes every **5 minutes** while the app is open and online (plus instant manual refresh).

3. **Way2News-Style Full-Screen Flip Cards**:
   - Opens directly into a `VerticalPager` with smooth swipe-up card transitions, top hero imagery (or clean institutional fallback in low-bandwidth mode), category chips, region/type/verified filters, instant Room FTS4 offline search, Chrome Custom Tabs **"Read Original"**, Bookmarks, and Share.
   - Includes a top-bar toggle to switch to compact list view anytime.

4. **Out-of-the-Box Local Notifications (No Firebase Needed)**:
   - `NewsSyncWorker` runs periodically in the background (WorkManager, respecting Wi-Fi-only and battery constraints) and posts local Android notifications on the **Breaking News** or **Policy Alerts** channels when new verified stories arrive (respecting quiet hours).
   - `DailyDigestWorker` posts a daily roundup notification at the user's configured digest hour.
   - If you later add your Firebase `google-services.json`, FCM push notifications and Crashlytics activate automatically.

5. **Offline-First Resilience**:
   - Room is the single source of truth; cached stories and bookmarks remain readable offline with an `"Offline mode — Last updated ..."` banner.
   - Unbookmarked stories older than 30 days are archived automatically.
