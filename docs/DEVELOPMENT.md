# Development

The application is Java throughout. Android uses native Views; desktop uses Swing and FlatLaf. Shared Java handles content, search, quiz state and preferences. Gradle configuration uses Groovy, not Kotlin DSL. There is no Angular development server.

## Prerequisites

Use JDK 25 and the checked-in Gradle wrapper. Android builds currently require SDK platform 37.2 and build tools 37.0.0. Set `ANDROID_HOME`, or put your local SDK path in an untracked `local.properties`. Initial tool/dependency downloads require internet access. Versions in the Gradle files and `gradle/libs.versions.toml` are authoritative.

Python 3 is used for content, privacy and packaging tools. Native Windows MSI/EXE packaging also needs the WiX version supported by the JDK's `jpackage`; the public Windows runner setup checks WiX 3.x `candle` and `light`. Build native desktop packages on their target operating system.

## Run without installing

On a Linux graphical desktop with X11/XWayland:

```bash
./dev.sh
```

Close the window and rerun after editing. No installer, release version increment or GitHub connection is required. `dev.sh` uses a private per-user Gradle cache and a separate development profile. `BIOSECURITY_DEV_ROOT`, `BIOSECURITY_DEV_GRADLE_HOME` and `BIOSECURITY_DEV_DATA_HOME` override its build, cache and profile locations; keep the Gradle cache private to the current user.

On Linux, desktop startup defaults `sun.java2d.xrender` to `false` before AWT initialises. This works around Home cards disappearing until hovered on an affected Linux graphical session: the issue occurred with a normal launch and stopped with XRender disabled. The underlying driver or compositor cause has not been established. The same startup default applies to development, installed and portable launches; other operating systems keep their defaults. An explicit JVM property takes precedence, so `JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Dsun.java2d.xrender=true" ./dev.sh` can temporarily re-enable XRender for diagnosis. Normal use needs only `./dev.sh`.

The default Gradle cache is `${XDG_CACHE_HOME:-~/.cache}/BiosecurityGuide/gradle`. `dev.sh` deliberately overrides an inherited `GRADLE_USER_HOME` so it cannot reuse another account's daemon registry; a `BIOSECURITY_DEV_GRADLE_HOME` override must be an absolute path owned by the current user. The default development data root is `${XDG_DATA_HOME:-~/.local/share}/BiosecurityGuide-development`, with `BiosecurityGuide/user.json` inside it. Installed and portable profiles remain separate.

Use `BIOSECURITY_DEV_ROOT` for an explicit generated-output location. Without an override, the script uses its writable workstation artifact location when available, otherwise `.dev-build` inside the checkout. No browser refresh or Angular server is involved; rerun after source/content edits.

For breakpoints:

```bash
./dev.sh debug
```

Attach an IDE Remote JVM debugger to `localhost:5005`; the app waits for it before opening. Set breakpoints in `com.mg.biosecurityguide.desktop` or the shared data classes. Restart for changes that cannot be reloaded. `./dev.sh verify` checks the build/content without opening a window.

On Windows, open the project as a Gradle project using JDK 25 and run:

```powershell
.\gradlew.bat :desktopApp:run
```

Use a disposable development profile when testing stored data or upgrades. On Android, use Android Studio with the `androidApp` debug variant and a device/emulator; Run/Debug rebuilds the test app directly. The desktop window does not preview Android Views.

The selected public Android application ID is `com.mg.biosecurityguide`; debug adds `.debug`. Verify the assembled manifest before store submission. Earlier local prototypes used a different application ID, so they are separate installations with separate private storage, not an in-place upgrade path.

## Verify changes

On Linux:

```bash
./gradlew :shared:test :desktopApp:test :androidApp:assembleDebug :androidApp:lintRelease \
  --no-daemon --no-configuration-cache
python3 -m unittest discover -s tools -p 'test_*.py'
```

On Windows, use `gradlew.bat` for the Java/Android tasks and run the portable Python tests:

```powershell
python -m unittest discover -s tools -p 'test_portable.py'
```

The complete existing Python suite includes Linux-specific installer tests. Public CI runs those on Linux and native Java/packaging checks on both Linux and Windows. Run the public-pipeline tests too when changing the workflow helpers:

