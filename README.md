# Video Desk Android – source preview (not an APK)

Android 10+, ARM64. Native Java activity (not Compose yet), Royal Blue/Gold palette, supplied mascot, authorized YouTube links, video formats, original M4A/Opus and MP3, separate stream and processing indicators, Downloads/Video Desk storage, cancel/close, GitHub release update checker and signed APK installation. No persistent service. Preview currently displays title/channel/duration only. Conversion shows activity, not measured percentage/ETA; actual animated mascot and thumbnail still need implementation. Cancellation, library API compatibility, video formats, FFmpeg native dependencies, modern YouTube extractor compatibility and update installation need real device testing. Not compiled in the authoring environment.

## Build and publish (GitHub Actions)

1. Create a public GitHub repository under your own account (needed for anonymous release checks); import the contents of this folder including `.github/workflows/release.yml`. Do not upload personal credentials.
2. Create a permanent signing keystore under your control, e.g. with JDK `keytool -genkeypair -keystore videodesk.jks -alias videodesk -keyalg RSA -keysize 2048 -validity 10000`. Keep the keystore and password backups private. Never commit the file or share its passwords in chat.
3. Configure repository Actions secrets `VD_KEYSTORE_BASE64` (base64 encoding of the keystore), `VD_STORE_PASSWORD`, `VD_KEY_ALIAS`, `VD_KEY_PASSWORD`. Use GitHub's secret entry form. The workflow deliberately fails without a signing key.
4. Run **Build signed Video Desk APK** from Actions; use version code 1 / version name 1.0.0. If the build passes, download VideoDesk.apk from the workflow artifact. No public release is created automatically. Test on an ARM64 Android device.
5. For updates, use the same repository, signing key, application ID and an increasing version code. Release tags are `v1`, `v2`, etc. The app checks the latest public release and verifies package ID, increasing version code and matching certificate before invoking Android's installer. Users must approve installation.

Before any public distribution, resolve dependency licence and corresponding source obligations, verify artwork permissions, check GitHub hosting rules, and test for compatibility. Use only for media you have permission to download and as permitted by the service. This is a source draft, not a released or tested application.

Libraries: https://github.com/yausername/youtubedl-android (see the project and bundled FFmpeg/yt-dlp licence and source obligations); AndroidX Core. Build workflow uses GitHub-hosted Android tooling. No cloud media processing.
