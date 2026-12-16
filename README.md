<div align="center">

# SubBoost TV

**Pure, studio-grade subwoofer amplification for Android TV & Google TV.**  
Boost subwoofer power and deep LFE punch across every background app — with zero quality loss.

[![English](https://img.shields.io/badge/lang-English-00E5FF?style=flat-square)](README.md)
[![Русский](https://img.shields.io/badge/lang-Русский-1E293B?style=flat-square)](README.ru.md)
[![Android TV](https://img.shields.io/badge/Android%20TV%20%2F%20Google%20TV-8.0%2B-22C55E?style=flat-square)](#install-via-downloader)
[![Zero Limiter](https://img.shields.io/badge/DSP-Pure%20Linear%20EQ%20Only-38BDF8?style=flat-square)](#why-it-sounds-clean)
[![License: MIT](https://img.shields.io/badge/License-MIT-64748B?style=flat-square)](LICENSE)

</div>

---

## Why It Sounds Clean

Most bass booster apps use limiters, dynamic compressors, or `LoudnessEnhancer` — causing pumping, muddy vocals, and crushed dynamics.

**SubBoost TV** does one thing properly:
- **Pure Linear Pre-EQ Only** — NO limiter, NO multi-band compressor (MBC), NO dynamic gain riding.
- **Bit-Transparent Above Crossover** — Dialogue, vocals, and highs (`> 200 Hz`) stay at **0.0 dB**.
- **System-Wide Background Engine** — Works behind YouTube, Plex, Kodi, IPTV, Netflix (PCM), and music apps.
- **Built for TV Remotes & All Screens** — Native D-pad controls, 60fps frequency curve, adaptive layout for **720p, 1080p, 1440p, 4K & 8K**, plus a built-in **Sine & Sweep Test Tone Generator**.

---

## Install via Downloader

1. Install **Downloader by AFTVnews** from Google Play on your TV.
2. Enable **Unknown Sources** for Downloader in TV Settings (`Apps → Security & Restrictions`).
3. Open **Downloader** and enter your repository's **Downloader Code** or direct GitHub APK link:

```text
Downloader Code:  <YOUR_AFTVNEWS_CODE>
Direct GitHub URL: https://github.com/ncux200/tv-bass-booster/releases/latest/download/subboost-tv-latest.apk
```

4. Install, open **SubBoost TV**, choose a preset (e.g. **Cinema Sub** or **Soundbar + Sub**), and press **OK / Left / Right** on your remote.

> Maintaining this fork? See [RELEASE_GUIDE.md](RELEASE_GUIDE.md) to publish your release and generate your 6-digit Downloader code in 1 minute.

---

## Audio Systems & Setup Notes

| Connection | How SubBoost TV Works | Tip |
| :--- | :--- | :--- |
| **3.5mm / RCA / 2.1 Powered Sub** | Instant full boost out of the box | Set Crossover to `80–90 Hz` |
| **Soundbar + Wireless Sub** | Clean sub-bass extension without midrange mud | Try **Soundbar + Sub** preset (`100 Hz`) |
| **HDMI ARC / eARC / Optical AVR** | Processes decoded **PCM** streams | If set to **Passthrough**, switch TV Digital Audio Out to **PCM** |
| **Bluetooth / USB DAC** | Instant system-wide sub amplification | Adjust static **Headroom Trim** if DAC clips at max volume |

### Optional: Restricted Android 11–15 Google TV Boxes
If your TV firmware blocks Global Output Mix (`Session 0`) for apps like YouTube or Spotify, grant the optional `DUMP` permission once via ADB over Wi-Fi so SubBoost TV can hook every app's private audio stream directly:

```bash
adb shell pm grant app.subboost.tv android.permission.DUMP
```

---

<div align="center">
<sub>Pure acoustic engineering. No ads, no tracking, no dynamic distortion.</sub>
</div>