```bash
python3 -m unittest discover -s .github/scripts -p 'test_*.py'
```

`BIOSECURITY_BUILD_ROOT` can keep generated module output outside the checkout; pass a matching `--project-cache-dir` when invoking Gradle directly. Do not share Gradle daemon/cache directories between user accounts. Source/privacy checks and reviewed binary hashes are described in [CONTRIBUTING.md](../CONTRIBUTING.md).

For example, choose local output/cache locations without putting generated files in a commit:

```bash
export GRADLE_USER_HOME="${XDG_CACHE_HOME:-$HOME/.cache}/BiosecurityGuide/gradle"
export BIOSECURITY_BUILD_ROOT="$PWD/.dev-build"
./gradlew :shared:test :desktopApp:test :androidApp:assembleDebug :desktopApp:createDistributable \
  --project-cache-dir "$BIOSECURITY_BUILD_ROOT/project-cache"
```

Release Android builds remain unsigned when no private signing configuration is supplied. An unsigned APK cannot be installed. Public build jobs must never receive signing credentials; see [release guidance](RELEASING.md).

## Desktop installer resources

`:desktopApp:prepareInstallerResources` generates complete licence notices and Windows wizard bitmaps from the existing application resources. Packaging copies the notices into every application image. On Windows it reads `main.wxs` directly from the selected JDK's `jdk.jpackage` runtime module and inserts only the two bitmap variables inside `Product`, preserving the native controls and stable upgrade identifier. The generated template is passed through `--resource-dir`; an unsupported template layout fails the build. No copied upstream template, generated bitmap, machine-specific resource path or installer binary belongs in Git.

The Linux launcher verifies the full extracted package inventory and hashes before starting its bundled native executable in `--installer` mode. That mode does not open a user profile. The Swing window reuses the desktop design and delegates installation to the same shell engine only after confirmation; it rechecks the original manifest and package immediately before starting the engine. These checks detect incomplete or changed packages, but a checksum manifest is not a publisher signature or protection against a hostile local account changing files concurrently.

Installer regressions cover cancellation without installation/profile writes, explicit unattended mode, literal paths, omitted or corrupted dependencies, full licence inclusion and upgrade preservation. Test the native Windows wizard on Windows before release; successful resource generation on Linux does not verify Windows rendering or installation.

## Project map

| Location | Responsibility |
| --- | --- |
| `shared/src/main/java/com/mg/biosecurityguide/data` | Models, content parsing, search, preferences and quiz logic |
| `shared/src/main/resources/biosecurity/privacy-policy.txt` | Reviewed privacy text bundled unchanged for offline About reading |
| `shared/src/main/java/com/mg/biosecurityguide/design` | Shared vector icon shapes |
| `androidApp/src/main/java/com/mg/biosecurityguide/android` | Native Android interface |
| `desktopApp/src/main/java/com/mg/biosecurityguide/desktop` | Swing interface and portable profile handling |
| `buildSrc/src/main/java` | Content compilation and media validation |
| `content/topics`, `content/glossary`, `content/quiz` | Authored reference material |
| `content/media`, `design/illustrations` | Reviewed illustrations and provenance |
| `tools` | Content audit, repository guard and packaging/release tools |
| `packaging` | Platform installer assets and scripts |

Keep Java package names under `com.mg.biosecurityguide`. The Android installation ID is a separate compatibility contract. Preserve launcher/profile identifiers and Windows upgrade identity unless migration is deliberately designed and tested.

## Scope of test evidence

Headless desktop tests and generated screenshots catch rendering/layout regressions; they do not replace a real GUI review. Android needs device/emulator checks. Native packaging success does not prove install/uninstall or upgrade behaviour. Record the platform, version/commit, exact checks and remaining gaps.

The opt-in `:desktopApp:windowTest` task requires a graphical display (an explicit `DISPLAY` on Linux). It opens temporary-profile windows to check Home repainting and keyboard navigation from quiz results to a guide and back. The keyboard test also checks that the focused link scrolls into view. The headless test task skips these window checks. An isolated Xvfb run cannot establish that a platform-specific rendering problem is absent on the affected desktop.

The public repository uses only standard GitHub-hosted CI runners. Android signing credentials and Play delivery are outside these jobs. See [RELEASING.md](RELEASING.md).
