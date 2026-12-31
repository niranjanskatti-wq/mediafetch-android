# MediaFetch APK Downloads

Direct downloads for the latest compiled build (**v1.0.5**):

- **Modern Phones (64-bit ARM — recommended):** [MediaFetch-arm64-v8a.apk](https://github.com/niranjanskatti-wq/mediafetch-android/raw/apk-releases/MediaFetch-arm64-v8a.apk) (~65 MB)
- **Older Phones (32-bit ARM):** [MediaFetch-armeabi-v7a.apk](https://github.com/niranjanskatti-wq/mediafetch-android/raw/apk-releases/MediaFetch-armeabi-v7a.apk) (~59 MB)

### Changelog (v1.0.5)
- Reordered YouTube client strategies to avoid broken `android_vr`/`tv` defaults (`default,-tv,-android_vr` → `android` → `ios` → `default` → `web_safari,web_embedded` → `android` progressive)
- Wipes stale `.part`/fragment files cleanly before each fallback retry (`--no-continue`, `--force-overwrites`, `--concurrent-fragments 1`)
- Progressive-first MP4 format selector for `<=360p` (faster, zero unnecessary merge overhead)
- Auto Nightly `yt-dlp` self-update inside background download workers too
- Preserves core error lines across strategies + tappable **Download Error Details & Copy** dialog on failed Library cards
