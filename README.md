<div align="center">
  <img src="docs/brand/algoforge.png" width="92" alt="AlgoForge knot">
  <h1>AlgoForge</h1>
  <p><strong>Learn algorithms offline. Watch each step, solve it in C++, and review it later.</strong></p>
  <p>
    <a href="https://github.com/vekariyahetlearner/AlgoForge/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/vekariyahetlearner/AlgoForge?style=flat-square&amp;color=ffd33c&amp;labelColor=191919"></a>
    <img alt="Android 8.0 or newer" src="https://img.shields.io/badge/Android-8.0%2B-9ee4cb?style=flat-square&amp;labelColor=191919">
    <img alt="Kotlin and Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-c9bbff?style=flat-square&amp;labelColor=191919">
    <a href="LICENSE"><img alt="App code under MIT" src="https://img.shields.io/badge/App%20code-MIT-ffad95?style=flat-square&amp;labelColor=191919"></a>
  </p>
  <a href="https://github.com/vekariyahetlearner/AlgoForge/releases/latest/download/AlgoForge.apk"><img src="docs/brand/download-apk.svg" alt="Download the latest signed Android APK" width="214"></a>
  <p>One universal APK · 117 MB · No account required</p>
  <p>
    <a href="#install-or-update">Installation</a> &nbsp;·&nbsp;
    <a href="https://github.com/vekariyahetlearner/AlgoForge/releases/latest">Release notes</a> &nbsp;·&nbsp;
    <a href="#build-from-source">Build from source</a> &nbsp;·&nbsp;
    <a href="https://github.com/vekariyahetlearner/AlgoForge/issues">Report a bug</a>
  </p>
</div>

<p align="center">
  <img src="docs/screenshots/v053/learn.png" width="31%" alt="Study path organized into phases and sections">
  <img src="docs/screenshots/v053/animation.png" width="31%" alt="Hash lookup animation with playback controls and a step-by-step explanation">
  <img src="docs/screenshots/v053/code.png" width="31%" alt="Scrollable C++17 solution with line numbers and syntax highlighting">
</p>

## What's inside

| Lessons | Animations | Practice problems | C++17 solutions |
|:---:|:---:|:---:|:---:|
| **110** | **186** | **600** | **1,567** |

- **Today** picks up where you left off. Start a guided session, tackle a daily challenge, or revisit a problem that's due.
- **Learn** pairs chapters with diagrams and interactive slides. Scrub through an algorithm, zoom in, bookmark an animation, or add a note to a paragraph. Finish a topic with a recap and quiz.
- **Problems** lets you filter by topic, pattern, difficulty and status. Compare approaches, reveal hints and scroll through C++ directly on the problem page. Copy the complete formatted solution without comments.
- **Review** turns solved problems into swipeable flashcards. Recall the pattern, reveal the solution, and schedule another attempt. Automatic reviews adapt to your attempt history.
- **Profile** tracks your streak, weekly goals and activity. Connect LeetCode to see contest ratings and matched solves, or share a progress card.

Choose **Classic**, **Studio** or **Pixel** in Settings. Each theme remembers its appearance mode. Adjust reading size, line spacing and code colors separately.

## Install or update

1. [Download AlgoForge.apk](https://github.com/vekariyahetlearner/AlgoForge/releases/latest/download/AlgoForge.apk) on an Android 8.0 or newer device. The course and all 2,827 animation frames are included.
2. Wait for the download to finish, then open **AlgoForge.apk** from Downloads. If Android asks, allow installation from the app you used to open the file.
3. Tap **Install** or **Update**. You can turn off that source permission afterward.

**Already using a GitHub release?** Update in place to keep your data. Find future versions under **Settings → Check for updates** or on the [releases page](https://github.com/vekariyahetlearner/AlgoForge/releases).

<details>
<summary><strong>Android says “App not installed”</strong></summary>

- Check that you downloaded the APK, have space for installation, and are using the same or a newer version. If the download was interrupted, download it again from [GitHub Releases](https://github.com/vekariyahetlearner/AlgoForge/releases/latest).
- If the device is managed, your organization may restrict installations. Follow the device policy.
- A debug build or a build from another distributor may use a different signing key. Android blocks an in-place update when the keys differ. Check work profiles and cloned apps for another installation.
- **Back up before uninstalling anything.** In Settings, export the JSON backup and verify that the file is saved outside the app. Older backups may contain only practice data. Uninstalling erases local data that your backup does not cover.

If installation still fails, [open an issue](https://github.com/vekariyahetlearner/AlgoForge/issues/new) with the Android version, device model, previous AlgoForge version and exact error. Keep backups and account information private.

</details>

<details>
<summary><strong>Verify the download</strong></summary>

Download [SHA256SUMS.txt](https://github.com/vekariyahetlearner/AlgoForge/releases/latest/download/SHA256SUMS.txt) into the same folder as the APK. On Linux, run `sha256sum -c SHA256SUMS.txt`. On Windows, compare `Get-FileHash .\AlgoForge.apk -Algorithm SHA256` with the published value.

The official signing certificate has this SHA-256 fingerprint.

```text
cd76c42e4c4ffd122255f06626e2452f6ff3e3b865a62ce011f4e4eb8f7b97dd
```

</details>

## Offline use and privacy

Lessons, animations, quizzes, practice and local progress work offline. The app checks GitHub for new releases when connected. Android handles installation after you choose to update.

- **LeetCode** is optional. Signing in syncs profile statistics, submission activity and matched solves. Only matches among the 600 course problems count toward course progress. Sync runs roughly hourly when Android permits and on return from a LeetCode link. Submission days use UTC.
- **ChatGPT** is optional. Preview and edit a prompt based on the current lesson, slide or problem before opening the official ChatGPT Android app. AlgoForge leaves sending the message to you.
- **Backups** include practice records, annotations, quiz progress, sessions and settings. Keep the JSON private. Sign in to LeetCode again on a new device. Older practice backups can still be imported.

## Build from source

Use **JDK 17**, **Android SDK 35** and the included Gradle wrapper. The generated course assets are in the repository.

```sh
git clone --depth 1 https://github.com/vekariyahetlearner/AlgoForge.git
cd AlgoForge
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

On Windows, use `gradlew.bat`. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Use an emulator or a separate device for development because debug and public builds have different signatures.

<details>
<summary><strong>Contributing and release checks</strong></summary>

- Start with the [navigation guide](NAVIGATION_SPEC.md), [Kotlin sources](app/src/main/java/com/algoforge/dsa) and [tests](app/src/test/java/com/algoforge/dsa). Include reproduction steps for bugs and screenshots for visual changes.
- When changing bundled solutions, run `python3 tools/content_compiler/build_clipboard.py` with Pygments and clang-format 21, then `python3 tools/content_compiler/check_clipboard.py` with g++ installed. Include the regenerated clipboard data. Online judge acceptance has not been verified for every solution.
- For a release, run `./gradlew :app:testReleaseUnitTest :app:assembleRelease`. Sign the release APK outside the repository. With Android Build Tools 35.0.0 and `ANDROID_HOME` set, run `tools/verify_release.sh previous.apk candidate.apk` against the previous public release. Test both a fresh install and an in-place upgrade before publishing.

</details>

## License

The original application code is available under the [MIT License](LICENSE). The bundled course, problem statements, slides, fonts and third-party components have separate terms. See [third-party notices](THIRD_PARTY_NOTICES.md).
