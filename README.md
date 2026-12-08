# Biosecurity Guide

An offline, English-language reference for people handling or coordinating imported
goods in Australia. Android uses Java and native platform Views; Windows and Linux use Java Swing
with a bundled Java runtime. Shared Java code handles content, search and preferences. No server, account,
telemetry, embedded browser or background update service is required.

The guide includes live local search, category browsing, section search results,
source attribution, a glossary grouped by category and topic with its own search,
bookmarks, recently viewed pages, light/dark mode
and adjustable text size. Desktop shortcuts: Ctrl+F or Ctrl+K for search, Escape or
Alt+Left to go back.

The glossary starts with three linked categories: approved arrangements, AA classes
and customs. Choose a category and topic group, or search across all 186 terms.
Definitions can link to more than one category; category counts therefore overlap.
Guide and category cards use original vector icons on both platforms.

About contains expandable licence panels with complete, selectable offline text
for MIT, Creative Commons Attribution 4.0, Apache 2.0 and third-party notices.
No document viewer or internet connection is needed to read them.

## Illustrated learning and practice

Five offline illustrations include two attributed official ethyl formate diagrams,
two original form/document diagrams and one clearly labelled AI illustration of
risk-material examples. Select an image to open its full-size viewer. Attribution
and limitations appear beside each image; full source PDFs are not bundled.

Forms & records includes field-by-field guides for the BRM record, rural-tailgate
record, methyl bromide and ethyl formate certificates/records, sulfuryl fluoride,
heat treatment and insecticide certificates. Worked examples are fictional training
notes, not usable treatment certificates or submissions.

The Quiz section contains 198 authored questions: 148 single-answer and 50
multiple-answer questions, split into three separate quizzes:

| Quiz | Questions |
| --- | ---: |
| General Biosecurity Awareness | 40 |
| AA Classes | 108 |
| Sections 77G & 79 | 50 |

Choose 10 or 20 questions from one quiz. Each checked answer includes an explanation
and linked source guide; multi-answer scoring requires the exact correct selection.
The final screen shows **SUCCESS** at **80% or higher**, otherwise **FAIL**, with the
percentage and correct/total score. Grading uses the exact score, not a rounded display.
Questions and choices are shuffled once per round. Questions never repeat within a
round, and later rounds prefer unseen questions before the least recently seen.
Only displayed questions enter the local history; abandoned, unseen questions remain
eligible. Each quiz has its own pool. A finite bank cannot guarantee unique questions
forever.

The desktop attempt survives in-app navigation and appearance changes while the app
is open. Android also restores an attempt after activity recreation. Recent question
history persists locally; there is no online exam, credential or result submission.

## Current scope

129 pages and 186 glossary entries across seven categories: basics, approved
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

## Before committing or publishing

