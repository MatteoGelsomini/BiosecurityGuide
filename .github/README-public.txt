PUBLIC GITHUB CI AND DESKTOP RELEASE TEMPLATES
Prepared 2026-12-08 against source f8f714a68f63b904f4c60c34b9cd88cb84876d5e.
These files are prepared locally. No repository, workflow run, tag or release was published.

WHAT TO COPY
Copy only this .github directory into the reviewed BiosecurityGuide source branch.
Keep the local signing tools, private runner configuration and upload key outside
this public repository. A release tag must include these public build helpers.
Do not try to reuse the old v0.3.0 tag for newer source commits.

RUNNERS AND PERMISSIONS
Both workflows use standard GitHub-hosted ubuntu-24.04 and windows-2025 runners.
Their initial jobs also require public repository visibility; these templates
must not consume hosted minutes in a private operations repository.
No public job uses a self-hosted runner, a private machine, signing passwords,
Google Play credentials, repository secrets or an Android upload key.
The ordinary build jobs have contents:read only. Checkout never persists its token.
Only the final manual-release job has contents:write, and it processes build
outputs as data before creating a DRAFT desktop release. It does not run Gradle,
installers or downloaded application code. There is no pull_request_target event.

PUBLIC CI
Pull requests, pushes to main and manual runs execute Java shared/desktop tests,
Android release compilation/full lint, native desktop packaging and artifact checks.
Linux also executes all existing Python delivery/privacy tests and the repository's
redacted Gitleaks 8.30.1 source/history scan. Windows executes portable Python tests;
the existing Linux installer tests use os.uname()/Bash and are intentionally Linux-only.
The public pipeline's tag/hash/archive/profile regression tests run on both OSes.
CI outputs expire after 3 days. They are development artifacts, not published releases.

NATIVE BUILD PREREQUISITES
Java 25 (Temurin) and Python 3.13 are installed using SHA-pinned official actions.
The Gradle wrapper remains authoritative (currently 9.9.3 with a distribution hash).
Android SDK command-line tools come from the standard hosted images; the setup step
accepts SDK licenses and installs platform android-37.2 and build-tools 37.0.0.
The currently documented windows-2025 image contains WiX 3.14.1.8722. Setup checks
candle.exe/light.exe before JDK25 native MSI/EXE packaging; it fails if WiX is absent.
There is no silent hosted/self-hosted fallback or automatic installer dependency upgrade.

RELEASE PROCEDURE
1. Merge and review the workflows and application changes on main. Protect main
   with PR reviews and the two Native linux / Native windows CI checks. Require
   review of .github and release tooling changes, and disable force-push/deletion.
2. Prepare a new version once on a clean reviewed checkout using the existing tool:
     python tools/release.py prepare --expected CURRENT_VERSION --bump minor
   Choose patch/minor/major for the actual change. This commits gradle.properties
   and release.json together and increments Android versionCode once.
3. Review the prepared commit, run the native CI checks, then build/tag that exact
   clean main revision with the existing local tool:
     python tools/release.py build --expected NEW_VERSION --tag
   Publish the reviewed commit and immutable tag only when repository publication
   is authorized. Configure a v* tag ruleset preventing update/deletion; restrict
   tag creation to maintainers. Never move a tag to repair a release.
4. Run "Build reviewed release" from main, entering the existing vX.Y.Z tag and
   full reviewed 40-character SHA. It verifies main ancestry, tag/SHA, reservation,
   versionCode and applicationId before any release build. It does not bump/tag.
5. The workflow creates a new draft only after both native builds and all checks
   pass. It rechecks the public tag, manifest identity, SHA-256 hashes, archive
   VERSION/COMMIT, portable marker and absence of user profiles before uploading.
6. Review native installer/update behavior and editorial content before manually
   publishing the draft. Existing releases are never overwritten. If an initial
   upload failed part-way, inspect the incomplete draft before deliberately
   removing it and retrying the SAME release identity. Never replace published assets.

