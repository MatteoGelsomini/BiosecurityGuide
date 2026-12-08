# Preparing a release

`gradle.properties` is authoritative for `app.version` and Android `app.versionCode`; `release.json` records the matching preparation. Android, desktop packages and embedded content share one release version and source commit. Increment once for a new release. Retries and builds on another platform retain that identity.

Prepare from a clean, reviewed main checkout. Choose patch for compatible fixes, minor for new features/content coverage, and major for a deliberate breaking release. Preserve topic IDs and profile compatibility so bookmarks and settings survive updates.

## Prepare once and identify the commit

Use the actual current and next versions rather than copying an old example:

```bash
python3 tools/release.py prepare --expected CURRENT_VERSION --bump minor
python3 tools/release.py build --expected NEW_VERSION --tag
```

Preparation updates and commits the version/reservation. Build tests that exact revision, creates native packages for the current OS and records hashes. `--tag` creates the version tag after successful checks; it does not replace an existing tag or push anything. Required native CI checks must pass for the reviewed revision before public delivery.

Before the first public tag, verify the selected Android ID `com.mg.biosecurityguide`, display name Biosecurity Guide AU and support address. Android debug remains separate. Existing prototype IDs are not compatible in-place updates to this public application ID.

## Public build and desktop release

The public workflows use standard GitHub-hosted Ubuntu and Windows runners. Public jobs receive no Android upload key, signing password or Google Play credential. Pull-request builds have read-only repository permissions.

After the reviewed commit and immutable tag exist on the public main history, run **Build reviewed release** from main with that tag and full 40-character SHA. The workflow verifies tag/commit/ancestry and version agreement, then builds Linux installer/portable archives and Windows MSI/EXE/portable packages on their native runners. It never increments a version or creates/moves a tag.

A separate job rechecks artifact hashes, embedded archive identities and profile boundaries before creating a draft desktop release. Review the draft and native acceptance evidence before publishing it. The GitHub release contains desktop packages, manifests and checksums. Signing an executable for Windows distribution is not currently part of this workflow.

The Android output is an explicitly unsigned AAB in a separate Actions artifact. It is not an installable download and is not attached to the desktop release. A separate maintainer-controlled process verifies the reviewed source/artifact, signs with the dedicated upload key and handles Google Play delivery. Never move that key or process into public CI.

Android release builds use R8. Archive the signed `.aab` and its `mapping.txt` together for each version code. The Android build checks that Gradle's mapping matches `BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map` in the bundle. Use that version's map to restore class and method names when investigating a crash report.

## Acceptance before publication

- Review source editions, guide coverage, citations and reuse permissions. Compilation checks structure, not legal currency or every explanation's correctness.
- Install and launch the native Windows and Linux editions. Test an upgrade with existing bookmarks/preferences and verify the reported version/commit afterwards.
- Inspect the Windows banner, welcome/finish artwork and complete licence page in both MSI and EXE. On Linux, check the graphical licence page, Cancel before installation, a confirmed install, and `--console`; unattended tests must pass `--yes` explicitly. Confirm all delivered notice files and runtime legal files remain present.
- Test portable launch from a path containing spaces, profile isolation and an update by copying only `data` into a newly extracted edition.
- Test Android through the chosen Play testing track, including updates that retain the same application ID/signing relationship and increase versionCode.
- Confirm release metadata and actual artifact hashes agree. An off-screen render or successful package build alone is not full platform acceptance.

About reports version, content assembly date and commit. `BiosecurityGuide --verify` prints packaged identity and the resolved profile path without opening the GUI or creating a profile. Treat that profile path as potentially private when sharing logs.

## Failures and retries

Do not bump a version again for an environment failure. Preserve diagnostics and retry the same committed identity in a clean checkout. If source must change after a tag, prepare a new version rather than moving the tag. Never replace published artifacts silently.

The local `.release.lock` serialises preparation/build. Remove a stale lock only after confirming no release command remains active. An untagged reservation blocks another preparation until the existing release is completed or deliberately abandoned through a reviewed change.

Close installed/portable applications before updating. Portable editions include Java and a `.biosecurity-portable` marker; extract a new version to a new folder and copy the old `data` folder while both copies are closed. Keep old data until the update is verified.
