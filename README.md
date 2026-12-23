<div align="center">
  <img src="docs/brand/algoforge.png" width="96" alt="AlgoForge logo">
  <h1>AlgoForge</h1>
  <p><strong>Learn algorithms offline. Watch every step, study verified C++17 solutions, and practice in a unified Desktop &amp; Android workspace.</strong></p>

  <p>
    <a href="https://github.com/vekariyahetlearner/AlgoForge/releases/tag/desktop-v0.5.10"><img alt="Desktop release" src="https://img.shields.io/badge/Desktop-v0.5.10-ffd33c?style=for-the-badge&amp;labelColor=18181b"></a>
    <a href="https://github.com/vekariyahetlearner/AlgoForge/releases/latest"><img alt="Android release" src="https://img.shields.io/github/v/release/vekariyahetlearner/AlgoForge?style=for-the-badge&amp;color=9ee4cb&amp;labelColor=18181b&amp;label=Android"></a>
    <a href="https://github.com/vekariyahetlearner/AlgoForge/actions/workflows/ci.yml"><img alt="CI status" src="https://img.shields.io/github/actions/workflow/status/vekariyahetlearner/AlgoForge/ci.yml?style=for-the-badge&amp;label=CI&amp;labelColor=18181b"></a>
    <a href="LICENSE"><img alt="MIT License" src="https://img.shields.io/badge/License-MIT-c9bbff?style=for-the-badge&amp;labelColor=18181b"></a>
  </p>

  <p>
    <img alt="Platforms" src="https://img.shields.io/badge/Platforms-Linux%20x64%20%7C%20Android%208.0%2B-f4f4f5?style=flat-square&amp;labelColor=18181b">
    <img alt="Stack" src="https://img.shields.io/badge/Kotlin%202.0-Compose%20Multiplatform%20%2B%20JCEF-ffad95?style=flat-square&amp;labelColor=18181b">
    <img alt="Offline First" src="https://img.shields.io/badge/Offline%20Course-100%25%20Bundled-9ee4cb?style=flat-square&amp;labelColor=18181b">
  </p>

  <p>
    <a href="#install-or-update"><strong>Install (Linux &amp; Android)</strong></a> &nbsp;·&nbsp;
    <a href="#desktop-workspace">Desktop Features</a> &nbsp;·&nbsp;
    <a href="#screenshots">Screenshots</a> &nbsp;·&nbsp;
    <a href="#build-from-source">Build from Source</a> &nbsp;·&nbsp;
    <a href="https://github.com/vekariyahetlearner/AlgoForge/issues">Report Issue</a>
  </p>
</div>

---

## Course & Library at a Glance

| Bundled Offline Library | Desktop PC App (Linux x64) | Android App (8.0+) | Themes & Study Tools |
| :---: | :---: | :---: | :---: |
| **110** Structured Lessons | Embedded **Chromium** Split Browser | Universal Signed APK (`117 MB`) | **Classic**, **Studio**, **Pixel** |
| **186** Visual Animations | **Multi-Google Account Center** | Automatic Release Updates | Highlighting, Notes & Bookmarks |
| **600** Curated Problems | 3-Column Documentation Reader | Spaced-Repetition Flashcards | JSON Backup & Restore (`v1`/`v2`) |
| **1,567** C++17 Solutions | Keyboard Shortcuts (`Ctrl+B`, `Ctrl+K`) | LeetCode Activity Heatmap | Clean Comment-Free Code Copy |

---

## Screenshots

### Desktop App (Linux PC)

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/desktop/workspace.png" alt="Desktop Today Workspace" /><br/>
      <sub><b>Today Workspace</b> — Streak, daily challenge &amp; quick tools</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/desktop/lesson-reader.png" alt="Desktop 3-Column Lesson Reader" /><br/>
      <sub><b>3-Column Reader</b> — Searchable TOC, code blocks &amp; inspector</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/desktop/account-center.png" alt="Split Browser and Google Account Center" /><br/>
      <sub><b>Split Browser &amp; Google Accounts</b> — Switch accounts across apps</sub>
    </td>
  </tr>
</table>

### Android App

<p align="center">
  <img src="docs/screenshots/v053/learn.png" width="30%" alt="Study path organized into phases and sections" />
  <img src="docs/screenshots/v053/animation.png" width="30%" alt="Step-by-step animation player" />
  <img src="docs/screenshots/v053/code.png" width="30%" alt="C++17 syntax highlighted code viewer" />
