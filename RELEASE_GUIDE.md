# GitHub Release & Downloader Code Setup

Follow these steps to publish **SubBoost TV** on GitHub and install it via **Downloader** on your TV:

1. **Publish from GitHub Desktop (or git push):**
   - Open this folder in **GitHub Desktop** and click **Publish repository** (make sure it is **Public** so Downloader can fetch the APK without login).
   - GitHub Actions (`.github/workflows/build-and-release.yml`) automatically runs unit tests, builds `subboost-tv-latest.apk`, and publishes it to **Releases** (`latest`) within ~2 minutes.

2. **Get your direct GitHub APK link:**
   ```text
   https://github.com/<OWNER>/<REPO>/releases/latest/download/subboost-tv-latest.apk
   ```

3. **Generate your short numeric Downloader Code:**
   - Open [https://go.aftvnews.com](https://go.aftvnews.com)
   - Paste your `https://github.com/<OWNER>/<REPO>/releases/latest/download/subboost-tv-latest.apk` link
   - Copy the generated numeric code (e.g. `123456`) and enter it into **Downloader** on your TV!

4. *(Optional)* Update `<YOUR_AFTVNEWS_CODE>` and `<OWNER>/<REPO>` in `README.md` and `README.ru.md`, then commit & push in GitHub Desktop.