Install [Gitleaks 8.30.1](https://github.com/gitleaks/gitleaks/releases/tag/v8.30.1)
on `PATH` (or set `GITLEAKS_BINARY` to its executable), then enable the local hooks
in each checkout:

```bash
git config --local core.hooksPath .githooks
python3 tools/check_public_repository.py --history --all-objects
```

The pre-commit hook scans the **complete staged snapshot**, including files forced
past `.gitignore`. It rejects personal certificates, private configuration, keys,
source-document attachments, runtime profiles, generated output, symlinks and
unreviewed binaries. Only the reviewed Gradle wrapper, application icons and individual illustration
hashes are accepted as binaries. The wrapper and distribution checksums are pinned to the
official Gradle 9.9.3 artifacts. Review new binary assets and their metadata before
updating the allowlist in `tools/check_public_repository.py`.

The pre-push hook additionally scans all local history and Git objects, including
commit/tag messages and unreachable objects. No remote is configured by these
commands. Checks fail closed when the scanner is missing or fails. Scanner logs
and source snapshots remain in temporary private storage and are removed after
the check; terminal output contains finding locations, never matching values.
Repository allowlists and inline `gitleaks:allow` comments cannot disable the scan.

Hooks are local and can be bypassed; install them in each clone and rerun the full
command before publication. A clean automated scan does not prove the absence of
all unknown secrets or personal information. Review staged changes as well, and
never add the personal `Certs` directory or signing material to Git.

## Build and run

Requirements: JDK 25, the checked-in Gradle wrapper, Android SDK platform 37.2 and
build tools required by AGP, plus internet for the first dependency download.
Subsequent application use is offline. `local.properties` is untracked and contains
the local `sdk.dir`. Dependency versions are in `gradle/libs.versions.toml`.

```bash
./gradlew :shared:test :desktopApp:test :androidApp:assembleDebug
./gradlew :desktopApp:run
./gradlew :desktopApp:createDistributable
python3 -m unittest discover -s tools -p 'test_*.py' -v
```

For this shared workspace, isolate generated output from files owned by another user:

```bash
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk
export GRADLE_USER_HOME="${XDG_CACHE_HOME:-$HOME/.cache}/BiosecurityGuide/gradle"
export BIOSECURITY_BUILD_ROOT="/work/artifacts/biosecurity-dev-$(id -un)"
./gradlew :shared:test :desktopApp:test :androidApp:assembleRelease :desktopApp:createDistributable \
  --project-cache-dir "$BIOSECURITY_BUILD_ROOT/project-cache"
```

Android debug packages use `com.matteogelsomini.biosecurityguide.debug`, so testing
does not replace the production application. Release builds are unsigned unless
the private signing configuration described in [RELEASING.md](docs/RELEASING.md) is
provided. An unsigned APK cannot be installed as an application.

## Local development without installation

From a terminal in your Linux graphical desktop session (X11/XWayland):

```bash
cd /work/projects/BiosecurityGuide
./dev.sh
```

This compiles the changed sources/content and opens the Swing desktop window.
Close the window and rerun after editing. There is no Angular server or browser
refresh. Development does not require an installer, a version increment, GitHub,
or a network connection after dependencies have been downloaded.

For Java breakpoints:

```bash
./dev.sh debug
```

In IntelliJ IDEA, open the project as Gradle with JDK 25 and create a **Remote JVM
Debug** configuration: **Attach to remote JVM**, host `localhost`, port `5005`.
Start that debugger to open the waiting app. Set breakpoints in
`com.mg.biosecurityguide.desktop` or the shared `data` package. Stop the process
and rerun for changes that the debugger cannot reload.

`./dev.sh verify` checks the build and content without opening a window. Build
outputs go to `/work/artifacts/biosecurity-dev-<current-user>` on this workstation
(or `.dev-build` inside another checkout). Set `BIOSECURITY_DEV_ROOT` to override.
Gradle itself uses a private per-user cache at
`${XDG_CACHE_HOME:-~/.cache}/BiosecurityGuide/gradle`; the first run may download
Gradle and dependencies. `dev.sh` intentionally overrides inherited
`GRADLE_USER_HOME` values so that it never reuses another user's daemon registry.
Set `BIOSECURITY_DEV_GRADLE_HOME` to use a different absolute cache path owned by
the current user. Do not share this directory between user accounts.
Preferences use `${XDG_DATA_HOME:-~/.local/share}/BiosecurityGuide-development/`
with `BiosecurityGuide/user.json` inside; set `BIOSECURITY_DEV_DATA_HOME` to override
that development data root. Installed and portable profiles are left untouched.

Android has its own native Views: use Android Studio, select the `androidApp`
**debug** variant and a device/emulator, then Run or Debug. The IDE builds and
updates the test app directly; no release installer or release version bump is
needed. The Swing window is for the desktop interface, not an Android preview.

Manual update checking and GitHub publication are deferred while development
remains local.

## Java project structure

All application packages start with `com.mg.biosecurityguide`:

- `shared/src/main/java/.../data`: JSON models, Markdown parser, search and preferences.
- `shared/src/main/java/.../design`: the outline icons, drawn once for both interfaces.
- `androidApp/src/main/java/.../android`: native Android Activity and Views.
- `desktopApp/src/main/java/.../desktop`: Swing interface and portable profile detection.
- `buildSrc/src/main/java`: strict content compiler.

Gradle uses Groovy `.gradle` files, not Kotlin DSL. The application and tests contain
no Kotlin or Compose code or runtime dependencies. Android's build plugin may still
use Kotlin internally; that is tooling, not an application dependency.
The Android installation ID remains `com.matteogelsomini.biosecurityguide` (plus
`.debug` for previews), independently of the Java package names. Changing that ID
would create a different app and would not preserve existing private storage.
The previous implementation is retained by the immutable Git tag `v0.2.1`.

## Visual design

Both interfaces share one visual system: warm paper backgrounds, eucalyptus green
taken from the application icon, an amber accent for cautions and failed results,
rounded cards, and pill-shaped actions with one filled primary action per screen.

- Desktop tokens and shared components live in `desktop/Ui.java` (colours, fonts,
  `Pill`, `Surface`, `Page`, the vector brand mark). Guide pages are styled by the
  CSS in `PageRenderer.document`, limited to what Swing's HTML renderer honours.
  That renderer has no rounded corners, so `GuideKit` paints the boxes and callouts
  of a guide page itself. Lengths the two share are written in `pt`: Swing draws
  one point as one pixel but enlarges `px` by 1.3, which once made illustrations
  wider than their column.
- Android tokens and shared controls live in `android/Skin.java`. Keep its colour
  values identical to `Ui.java` when either changes.
- Desktop content sits in a centred column of at most 800 px (`Ui.CONTENT_WIDTH`);
  `Ui.columnInsets` keeps scrolled pages aligned with the search field.
- Android phones in landscape with little height use a compact layout: the search
  field joins the title row and navigation labels sit beside their icons.
- Icons are defined once in `design/IconShapes` on a 24-unit grid; each platform's
  `GuideIcon` only supplies the pen. Add or change an icon there, never per platform.
- The desktop app bundles Roboto (regular, bold, italic, bold italic; SIL OFL 1.1)
  under `desktopApp/src/main/resources/fonts`, so Windows and Linux render the same
  typeface that Android supplies as its system font. The files are unchanged from the
  official release (`licenses/Roboto.provenance.json`), their hashes are in the
  reviewed-binary list, and the licence is readable in About. `TypefaceTest` fails if
  the guide or quiz text contains a character the typeface cannot draw.
- On desktop windows wide enough to spare the right margin (content area of about
  1300 px), a guide's sections are listed in a fixed rail beside the column, which
  marks the section being read; narrower windows keep the list at the top of the guide.
- Android tables never scroll sideways: they are drawn across the full width where
  the columns have room, and otherwise each row becomes a record with its column
  headings as labels.
- Both interfaces use the same words for the same things: Home, Glossary, Saved
  guides (Saved in the Android navigation bar), Quiz; Save guide / Remove from saved;
  Start quiz, Resume quiz, Choose another quiz.

`VisualTourTest` renders every desktop screen, the illustration viewer and the icon
set in both appearances and at the
window extremes into `desktopApp/screenshots` under the build directory, and fails
if any page is wider than its viewport. Review
those images after any visual change; Android has no equivalent automated capture
and is checked on a device or emulator.

## Install and update

- **Linux:** extract the versioned Linux archive and run `bash install.sh` inside it.
  The bundled runtime means no separate Java install is needed. Close the app before
  upgrading. Run the newer archive’s installer to update. Installation is per user,
  with a menu entry, checksums, an atomic activation step and retained old versions.
  The script requires Bash, coreutils and util-linux (`flock`). Linux binaries must
  be compatible with the target CPU and system libraries; verification here is on
  Arch Linux x86_64, not every distribution.
- **Windows:** build MSI/EXE on Windows with JDK 25 and the WiX version supported by
  that JDK’s jpackage. Run the newer installer over the installed version. The
  upgrade UUID and application name must stay fixed. Windows packaging and native
  upgrade acceptance have not yet been performed.
- **Android:** install a signed APK, then install newer APKs signed with the same
  key and a greater versionCode. Do not uninstall first: that removes app data.
  Device installation and upgrade acceptance remain to be done with the release key.

- **Portable Linux:** extract the `*-portable.tar.gz` archive to a writable folder
  and run `./start.sh`. The filesystem must permit execution.
- **Portable Windows:** extract the entire `*-portable.zip` archive and open
  `BiosecurityGuide.exe`. This archive is generated on Windows, alongside MSI/EXE.
  Native Windows build and acceptance are still pending.

Portable packages include Java, require no installation and create `data/user.json`
inside the extracted app folder. Keep the `.biosecurity-portable` marker. For an
update, close the app, extract the new archive into a **new** folder and copy the
old `data` directory into it. Keep the old copy until verified. Portable and
installed profiles are independent; they do not synchronise. To switch formats,
copy `user.json` to the destination profile while both applications are closed.
Do not launch two copies against the same profile simultaneously.

For installed editions, bookmarks and settings live outside the application files: Android private app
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