</p>

---

## Desktop Workspace

AlgoForge Desktop wraps the entire offline course alongside a persistent **JCEF Chromium split browser** built specifically for problem solving:

- **Unified Split Browser (`Ctrl+B`):** Open LeetCode, ChatGPT, YouTube, or any web page side-by-side with your lesson or problem workspace—drag the divider to resize, open multiple tabs, and close the last tab to dismiss the browser cleanly.
- **Multi-Google Account Center:** Add multiple Google accounts (Personal, Study, Work) once via Chromium (`AddSession`)—they remain signed in across restarts. Switch or sign in directly to **YouTube**, **ChatGPT**, and **LeetCode** with whichever Google account you choose.
- **One-Click Integrations:** Send lesson/problem context directly to **ChatGPT** (in a non-clipped native dialog), launch **YouTube** algorithm walkthroughs, and auto-sync **LeetCode** submissions directly from your browser session.
- **Built for Widescreen Monitors:** 3-column continuous documentation reader with searchable chapter TOC, 2-column problem + solution split layout, command search (`Ctrl+K`), and `Alt+Left` / sidebar navigation.

---

## Install or Update

### Linux Desktop (`desktop-v0.5.10`)

Choose either the **one-command installer** (recommended for Debian/Ubuntu/Mint—upgrades existing versions in place cleanly without GNOME App Center bugs) or the **zero-install portable archive** (works on any Linux distro).

#### Option 1 — Ubuntu / Debian / Linux Mint (Recommended Safe Installer)

```bash
curl -fsSL https://raw.githubusercontent.com/vekariyahetlearner/AlgoForge/main/tools/install-linux.sh | bash
```