DRAFT RELEASE DOWNLOADS
Linux: per-user installer .tar.gz and portable .tar.gz.
Windows: native MSI, EXE and portable ZIP.
Each native package includes Java. Platform manifests and SHA256SUMS identify the
version, versionCode, source commit and exact artifact hashes. Packages currently
have no Windows Authenticode signature. Interactive installation, upgrading existing
profiles and portability across different Linux distributions remain acceptance checks.
Linux packaging here is the existing Bash installer archive, not a new DEB/RPM format.

ANDROID BOUNDARY
The public jobs compile Android without signing. Linux additionally produces a
validated unsigned AAB plus receipt.json, in a SEPARATE Actions artifact named
ci-android-unsigned-not-installable or release-android-unsigned-not-installable.
It is never attached to the desktop GitHub release. APKs emitted by release.py are
not promoted to downloads. Public unsigned build outputs cannot be installed as a
normal signed app. Android distribution remains Google Play, through the separate
trusted signing process. This workflow never signs an AAB or uploads to Google Play.
The release AAB receipt includes tag, commit, app ID, versionCode, size and hash; CI
receipts have no release tag. A signer must independently verify all identity and
signature boundaries, not trust a downloaded filename or receipt alone.
Release Actions artifacts expire after 14 days. Download a reviewed unsigned bundle
before expiry if it is needed for signing. No credentials are needed to build it.

GITHUB SETTINGS BEFORE ENABLING
Use read-only workflow-token permissions by default. Keep fork PR workflows subject
to the repository's approval policy. Allow the pinned official actions below; do not
add private secrets to the public repository. Restrict organization self-hosted
runner groups so this public repository cannot use them. Review dependency/action
updates through PRs instead of replacing SHA pins with floating tags.
Protect the main branch and immutable release tags before the first manual release.
No repository settings or rulesets are configured by these files.

PIN PROVENANCE (official release and tag API, checked 2026-12-08)
https://github.com/actions/checkout/releases/tag/v7.0.1
  3d3c42e5aac5ba805825da76410c181273ba90b1
https://github.com/actions/setup-java/releases/tag/v6.3.0
  d1374f8ac74474200d16ef8ecee22c7ae7a51880
https://github.com/actions/setup-python/releases/tag/v7.1.0
  6d4fd22b20465ccc0f7354476588e8df7c9ca0e0
https://github.com/actions/upload-artifact/releases/tag/v7.0.2
  cf430e030ddbb5b0abf93d22962f4752f3646cd9
https://github.com/actions/download-artifact/releases/tag/v8.0.2
  9000827ccba6bdab643e8b6fd33ac0654aef8333
https://github.com/gitleaks/gitleaks/releases/download/v8.30.1/gitleaks_8.30.1_checksums.txt
  Linux x64 archive SHA256: 551f6fc83ea457d62a0d98237cbad105af8d557003051f41f3e7ca7b3f2470eb
https://github.com/google/bundletool/releases/tag/1.18.3
  JAR SHA256: a099cfa1543f55593bc2ed16a70a7c67fe54b1747bb7301f37fdfd6d91028e29
https://github.com/actions/runner-images/blob/main/images/windows/Windows2025-Readme.md
https://github.com/actions/runner-images/blob/main/images/ubuntu/Ubuntu2404-Readme.md
https://docs.oracle.com/en/java/javase/25/jpackage/packaging-overview.html

LOCAL VALIDATION AND LIMITS
Actionlint 1.7.12 passed for both workflows. Public pipeline regression tests passed.
An independent f8f714a source clone completed real Linux Java tests, Android lint,
installer/portable packaging and pinned bundletool AAB validation through the public
build helper. Native Windows and the full GitHub job lifecycle have not run yet.
Actual hosted-image SDK/WiX availability must be confirmed by the first CI run.
No live Actions, GitHub release creation or Google Play operation was performed.
