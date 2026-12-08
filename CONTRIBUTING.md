# Contributing

Use a focused issue or pull request to describe the problem, the proposed change and how it was checked. The app uses English and Australian spelling. Keep unrelated changes in separate pull requests.

## Choose the right route

- Bugs: include the app version/commit from About, platform, expected behaviour and a minimal reproduction.
- Content corrections: identify the topic or question and cite an official source, edition/date and relevant page, condition or section. Say when a source may be superseded.
- Features: describe the user task and a concrete example before proposing interface details.
- Security concerns or exposed credentials: use the private route in [SECURITY.md](SECURITY.md).

Public issues and pull requests are visible to everyone. Use fictional examples. Remove names, addresses, employer/customer information, consignment identifiers, personal certificates, signatures, tokens and keys from text, logs and screenshots. Do not upload full source PDFs or completed forms.

## Code changes

Read [DEVELOPMENT.md](docs/DEVELOPMENT.md) and [VISUAL_DESIGN.md](docs/VISUAL_DESIGN.md). Application code is Java; Gradle scripts use Groovy. Keep Android and desktop behaviour consistent while respecting their different native controls.

Preserve topic IDs and the stored profile format so existing bookmarks and preferences remain usable. Do not change the Android application ID, Windows upgrade UUID, launcher names or profile paths as an incidental refactor.

Add or update tests for changed behaviour where they catch a real regression. A successful desktop render does not demonstrate Android device behaviour or native Windows installation. State what was actually tested.

## Content changes

Follow [CONTENT_GUIDE.md](content/CONTENT_GUIDE.md). Use official sources and retain exact values, conditions and the distinction between must, should and may. Do not fill gaps with assumptions or present a scope overview as a complete operating checklist.

Check each source's reuse terms. Record attribution and identify adaptations. Government logos, third-party material and personal or completed records are not automatically reusable. New illustrations need provenance, reviewed pixels/metadata and an individually reviewed hash; generated illustrations must remain clearly labelled.

Keep quiz answers traceable to the guide and source. Multiple-answer questions require the complete correct selection. Changes must preserve the three quiz tracks and the 80% pass threshold unless an intentional behaviour change is reviewed.

## Before committing

Install [Gitleaks 8.30.1](https://github.com/gitleaks/gitleaks/releases/tag/v8.30.1), the version required by `tools/check_public_repository.py`, on `PATH` (or set `GITLEAKS_BINARY` to its executable), then enable the repository hooks in each clone:

```bash
git config --local core.hooksPath .githooks
python3 tools/check_public_repository.py --history --all-objects
```

Review `git diff` and the staged files as well. Hooks and automated scans reduce risk; they cannot prove the absence of every unknown secret or personal detail. The guard rejects private/generated paths, symlinks and unreviewed binaries, including files forced past `.gitignore`. Do not bypass the checks or add broad binary/secret allowlists.

The pre-commit hook scans the complete staged snapshot. The reviewed binary allowlist includes the pinned Gradle wrapper, application icons, individually reviewed illustration hashes and the four unchanged Roboto font files documented in [font provenance](licenses/Roboto.provenance.json). Gradle wrapper and distribution checksums are pinned to the official 9.9.3 artifacts. Review new binary content and metadata before changing an individual allowlist entry.

The pre-push hook also scans local history and Git objects, including commit/tag messages and unreachable objects. Checks fail closed when the scanner is missing or fails. Temporary scan snapshots and redacted scanner logs are removed after the check; terminal results identify locations without printing matching values. Repository allowlists and inline `gitleaks:allow` comments do not disable this scan. Hooks are local, so install them in each clone and rerun the complete command before publication. These commands do not configure a remote.

Run the checks appropriate to the change and report their results in the pull request. Linux delivery tests and Windows packaging have different prerequisites; see the development guide. Public CI runs on standard GitHub-hosted runners with read-only build permissions and no signing credentials.

## Licences and releases

Submit only work you may contribute under the project's applicable licences: MIT for code/original interface assets and CC BY 4.0 for original guide text. Existing third-party material keeps its own terms. Describe additional attribution or licensing requirements in the pull request.

Release preparation is a maintainer task. Do not bump versions, move tags or add generated installers to a normal feature pull request. See [RELEASING.md](docs/RELEASING.md). Dependency updates require review and passing checks; there is no automatic merge policy.
