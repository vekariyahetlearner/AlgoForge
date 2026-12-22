# AlgoForge navigation

The first launch offers a theme, a weekly goal, and a choice of starting screen. Skip goes to Today or opens the requested launcher shortcut. The bottom bar appears at the five main destinations. Detail screens use the system Back action or the top back arrow. Switching tabs preserves list state.

| Destination | Main actions |
|---|---|
| Today | Resume the latest lesson or problem. Check streak activity, open the daily challenge and recommended problems, review pending revisions or start a guided session. |
| Learn | Expand Foundations or one of eight phases. Open the animation library or search across sections, lessons, animations and problems. |
| Problems | Search by number, topic, pattern or title. Filter by topic, level, status and pattern. Shuffle opens a random match. Tap a topic heading to open its lessons or use the up arrow to return to filters. |
| Review | Swipe through solved flashcards. Find saved highlights, paragraph notes and animations. Reopen bookmarks, notes, revisit items and revision plans. Log a revision attempt and inspect history. |
| Profile | Check LeetCode activity, weekly goals, solve counts, practice history and breakdowns by phase, pattern or difficulty. Share a progress image. |

The gear on Today and Profile opens Settings for appearance, LeetCode sync, weekly goals, reminders, reading and code display, release checks and backups. Long-press the launcher icon for Continue, Daily challenge, Session and Flashcards on supported launchers.

## Sections and lessons

Expanding a phase scrolls its sections into view. Each section puts lessons, available pattern guides, a recap, a quiz and practice problems in one place. Foundations starts with Introduction to DSA and includes the language guides. Interview Readiness contains interview lessons and modules.

The reader opens one chapter at a time, estimates reading time and saves the first visible block and scroll offset per lesson. Tap a paragraph to highlight a sentence or add a note. Adjust the text size and spacing from the toolbar. Mark completion at the end of a chapter. Use the footer to go back or forward a chapter and continue to the next lesson. Contents jumps to a chapter or demo and searches within the lesson. Tap an image to zoom. The Animations button beside Study path opens a searchable list grouped by lesson. Selecting a result jumps to the player in its chapter, and Back returns to the list.

Lesson text uses bundled Source Sans 3 with regular, semibold and bold weights. New reading preferences start at 17 sp with a 10 sp line gap. Existing size and spacing preferences are retained. Subheadings and tables follow the reading size. Paragraphs have more space than list items, and the reading column is limited to 720 dp on wide screens. The Reading dialog previews the typography live. Slide artwork and animation captions keep their original typography.

Slide sequences support play, pause, replay, previous, next, reset, speed selection and seeking. Some sequences start with a preview numbered zero. Tap the slide or expand button to keep playing in full screen. Pinch or double-tap to zoom and tap once to hide or show controls. Playback pauses when leaving the reader or putting the app in the background.

## Problems

- **Problem** shows the statement, numbered examples, constraints, follow-ups and expandable hints. Supported inputs include diagrams for arrays, matrices, linked lists and trees.
- **Walkthrough** shows intuition, reasoning, numbered steps and complexity.
- **Code** shows C++17 implementations. Pan across wide lines or scroll inside long solutions. Drag outside the code body to scroll the page. Use the toolbar to copy, customize or expand the code.

Walkthrough and Code share an approach selection. The default is an implementation marked optimal, falling back to the last one with code. Notes open in a separate sheet and save on the device. Bookmark and attempt controls remain available on all three tabs. Previous and next follow the originating list, including filters. Back returns directly to that list.

## Solved flashcards

Open **Review → Solved flashcards**. The deck includes local solves and matching accepted LeetCode problems. Filter by difficulty, shuffle, swipe or use Previous and Next. Reveal the pattern and the C++ solution separately. Close the solution to swipe cards again. **Needs review** schedules another look for tomorrow.

## Ask ChatGPT

The lavender ChatGPT button opens a tutoring menu from a topic, reader, paragraph, animation, guide or problem. Choose a mode, enter an optional question and tap **Preview prompt**. Edit the draft before opening ChatGPT. Use Android Back to return to the same place. The app shares only the preview text with the official ChatGPT app. **Copy & open** places the text on the clipboard for manual pasting.


## Guided sessions and recall

Open a guided session from Today. A saved session contains up to three steps. It pairs an unfinished concept chapter with a problem selected from studied or familiar topics and a due review where available. Short introductory overviews remain in the reader. Sessions prefer the first incomplete concept section when an overview is shorter than 120 words. A session stays fixed until completed, including across app restarts. Users can finish for now without losing progress. The session recap lists the completed work and upcoming reviews.

The problem page uses Problem, Walkthrough and Code. Walkthrough combines explanations, approach selection and numbered steps. Notes open in a sheet and keep autosaving. Legacy Explain and Steps tabs map to Walkthrough. C++ maps to Code. Opening the walkthrough, code, hints or the ChatGPT help prompt records assistance for that attempt.

Progress separates the latest independent, assisted and retained evidence for each problem. Automatic recall schedules are derived from attempt history, so they survive export and restore of that history. Manual revision records take priority, including per-problem pauses. Completing a manual review consumes its date and lets the adaptive schedule continue. The revision queue offers up to three problems, and Settings can disable automatic scheduling.
