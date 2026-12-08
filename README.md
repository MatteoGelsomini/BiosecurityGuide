# Biosecurity Guide

An offline, English-language reference for people handling or coordinating imported
goods in Australia. Android uses Kotlin and Jetpack Compose; Windows and Linux use
the shared Compose Multiplatform UI with a bundled Java runtime. No server, account,
telemetry, embedded browser or background update service is required.

The guide includes live local search, category browsing, section search results,
source attribution, a glossary, bookmarks, recently viewed pages, light/dark mode
and adjustable text size. Desktop shortcuts: Ctrl+F or Ctrl+K for search, Escape or
Alt+Left to go back.

## Current scope

121 pages and 186 glossary entries across seven categories: basics, approved
arrangements, AA classes, pests, treatments, customs depots/warehouses (sections
77G and 79), and records. Coverage varies: 43 added AA pages are explicitly labelled
**scope overviews**, not complete operating checklists. Other pages provide more
detailed explanations. This collection does not cover every current AA class or
every source file; for example, class 12.4 is mentioned by a supplied source but its
conditions were not supplied.

Sources are the documents supplied in `/work/artifacts/BIOSECURITY/`. The application
contains authored guide text and source metadata, not copies of the original PDFs.
The personal `Certs` folder is excluded and must never be imported. Source editions
vary; some customs manuals date from 2008. The content snapshot date is an assembly
date, not a claim that all rules were checked for current legal effect.

The project remains local, with no GitHub remote or publication configured.

## Build and run

Requirements: JDK 21, the checked-in Gradle wrapper, Android SDK platform 37.2 and
build tools required by AGP, plus internet for the first dependency download.
Subsequent application use is offline. `local.properties` is untracked and contains
the local `sdk.dir`. Dependency versions are in `gradle/libs.versions.toml`.

```bash
./gradlew :shared:desktopTest :androidApp:assembleDebug
./gradlew :desktopApp:run
./gradlew :desktopApp:createDistributable
python3 -m unittest discover -s tools -p 'test_*.py' -v
```

For this shared workspace, isolate generated output from files owned by another user:

```bash
export GRADLE_USER_HOME=/work/tools/gradle-user-home
export BIOSECURITY_BUILD_ROOT=/work/artifacts/biosecurity-build-20261208
./gradlew :shared:desktopTest :androidApp:assembleRelease :desktopApp:createDistributable \
  --project-cache-dir "$BIOSECURITY_BUILD_ROOT/project-cache"
```

Android debug packages use `com.matteogelsomini.biosecurityguide.debug`, so testing
does not replace the production application. Release builds are unsigned unless
the private signing configuration described in [RELEASING.md](docs/RELEASING.md) is
provided. An unsigned APK cannot be installed as an application.

## Install and update

- **Linux:** extract the versioned Linux archive and run `bash install.sh` inside it.
  The bundled runtime means no separate Java install is needed. Close the app before
  upgrading. Run the newer archive’s installer to update. Installation is per user,
  with a menu entry, checksums, an atomic activation step and retained old versions.
  The script requires Bash, coreutils and util-linux (`flock`). Linux binaries must
  be compatible with the target CPU and system libraries; verification here is on
  Arch Linux x86_64, not every distribution.
- **Windows:** build MSI/EXE on Windows with JDK 21 and the WiX version supported by
  that JDK’s jpackage. Run the newer installer over the installed version. The
  upgrade UUID and application name must stay fixed. Windows packaging and native
  upgrade acceptance have not yet been performed.
- **Android:** install a signed APK, then install newer APKs signed with the same
  key and a greater versionCode. Do not uninstall first: that removes app data.
  Device installation and upgrade acceptance remain to be done with the release key.

Bookmarks and settings live outside the application files: Android private app
storage, `%APPDATA%/BiosecurityGuide/user.json` on Windows, and
`${XDG_DATA_HOME:-~/.local/share}/BiosecurityGuide/user.json` on Linux. There is no
cross-device sync. Updating the app also updates its bundled guide.

## Content and licences

Code and original icons: [MIT](LICENSE.txt). Original guide text:
[CC BY 4.0](content/LICENSE.txt). Official documents retain their respective licences
and exclusions; they are not automatically all CC BY 4.0. Attribution appears on
each page and in About. See [third-party notices](THIRD_PARTY_NOTICES.txt).

Authoring rules are in [CONTENT_GUIDE.md](content/CONTENT_GUIDE.md).
`compileContent` rejects malformed topics, missing internal links and public source
paths absent from `content/source-manifest.json`. To verify the supplied sources:

```bash
python3 tools/audit_content.py --source-root /work/artifacts/BIOSECURITY
```

Use `--write` only after reviewing a source change. The audit reads explicitly cited
public files and records their SHA-256; it never enumerates the personal Certs folder.

Before public distribution: complete editorial review against applicable current
documents, review reuse of summaries based on restricted sources, configure release
signing, and perform Windows and Android native installation/upgrade acceptance.
