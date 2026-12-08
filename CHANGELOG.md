# Changelog

## 0.6.1
- Fix: opening Aurex from the launcher while a shared text is waiting in the Save dialog no longer throws the text away.
- Fix: sharing a second text while the Save dialog is open now shows the new text, not the old one.
- Fix: ticking, un-ticking or promoting a line only changes that line, so a quick tick followed by a delete can no longer bring the deleted line back.
- Fix: a backup with JSON null values no longer fills cards with the text "null".
- Fix: importing a backup reuses an existing type that differs only in letter case ("book" and "Book") instead of creating a duplicate type.
- 1 more unit test.

## 0.6.0
- Due dates: tap DUE next to a task to pick a date from a calendar. Tasks with a date move to the top of the list, earliest first, and late ones show in red.
- The home screen shows how many tasks are overdue (only on cards that are not Done or Dropped), and the "Next:" line on a card prefers the task with the earliest date.
- Share text and backups include the due date. Old backups still load, with no dates.
- The home search, the type and status filters, the sort and the scroll position now stay as you left them when you open a card and come back.
- A filter on a type you deleted is ignored instead of showing an empty list.
- Adding a type whose name already exists (any letter case) does nothing.
- Deleting a task or an idea now also counts as a change to the card, like every other edit.
- Database upgrade (version 3) keeps all existing cards.
- 10 more unit tests.

## 0.5.0
- All texts moved to `strings.xml`, so the app can be translated later without touching the code.
- Themed (monochrome) launcher icon for Android 13 and newer.
- Dependabot opens pull requests for outdated GitHub Actions.
- Share text and the messages for a bad backup file are plain code and stay as they are.

## 0.4.0
- Tap a task, a done task or an idea to change its text.
- New CLEAR button in the Done list removes all ticked tasks of a card at once (with a confirmation).
- Home search now also looks inside tasks, done tasks and ideas, not only title, type, now and notes.
- Backup files are named with the date, for example `aurex-backup-2026-12-08.json`.
- CI: the release notes on GitHub now come from this changelog, and the build stops if a `v*` tag does not match `versionName`.
- 4 more unit tests.

## 0.3.0
- Updated for Android 15 (target SDK 35). The Card, Settings and Save screens no longer slide under the status bar, the navigation bar or the keyboard.
- Import now checks the whole file first and saves in one step, so a bad file changes nothing. Wrong files get a clear message.
- Backup export replaces the old file completely, so no old text is left at the end.
- Deleting a card and deleting all cards are now one step each, so nothing is left half deleted.
- Text you were typing in the New card, Add task, Add idea and New type fields survives a screen rotation. A shared text waiting in the Save dialog does too.
- Updated Kotlin, Compose and AndroidX libraries.
- 37 unit tests for backup, search, filters, sorting, progress and the share text. CI runs them before every build.
- CI builds a signed APK with one fixed key and publishes it to GitHub Releases; new builds install over old ones.

## 0.2.0
- Pin cards to the top of the home screen.
- Sort by recent, progress or A-Z.
- Share text from any app to save it as a card.
- Share a card as plain text.
- Home screen shows the next task on each card and a weekly count of tasks done.
- Database upgrade keeps all existing cards.

## 0.1.0
- First release.
- Cards with custom types, working on now, tasks, ideas and notes.
- Home screen with search and filters by type and status.
- JSON backup and restore.
