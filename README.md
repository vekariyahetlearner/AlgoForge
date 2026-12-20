<img src="docs/brand/algoforge.png" alt="" width="88">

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

1. Open the [0.3.2 APK download](https://github.com/vekariyahetlearner/AlgoForge/releases/download/v0.3.2/AlgoForge.apk) on your Android device.
2. Open **AlgoForge.apk** in Downloads. If Android prompts you, allow your browser or file manager to install apps from this source.
3. Tap **Install**. You can turn off that permission afterward.

**Upgrading from the public 0.1.0 release?** Install directly over the existing app to keep your data.

**Moving from a development build?** Release and debug builds use different signing keys. First use **Profile → Settings → Export backup** and save the JSON file in Downloads. Verify that you have the file before uninstalling the debug build. Only practice records are backed up. Uninstalling removes reading annotations, quiz results and settings. Install the release and restore the file from Settings. Future releases signed with the same key can update in place.

## What’s new in [0.3.2](https://github.com/vekariyahetlearner/AlgoForge/releases/tag/v0.3.2)

- **New app logo & icon** — replaced the generic terminal glyph with a minimalist geometric Tri-Loop / Penrose Knot mark in AlgoForge yellow and ink, with adaptive circle/squircle support and Android 13+ monochrome themed icons.

## Also included from [0.3.1](https://github.com/vekariyahetlearner/AlgoForge/releases/tag/v0.3.1)

- **Today** resumes a lesson, problem or topic quiz. It also shows a daily problem, suggested problems, pending revisions and your current streak.
- **Profile** opens from the top right of Today. Sign in to see your LeetCode name, photo, rank, contest rating and solved totals by difficulty. The weekly goal and study streak track AlgoForge activity. Connected accounts default to LeetCode activity. Switch to Study for local activity.
- **Settings** opens from the gear in Profile. Choose Light, Dark or System, manage LeetCode, set your weekly goal, customize reading and code display, or export and restore practice data. Light is the default. The code viewer keeps its own theme and the original slide artwork stays unchanged.
- **Copy C++** copies the full solution with comments removed and C++17 formatting, even in the collapsed viewer. Lesson code copies omit comments too. The reader retains annotations and diagrams.
- **Ask ChatGPT** opens from the lavender ChatGPT button. Choose a tutoring style, add your question and review the editable prompt. A problem includes its selected example and C++ solution. Hint and Socratic modes omit the code. Lessons use nearby text, and animations use the current and preceding captions. Personal notes and profile details are excluded.
- **Open in ChatGPT** hands the reviewed text directly to the official ChatGPT Android app. If the composer is empty, return and choose **Copy & open**, then paste. This option replaces the clipboard. Both actions require the installed app. AlgoForge does not submit messages or open a browser for this feature.
- **Weekly goals** count active days from Monday. In Settings, choose one to seven days. Log a practice or pattern attempt, mark a chapter complete or finish a topic quiz to earn a day. The streak lasts through today if you studied yesterday.
- **Learn** includes a recap and a two-question quiz for each of 42 topics. Adjust type and spacing, tap a paragraph to highlight sentences or add a note, and bookmark animations. Find these in **Review → Saved reading**.
- **Profile → LeetCode** opens LeetCode sign-in. AlgoForge uses the in-app browser session to read solved problems and requests profile statistics, contest rating and submission days over HTTPS. LeetCode streaks and activity use UTC.
- **Automatic updates** run about hourly when online and on returning to AlgoForge after 15 minutes of stale data. Returning from a LeetCode link opened in AlgoForge triggers an immediate sync, even after a recent refresh. Android may defer background work. Sync checks the full problemset on sign-in, when the solve count changes, once a day and when you tap **Sync now**. Only matches among the 600 course problems count toward course completion.
- **Session expiry** pauses updates until you sign in again. Disconnect cancels scheduled sync and clears the in-app cookies, web storage, profile and matched solves. Your local practice records stay intact.

The JSON backup covers practice records. Reader annotations, chapter completions, quiz scores, resume positions, goals and profile data are stored separately on this device and are lost on uninstall.

## Course content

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

### Updating clipboard examples

After changing bundled code, run `python3 tools/content_compiler/build_clipboard.py` with Pygments and clang-format 21, then `python3 tools/content_compiler/check_clipboard.py` with g++ installed. Include the regenerated clipboard.json with the content update.

## License

The original application code is available under the [MIT License](LICENSE). Bundled educational materials, fonts, and third-party components have separate terms. See [third-party notices](THIRD_PARTY_NOTICES.md).
