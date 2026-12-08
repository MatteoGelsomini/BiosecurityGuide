# Preparing a release

`gradle.properties` is authoritative for `app.version` and `app.versionCode`.
Android, desktop packages and the embedded content bundle use that version. This
is one release unit across platforms. A new release increments once; retries and
builds for another operating system retain the same version and Git commit.

Pre-1.0 convention: patch for compatible fixes, minor for new features/content
coverage, major for an explicitly approved breaking stable release. Existing topic
IDs and the `user.json` format must remain compatible for bookmarks to survive.

## Prepare, then build the committed revision

Review and commit all intended source changes first. No external publishing occurs
in these commands; a GitHub remote is not needed.

```bash
python3 tools/release.py prepare --expected 0.2.1 --bump minor
python3 tools/release.py build --expected 0.3.0 --tag
```

The first command requires a clean checkout, rejects stale versions and an unfinished
previous release, increments the authoritative version and Android versionCode,
writes `release.json`, and commits those files. The second builds that exact commit,
runs strict content validation and desktop tests, builds Android and the current
desktop platform, records SHA-256 artifact metadata, then optionally creates the
immutable `v<version>` tag. It never replaces a tag or pushes anything.

`release.commit` embeds the full tested revision in the guide. About shows the
version, content assembly date and short commit. The generated
`dist/<version>/<platform>/release-manifest.json` records full identity and hashes.

On Windows, check out the same commit and run `build` without `prepare`; it creates
MSI/EXE and a portable ZIP using the same version and stable upgrade UUID. All eventual CI jobs must
use self-hosted runners; do not use a privileged deployment runner for unreviewed
PR code. No CI workflow is configured here.

## Failures and retries

Do not bump the version again after a build failure. Fix a build-environment problem
and rerun `build` against the prepared commit. If source changes are required before
the first tag, review and commit them, then rebuild the still-unpublished prepared
version. Once tagged, use a new version for any source change.

Artifacts are never silently overwritten. If an interrupted packaging run left
partial output, retain it in a separate diagnostic directory before retrying.
After successful delivery, reuse the original artifacts; a separately required
rebuild belongs in a separate clean checkout and needs its own checksums.

A `.release.lock` prevents concurrent preparations/builds. If the process was killed,
confirm no release command remains active before manually removing a stale lock.
An untagged reservation deliberately blocks preparing another release; abandonment
requires an explicit reviewed Git change, not an automatic increment.

## Android signing

The final signing key is an owner decision and must be kept outside shared roots,
source control and artifacts. It is required for future Android updates. Supply:

- `BIOSECURITY_KEYSTORE`: absolute path to the private release keystore.
- `BIOSECURITY_STORE_PASSWORD`: keystore password.
- `BIOSECURITY_KEY_ALIAS`: signing key alias.
- `BIOSECURITY_KEY_PASSWORD`: key password.

Use a private secret-injection mechanism; do not put literal passwords in shell
history, this document, logs or repository files. The release script disables
Gradle’s configuration cache to avoid serialising signing configuration.
Without these variables it produces a clearly named **unsigned** APK and marks
`androidSigned: false` in the manifest. That artifact is not installable.

Debug builds have a separate application ID and are for testing only. Do not use a
debug key for a public release. Release and debug APKs are not interchangeable updates.

## Acceptance before distribution

Record actual platform evidence separately: a successful Linux build or off-screen
phone render is not Windows or Android device acceptance. Install one version,
create bookmarks/preferences, close it, install the next version and check that
version/commit and user data are correct. Android must retain the same signature;
Windows must retain the upgrade UUID and per-user scope. Linux's installer tests
cover data preservation, repeat installation, corrupt input and downgrade rejection.

The source documents include older editions. Editorial and licensing review is
required before public distribution; compiling the guide validates structure,
not legal currency or the correctness of every existing explanation.

## Portable packages

`build` packages the same tested jpackage image as an installed edition and a
portable archive. Linux uses TAR.GZ; Windows uses ZIP. Both include the runtime.
The packager rejects a mismatched content identity, user data in the input image,
external symlinks and an existing output artifact. It includes SHA256SUMS and an
explicit `.biosecurity-portable` marker. The installed image never receives that
marker. Test portable startup from a path containing spaces, profile isolation,
and updating by copying only the `data` folder into a freshly extracted version.
`BiosecurityGuide --verify` prints packaged version, commit, topic count and profile
path without creating a profile or opening a GUI.
