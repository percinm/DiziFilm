# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

DiziFilm is a TV show/movie tracker backed by TMDB, built with Kotlin Multiplatform + Compose Multiplatform for Android, iOS, Desktop (JVM) and Web (wasmJs). UI text, code comments and KDoc are in Turkish; TMDB requests default to `tr-TR`.

## Commands

Run from this directory (the Gradle root). Use `.\gradlew.bat` in PowerShell, `./gradlew` in Bash.

```
./gradlew :androidApp:assembleDebug                  # Android APK (:androidApp:installDebug to install)
./gradlew :desktopApp:run                            # Desktop
./gradlew :desktopApp:hotRun --auto                  # Desktop with hot reload
./gradlew :desktopApp:packageDistributionForCurrentOS
./gradlew :webApp:wasmJsBrowserDevelopmentRun        # Web dev server
./gradlew :androidApp:lintDebug                      # Android lint (the only linter)

./gradlew :shared:jvmTest                            # fastest test target
./gradlew :shared:jvmTest --tests "org.percin.dizifilm.SomeTest.someCase"   # single test
./gradlew :shared:allTests                           # all targets
./gradlew :shared:generateCommonMainAppDatabaseInterface   # regenerate SQLDelight code after editing AppDatabase.sq
```

- iOS: open `iosApp/` in Xcode (macOS only).
- Tests: common ones in `shared/src/commonTest`, repository tests against a temporary SQLite file in `shared/src/jvmTest`. On JVM `PlatformStorage` writes to the real user preferences, so tests must not set an API key.
- The README's `:webApp:jsBrowserDevelopmentRun` does not exist; only the wasmJs web target is configured.
- The Android SDK path comes from `local.properties` (not committed). The Gradle daemon uses a JDK 21 toolchain (`gradle/gradle-daemon-jvm.properties`).

## Architecture

Nearly everything lives in `shared/src/commonMain`. `androidApp`, `desktopApp`, `webApp` and `iosApp` are thin entry points that create a platform `DatabaseDriverFactory`, pass it to `SqlDelightMediaRepository`, and render `App(repository)`. There is no DI framework.

Data flow: `ui/*Screen` → single `MainViewModel` → `domain/MediaRepository` → `SqlDelightMediaRepository` (the one implementation, on every platform) → SQLDelight + `TmdbApiClient` (Ktor). Navigation is not a nav library: `App.kt` holds a `HorizontalPager` over `NavigationTab`, with the detail sheet, its "similar titles" back stack, and the notification panel as overlay state.

Platform-specific code goes through `expect`/`actual`: `data/PlatformStorage` (key-value store, clock, today's date), `data/Notifier`, `ui/PlatformBackHandler`, `ui/PlatformFilePicker`, `ui/PlatformScrollbar`. A changed `expect` needs updating in all four of androidMain, iosMain, jvmMain and wasmJsMain.

### IDs

TMDB numbers movies and shows separately, so IDs are remapped locally:
- Movie: TMDB id. Show: TMDB id + `TV_ID_OFFSET` (1,000,000,000). Subtract the offset before any TMDB call for a show.
- Episode: `showId * 10000 + season * 100 + number`, computed in both `syncShowEpisodes` and `fetchAllEpisodesFromTmdb`. Episode numbers of 100 or more overlap the next season's IDs. Changing the formula orphans users' watched state and backups.

### Database

- Schema and queries: `shared/src/commonMain/sqldelight/.../AppDatabase.sq`. It is generated with `generateAsync = true` because the web worker driver is async, so use `awaitAsList()` / `awaitAsOneOrNull()` rather than the blocking `executeAs*` calls.
- There are no migrations (`.sqm`). A schema change breaks existing installs unless one is added, and the desktop factory only calls `Schema.create` and swallows the "already exists" error, so it would not run migrations as written. Existing code avoids schema changes by keeping small state in `PlatformStorage`.
- Bulk writes go through `writeInTransaction` in the repository. Do network calls before it, never inside the block.
- `insertMediaItem` and `insertEpisode` are `INSERT OR REPLACE`: they overwrite favorite/tracking/watched flags. Use the targeted `update*` queries for existing rows.
- Desktop data is in `~/dizifilm.db`, so running the desktop app locally uses the real database.
- Adding a user-data column also means updating `domain/BackupData.kt` and the export/restore functions. Backups include the TMDB API key.

### Episode sync and alerts

Two separate steps:
1. `checkLocalEpisodeAlerts()` is local only: it finds aired episodes with `alertShown = 0` in tracked, unmuted shows, then marks them shown. Episodes already aired at import are inserted with `alertShown = 1` so they don't trigger alerts.
2. `syncNewEpisodesFromTmdb()` hits the network. `EpisodeCheckScheduler` limits rounds to one a day; `EpisodeSyncPolicy` limits each show (7 days ongoing, 30 days ended, 6-hour backoff after failure). `force = true`, used by manual refresh, skips the per-show limits.

`WeeklySuggestionScheduler` refreshes movie suggestions on Wednesdays only.

This loop exists twice: `MainViewModel.startPeriodicEpisodeCheck()` (hourly while the app is open, all platforms) and Android's `EpisodeCheckWorker` (WorkManager, every 6 hours). Keep scheduling in step; the notification itself is shared (`showAlertNotification` in `data/Notifier.kt`). The worker can run without `MainActivity`, which is why `AppContextHolder.appContext` is set in `DiziFilmApplication`.

Movie reminders (`domain/MovieReminder.kt`): tracked, unmuted, unwatched movies are announced at 20:00 the day before release, or on release day if that was missed. Sent reminders are kept in `MovieReminderLog` (`PlatformStorage`). Android uses `MovieReminderWorker`, which re-enqueues itself daily; iOS pre-schedules calendar notifications (`scheduleMovieReminders`); desktop and web only check while open. `syncNewEpisodesFromTmdb()` also refreshes release dates of upcoming movies.

Notification taps on every platform call `PendingNotificationNavigation.open(showId)`; `App.kt` observes it and opens the detail sheet.

### TMDB

- There is no built-in key. The user enters a TMDB Read Access Token in Settings; `ApiKeyManager` stores it in `PlatformStorage` and it is sent as a bearer token.
- `TmdbApiClient` maps HTTP errors to typed exceptions (`InvalidApiKeyException`, `TmdbRateLimitException`, `TmdbApiException`), and `MainViewModel` turns them into Turkish messages.
- Title rule for search, discover and similar results: use the original title if it is in Latin script, otherwise the English title, otherwise a Latin alternative title. Overview and poster stay `tr-TR`. See `resolveSearchTitles` and `util/TitleSort.kt`.
- Similar titles mix both types: TMDB recommendations cover only the same type, so the other type comes from `discover` by keyword and mapped genre (`data/remote/GenreMapping.kt`). Weekly movie suggestions use only `recommendationHits`.

### Conventions

- Dates are ISO `YYYY-MM-DD` strings compared lexically, and an empty string means unknown. There is no date library; use the helpers in `util/DateFormat.kt`.
- In suspend code with a broad `catch (e: Exception)`, the repository rethrows `CancellationException` first.
- The theme is dark only; colors are in `ui/Theme.kt`.
- Dependency versions belong in `gradle/libs.versions.toml`.
