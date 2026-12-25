# Nabiul Mail

**Nabiul Mail** is a modern, colorful Android app built with **Kotlin** & **Jetpack Compose (Material 3)** for creating and managing unlimited `@nabiul.in` email addresses powered by Cloudflare Workers & Email Routing.

## Features
- **1-Click Unlimited Emails:** Instantly generate random or custom `@nabiul.in` addresses (`anything@nabiul.in`).
- **Smart OTP Extractor:** Automatically detects 4–8 digit verification codes and provides a 1-tap **Copy OTP** pill.
- **Multi-Mailbox Switcher:** Save and switch between all your created `@nabiul.in` inboxes in one tap.
- **Auto-Refresh Inbox:** Polls for new emails & OTPs every 10 seconds with pull-to-refresh support.
- **Rich Email Reader:** View HTML emails cleanly or switch to plain text, copy body, or delete messages.
- **Admin Console:** Connect with your admin password to inspect and manage all `@nabiul.in` addresses on the server.
- **Themes:** Colorful, Light, and Dark Material 3 themes.

## Backend & Web App
- **Backend API:** `https://nabiul-temp-mail-api.nabiulwap.workers.dev`
- **Web App:** `https://nabiul-mail.pages.dev` (and `https://mail.nabiul.in`)

## Build APK
Every push to `main` automatically builds `app-debug.apk` via GitHub Actions (`.github/workflows/android-build.yml`). You can download the ready-to-install APK from the **Actions** tab.
