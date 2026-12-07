# Aurex

Everything you work on, in one place. Offline.

Aurex is a private tracker for projects, games, books, courses and ideas. Every one is a card. You choose the card's type, and inside it you keep what you are working on now, what is done, what is left, your ideas and your notes.

## Features
- **Cards with your own types**: start with Project, Game, Book, Course and Idea, then add or delete types in Settings.
- **Working on now**: one line on each card that shows on the home screen.
- **Tasks**: tick a task and it moves to Done with the date. Progress is counted for you.
- **Ideas**: keep them apart from tasks, and turn one into a task with one tap.
- **Notes**: free text, saved as you type.
- **Home screen**: Working now first, then your library. Search, filter by type and by status (Working, Planned, Paused, Done, Dropped).
- **Pin and sort**: pin cards to the top, and sort by recent, progress or A-Z.
- **Share to Aurex**: share text from any app and it opens the Save dialog with the title filled in.
- **Share a card**: send a card as plain text, with its tasks as a checklist.
- **Backup**: export everything to one JSON file and import it back. Import skips cards you already have.

## Privacy
No account, no ads, no analytics and no INTERNET permission. CI fails the build if one is added. See [PRIVACY.md](PRIVACY.md).

## Install
Download the APK from [Releases](https://github.com/Novyra-Dev/aurex/releases) and open it. If Android asks, allow installing from this source. Android cloud backup is off on purpose, so uninstalling deletes your cards: export a backup first.

## Build
Push to GitHub. The workflow in `.github/workflows/build.yml` installs JDK 17 and Gradle 8.7 and builds the debug APK as an artifact named `app-debug`.

To build locally you need JDK 17, the Android SDK (platform 34) and Gradle 8.7: `gradle assembleDebug`.

## Tech
Kotlin, Jetpack Compose with Material 3, Room. Min SDK 26.

## License
MIT. See [LICENSE](LICENSE).

From Novyra.