Or download [`algoforge_0.5.10-1_amd64.deb`](https://github.com/vekariyahetlearner/AlgoForge/releases/download/desktop-v0.5.10/algoforge_0.5.10-1_amd64.deb) manually and install/upgrade safely in terminal:

```bash
sudo dpkg -i ~/Downloads/algoforge_0.5.10-1_amd64.deb || sudo apt-get install -f -y
```

#### Option 2 — Portable Archive (Any Linux Distro, No `sudo` Required)

1. Download [`AlgoForge-0.5.10-linux-amd64.tar.gz`](https://github.com/vekariyahetlearner/AlgoForge/releases/download/desktop-v0.5.10/AlgoForge-0.5.10-linux-amd64.tar.gz).
2. Extract and run:
   ```bash
   tar -xzf AlgoForge-0.5.10-linux-amd64.tar.gz
   ./AlgoForge/bin/AlgoForge
   ```

<details>
<summary><strong>Troubleshooting Linux installation (“App Center says Already installed” / dependency errors)</strong></summary>

- **Ubuntu App Center says “Already installed” or refuses to update `.deb`:** Ubuntu 24.04+'s Snap App Center often fails to upgrade local `.deb` files by double-clicking. Run the one-line installer or `sudo dpkg -i` command above—it upgrades in place cleanly and preserves all local database progress, settings, and signed-in browser sessions.
- **Ubuntu 22.04 / Debian 12 dependency compatibility:** Our `.deb` uses dual library fallbacks (`libasound2t64 | libasound2`, `libglib2.0-0t64 | libglib2.0-0`, `libpng16-16t64 | libpng16-16`) so it installs on both legacy and newer LTS releases.
- **Launching from terminal:** Once installed via `.deb`, launch from your desktop application menu or run `algoforge` in any terminal.
- **Verify download checksums:** Download [`SHA256SUMS.txt`](https://github.com/vekariyahetlearner/AlgoForge/releases/download/desktop-v0.5.10/SHA256SUMS.txt) and run `sha256sum -c --ignore-missing SHA256SUMS.txt`.

</details>

---

### Android (`v0.5.3`)

<p>
  <a href="https://github.com/vekariyahetlearner/AlgoForge/releases/latest/download/AlgoForge.apk">
    <img src="docs/brand/download-apk.svg" alt="Download the latest signed Android APK" width="214">
  </a>
</p>

1. Download [`AlgoForge.apk`](https://github.com/vekariyahetlearner/AlgoForge/releases/latest/download/AlgoForge.apk) (`117 MB`, universal APK for Android 8.0 / API 26+).
2. Open **AlgoForge.apk** from Downloads and allow installation from that source if prompted.
3. Tap **Install** or **Update** (updating an official GitHub release in place preserves all study progress).

<details>
<summary><strong>Troubleshooting Android (“App not installed” / verification)</strong></summary>

- **Different signing key:** Android rejects in-place upgrades when an existing installation was signed with a debug key or a different certificate. Verify checksums below, or export a JSON backup in **Settings → Backup** before uninstalling an incompatible debug build.
- **Official Android release certificate SHA-256:**
  ```text
  cd76c42e4c4ffd122255f06626e2452f6ff3e3b865a62ce011f4e4eb8f7b97dd
  ```
- **Verify APK integrity:** Download [`SHA256SUMS.txt`](https://github.com/vekariyahetlearner/AlgoForge/releases/latest/download/SHA256SUMS.txt) into the same folder and run `sha256sum -c SHA256SUMS.txt` (Linux) or `Get-FileHash .\AlgoForge.apk -Algorithm SHA256` (Windows PowerShell).

</details>

---

## Core Study Modules

| Module | What it does |
| :--- | :--- |
| **Today** | Resumes your active lesson or session, surfaces a daily coding challenge, and highlights due spaced-repetition items. |
| **Learn** | Interactive chapters paired with vector diagrams, scannable animations, highlighting, notes, and topic recap quizzes. |
| **Problems** | Browse all 600 problems by phase, pattern, difficulty, or status with multiple approaches, hints, complexity breakdowns, and C++17 code. |
| **Review** | Pattern recognition quizzes and swipeable flashcards driven by adaptive spaced repetition from your attempt history. |
| **Profile & Accounts** | Tracks streaks, weekly goals, LeetCode activity heatmap, progress card PNG export, and Multi-Google Browser Accounts. |

---

## Privacy & Offline First

- **100% offline course core:** All 110 lessons, 2,827 animation frames, quizzes, 600 problems, and 1,567 C++17 solutions are bundled inside the app.
- **Local data storage:** Progress, bookmarks, highlights, and notes stay locally on your device (`algoforge.db` / Room SQLite) with full JSON v1/v2 export & restore.
- **Optional external services:**
  - **LeetCode Sync:** Connects only if you sign in or link a public username to sync stats and matched solves.
  - **In-App Chromium / Google Account Center (Desktop):** Persists browser sessions locally (`jcef-cache/profile`); no credentials leave your local Chromium profile.
  - **Update Checks:** Checks GitHub Releases (`UpdateChecker`) only for official releases—Android checks signed `.apk` releases while Desktop checks `desktop-v*` releases independently.

---

## Build from Source

Requires **JDK 17** and **Android SDK 35** (for the Android module). All generated course assets are already committed.

```bash
git clone --depth 1 https://github.com/vekariyahetlearner/AlgoForge.git
cd AlgoForge
```

### Build & Test Desktop (Linux / Compose Multiplatform)

```bash
./gradlew :desktop:test :desktop:packageDeb :desktop:packagePortableTar
bash tools/verify_desktop_release.sh \
  desktop/build/compose/binaries/main/deb/algoforge_*.deb \
  desktop/build/compose/binaries/main/AlgoForge-*.tar.gz
```

Outputs are written to `desktop/build/compose/binaries/main/`.

### Build & Test Android

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Do not install a debug APK over a signed release APK on your personal device (use an emulator or separate test device).

<details>
<summary><strong>Project layout & release verification scripts</strong></summary>

```text
AlgoForge/
├── app/                     # Android Jetpack Compose app (Kotlin + Room + Material 3)
├── desktop/                 # Compose Multiplatform Desktop app (JCEF Chromium + SQLite)
├── docs/                    # Brand assets and Desktop / Android showcase screenshots
├── tools/
│   ├── install-linux.sh     # Safe Debian/Ubuntu/Mint installer & upgrader
│   ├── verify_desktop_release.sh  # Checks .deb scripts, cross-distro Depends & tarball
│   ├── verify_release.sh    # Verifies Android release APK signing cert, ABIs & alignment
│   └── content_compiler/    # Content & C++ formatting verification scripts
└── .github/workflows/ci.yml # Automated Android + Desktop CI checks
```

</details>

---

## License

Application source code is licensed under the [MIT License](LICENSE). Bundled educational content, problem statements, animations, bundled fonts, and third-party libraries (including Compose Multiplatform and JCEF Chromium) retain their respective licenses; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
