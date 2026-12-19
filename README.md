# AlgoForge

An offline Android app for learning data structures and algorithms. Read a lesson, step through the algorithm, then practice with a C++ problem and save your notes.

**[Download the latest Android APK](https://github.com/vekariyahetlearner/AlgoForge/releases/latest/download/AlgoForge.apk)** · [Releases and checksums](https://github.com/vekariyahetlearner/AlgoForge/releases) · Android 8.0 or newer

The APK includes the full course and all animation frames. Allow about 600 MB for the download and additional space for installation.

<p>
  <img src="docs/screenshots/redesign/roadmap.png" alt="Study path and progress" width="30%">
  <img src="docs/screenshots/redesign/animation-player.png" alt="Interactive hash lookup lesson" width="30%">
  <img src="docs/screenshots/redesign/code.png" alt="C++ solution viewer" width="30%">
</p>

## Install

1. Open the [APK download](https://github.com/vekariyahetlearner/AlgoForge/releases/latest/download/AlgoForge.apk) on your Android device.
2. Open **AlgoForge.apk** in Downloads. If Android prompts you, allow your browser or file manager to install apps from this source.
3. Tap **Install**. You can turn off that permission afterward.

**Moving from a development build?** Release and debug builds use different signing keys. First use **Progress → Export backup** and save the JSON file in Downloads. Verify that you have the file before uninstalling the debug build. Install the release and restore the file from Progress. Future releases signed with the same key can update in place.

## What’s included

- **110 lessons** with chapter search, illustrations, and saved reading positions.
- **186 animations** with 2,827 recorded frames. Play, pause, change speed, scrub through steps, or zoom in full screen.
- **600 practice problems** with examples, expandable hints, approach comparisons, and C++17 solutions. Open a problem on LeetCode when you want to submit it.
- **Review and progress** with bookmarks, notes, revision plans, practice history, and JSON backup and restore.

The course works without an account or internet connection. LeetCode links open in your browser. Your progress stays on your device unless you export a backup. The bundled C++ implementations have been syntax-checked. Online judge acceptance has not been verified for every solution.

## Build from source

Install JDK 17 and Android SDK 35. Open the project in Android Studio or set `ANDROID_HOME` to your SDK directory and run the following commands.

```sh
git clone https://github.com/vekariyahetlearner/AlgoForge.git
cd AlgoForge
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

On Windows use `gradlew.bat`. The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. The repository includes the generated course assets. No separate content download or Python setup is required.

The app uses Kotlin, Jetpack Compose, Room, and DataStore. See [navigation](NAVIGATION_SPEC.md) and the [Android source](app/src/main/java/com/algoforge/dsa).

## License

The original application code is available under the [MIT License](LICENSE). Bundled educational materials, fonts, and third-party components have separate terms. See [third-party notices](THIRD_PARTY_NOTICES.md).
