# Aurex

Everything you work on, in one place. Offline.

Aurex is a private tracker for projects, games, books, courses and ideas. Every one is a card. You choose the card's type, and inside it you keep what you are working on now, what is done, what is left, your ideas and your notes.

## Features
- **Cards with your own types**: start with Project, Game, Book, Course and Idea, then add or delete types in Settings.
- **Working on now**: one line on each card that shows on the home screen.
- **Tasks**: tick a task and it moves to Done with the date. Progress is counted for you. Tap any task or idea to edit it, and clear all done tasks in one tap.
- **Due dates**: give a task a date. Dated tasks come first, late ones turn red, and the home screen counts what is overdue.
- **Ideas**: keep them apart from tasks, and turn one into a task with one tap.
- **Notes**: free text, saved as you type.
- **Home screen**: Working now first, then your library. Search (titles, notes, tasks and ideas), filter by type and by status (Working, Planned, Paused, Done, Dropped). Your search and filters stay when you open a card and come back.
- **Pin and sort**: pin cards to the top, and sort by recent, progress or A-Z.
- **Share to Aurex**: share text from any app and it opens the Save dialog with the title filled in.
- **Share a card**: send a card as plain text, with its tasks as a checklist.
- **Backup**: export everything to one JSON file and import it back. Import skips cards you already have.

## Privacy
No account, no ads, no analytics and no INTERNET permission. CI fails the build if one is added. See [PRIVACY.md](PRIVACY.md).

## Download

[![Latest release](https://img.shields.io/github/v/release/Novyra-Dev/aurex?label=latest%20APK&logo=android&color=3DDC84)](https://github.com/Novyra-Dev/aurex/releases/latest)

- **If a release exists** (the badge above shows a version): download [`aurex.apk`](https://github.com/Novyra-Dev/aurex/releases/latest/download/aurex.apk) from the [latest release](https://github.com/Novyra-Dev/aurex/releases/latest) and open it.
- **If there is no release yet**: open the [Actions](https://github.com/Novyra-Dev/aurex/actions/workflows/build.yml) tab, open the latest successful run, and download the `aurex-apk` artifact (a zip that contains `aurex.apk`). Unzip it and open the APK.

Android may ask you to allow installing from your browser or file manager.

**Updating:** every build is signed with the same key, so a new APK installs over the old one as an update. Your data stays. Do not uninstall first. (An APK built before the key was fixed was signed with a different key. Remove that one once, then future updates install normally.)

Android cloud backup is off on purpose, so uninstalling deletes your cards. Export a backup first if you ever have to uninstall.

## Build

Push to GitHub. The workflow in `.github/workflows/build.yml` installs JDK 17 and Gradle 8.9, runs the checks, builds a signed APK, uploads it as the `aurex-apk` artifact and publishes it to the GitHub Release `v<versionName>`.

To build locally you need JDK 17, the Android SDK (platform 35) and Gradle 8.9 (there is no Gradle wrapper in the repo): `gradle :app:assembleRelease`. The APK is created in `app/build/outputs/apk/release/`.

**Signing:** the private key is not in the repository. Add these repository secrets (Settings > Secrets and variables > Actions): `KEYSTORE_B64` (the keystore as base64), `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. Use the same key in every build and never change it once people have installed the app. Without the secrets the build still works, but it is signed with a temporary debug key and no release is published.

## Tests
`gradle :app:testDebugUnitTest` runs the unit tests (backup, search and filters, sorting, progress, due dates, share text). CI runs them before every build.

## Tech
Kotlin, Jetpack Compose with Material 3, Room. Min SDK 26, target SDK 35.

## License
MIT. See [LICENSE](LICENSE).

From Novyra.
