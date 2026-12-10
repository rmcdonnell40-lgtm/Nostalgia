# Nostalgia Android test

This branch packages the existing V25 browser player and its separated assets into a landscape Android WebView application. No native VLC/Media3 playback engine has been integrated yet. Device WebView codec support applies; HTTPS streaming is supported subject to stream CORS and codec support. Cleartext HTTP is disabled. The app uses the system file picker, no broad storage permissions. TV launcher entry is included, but TV remote navigation and playback require device testing.

GitHub Actions builds a debug-signed APK from this branch and stores it as a downloadable artifact. This is a sideload/testing build, not a Play Store release. Future debug builds may have different signing keys and require uninstalling the old test build. The main web branch is unchanged.
