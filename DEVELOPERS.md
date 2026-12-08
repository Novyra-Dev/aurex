# Developer notes for Aurex

## Layout
- `MainActivity.kt`: edge-to-edge setup (the app is always dark, so the system bars are transparent with light icons) and the text shared from other apps.
- `MainViewModel.kt`: all database work. Deleting and importing run in one Room transaction each.
- `data/Models.kt`: the three tables (`items`, `entries`, `types`) and the status and kind names.
- `data/Backup.kt`: the backup file format. Pure code with no database, so it is unit tested. `decodeBackup` checks the whole file before anything is saved.
- `data/Logic.kt`: search (including task text), filters, sorting, progress, due dates (`dueState`, `sortTodos`, `overdueCount`), the share text and the backup file name. A due date is a day number (`LocalDate.toEpochDay()`), not a timestamp, so it never shifts with the time zone. Pure code, unit tested.
- `ui/`: Compose screens. Home uses a `Scaffold`; the Card and Settings screens use `WindowInsets.safeDrawing` so they stay clear of the system bars and the keyboard (Android 15 draws apps edge to edge).

## Texts
Every text the person sees is in `res/values/strings.xml`. Use `stringResource(R.string.x)` in Compose and `context.getString(...)` in callbacks. The share text (`cardSummary`) and the backup error messages are pure, unit-tested code and are plain strings in Kotlin.

## Backup format
`{"app":"aurex","version":1,"types":[...],"items":[{"title","type","status","now","notes","createdAt","updatedAt","pinned","entries":[{"kind","text","createdAt","doneAt","dueDay"}]}]}`. `dueDay` is optional (0 = no date), so old backups still load and the version stays 1.
If the format changes in a way old apps cannot read, raise `BACKUP_VERSION`. Apps refuse a backup with a higher version.

## Database
Room version 3. `MIGRATION_1_2` adds `pinned`, `MIGRATION_2_3` adds `entries.dueDay`. Any new column needs a migration; never rely on a destructive one.

## Tests and release
`gradle :app:testDebugUnitTest`. The tests use the real `org.json` library (the Android one is only a stub on the JVM). CI runs them before the build; a failing test stops the release.

The private signing key is never in the repository. Add the repository secrets `KEYSTORE_B64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. Never change the key after people installed the app. The release tag comes from `versionName` in `app/build.gradle.kts`: raise `versionName` and `versionCode` for every release.
