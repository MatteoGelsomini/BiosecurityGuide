#!/usr/bin/env python3
"""Check the complete Git index before committing; never read local source archives.

Gitleaks output stays in an owner-only temporary directory. Only rule IDs, paths,
line numbers and counts are printed or exported. This is a detection gate, not a
proof that arbitrary personal information or unknown secrets cannot be present.
"""
from __future__ import annotations

import argparse
from collections import Counter
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import shutil
import subprocess
import sys
import tempfile

GITLEAKS_VERSION = "8.30.1"
WORKSPACE_GITLEAKS = Path("/work/tools/gitleaks") / GITLEAKS_VERSION / "gitleaks"
# Binary changes require an explicit review, including metadata, before these hashes change.
REVIEWED_BINARIES = {
    "gradle/wrapper/gradle-wrapper.jar": "621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8",
    "design/icon-256.png": "aa6f93dd0c3a22599ebd86d4fc75ecb3f6c9316f835f586e9bdc8f4dd482c318",
    "design/icon-512.png": "c76c1136912b125b8a81a7a1ac38d33674efc2d14ba6e67ffcabd021c7c126de",
    "desktopApp/src/main/resources/icon.png": "aa6f93dd0c3a22599ebd86d4fc75ecb3f6c9316f835f586e9bdc8f4dd482c318",
    "packaging/linux/icon.png": "c76c1136912b125b8a81a7a1ac38d33674efc2d14ba6e67ffcabd021c7c126de",
    "packaging/windows/icon.ico": "ce3b68d798d7b3f11b5d86d434d8bcdc2e78530a36f61f154a89224d308c79b6",
    'content/media/risk-material-examples.png': '3f42a2ee1908380a6e8b1bda9ae03ba4084d129b1ed3a8a37f9189cdab100c05',
    'content/media/ethyl-formate-single-container.png': '2c5c87fc05040eb236865fc084fdf207e73cc5b6c2f0c0772165e777f9677684',
    'content/media/ethyl-formate-multiple-containers.png': 'a12ade567ca492de37a292e5979a2ed0fa93ef048af022a1f6ce2a067ffc1c2a',
    'content/media/brm-record-field-groups.png': '38514ba5316b4dac3e40a3a20ab3178db7dcd3b61a223cedbd9945edb6b2d942',
    'content/media/treatment-document-workflow.png': 'edb32e97e0a0229ee49d974f20d0495fd435ab502252dba506036b491a0fdf5f',
    # Public product artwork and screenshots, reviewed before first publication.
    "docs/images/android-glossary.png": "3ab9b6deec1d8d15f03d583e5d53ae2c79adb215a665890e9bfee20dc50ee892",
    "docs/images/biosecurity-guide-au.png": "be3f66c5167a91b2a133bb90d5e5b030c82a898265aa1d37ca8394a9b9d55c8b",
    "docs/images/desktop-home.png": "7af3109f85234b7d951316458f06beff65010ae662209d88098c7a63d56684c1",
    "docs/images/desktop-settings-dark.png": "8612c2a6968f279fd9afc5df20681fc1a05c03f532b8b40150c935626477fb9c",
    "docs/images/android-settings-ocean.png": "83d077e6ce35dc416f6da998b4bfadf3c7210e41d77e4d94abea06e5d78a2be6",
    # Roboto 3.016, SIL OFL 1.1, unchanged from the official release; see licenses/Roboto.provenance.json.
    'desktopApp/src/main/resources/fonts/Roboto-Regular.ttf': 'a6ec0ffaad7339c18c90c6a9728465e9003ae725a8769401af356a8afe523690',
    'desktopApp/src/main/resources/fonts/Roboto-Bold.ttf': '07ee011e62fd0dd0639f730fe20f6a49e325ecc1110134fadfb0062acdee3772',
    'desktopApp/src/main/resources/fonts/Roboto-Italic.ttf': '0efc07ef597e416675d3bb82585d78f93558d76f7aa692f12ff1e857a81c3db4',
    'desktopApp/src/main/resources/fonts/Roboto-BoldItalic.ttf': '2c7542955f0edc8801e4c3aff3f3421af9c451f807081669902f93fddb900202',
}
PRIVATE_PARTS = {
    ".git", ".ssh", ".aws", ".azure", ".gnupg", ".gradle", ".idea",
    ".source-text", ".dev-build", "build", "dist", "node_modules", "__pycache__",
    "certs", "certificates", "credentials", "secrets", "private", "backups",
}
PRIVATE_NAMES = {
    "local.properties", "keystore.properties", "release-signing.properties",
    "user.json", "credentials.json", "credentials.xml", "secrets.json", "secrets.yaml",
    "secrets.yml", "token.json", "tokens.json", ".netrc", ".npmrc", ".pypirc",
    "id_rsa", "id_ed25519", "id_ecdsa", "id_dsa",
}
PRIVATE_SUFFIXES = {
    ".keystore", ".jks", ".p12", ".pfx", ".pem", ".key", ".der", ".crt", ".cer",
    ".pdf", ".doc", ".docx", ".rtf", ".xls", ".xlsx", ".csv", ".log", ".bak",
    ".sqlite", ".sqlite3", ".db", ".dump", ".sql", ".pyc",
}
ARCHIVE_SUFFIXES = {".zip", ".jar", ".apk", ".aab", ".exe", ".msi", ".tar", ".gz", ".xz", ".bz2", ".7z", ".rar"}


class CheckError(Exception):
    pass


def git(repo: Path, *args: str) -> bytes:
    result = subprocess.run(["git", "-C", str(repo), *args], capture_output=True)
    if result.returncode:
        raise CheckError("Git could not read the requested index or objects; no commit is allowed.")
    return result.stdout


def forbidden_path(name: str) -> bool:
    path = PurePosixPath(name)
    parts = [part.casefold() for part in path.parts]
    if path.is_absolute() or ".." in parts or "\\" in name:
        return True
    base = parts[-1] if parts else ""
    return (any(part in PRIVATE_PARTS for part in parts)
            or base in PRIVATE_NAMES or base == ".env" or base.startswith(".env.")
            or base.endswith(".env") or base.startswith("service-account")
            or base.startswith("client_secret")
            or path.suffix.casefold() in PRIVATE_SUFFIXES
            or (path.suffix.casefold() in ARCHIVE_SUFFIXES and name not in REVIEWED_BINARIES))


def scanner() -> str:
    explicit = os.environ.get("GITLEAKS_BINARY")
    executable = explicit or shutil.which("gitleaks") or (str(WORKSPACE_GITLEAKS) if WORKSPACE_GITLEAKS.is_file() else None)
    if not executable:
        raise CheckError(f"Install Gitleaks {GITLEAKS_VERSION} on PATH, or set GITLEAKS_BINARY to its executable.")
    try:
        version = subprocess.run([executable, "version"], capture_output=True, text=True, timeout=10)
    except (OSError, subprocess.TimeoutExpired):
        raise CheckError("Gitleaks could not start; the check fails closed.") from None
    if version.returncode or version.stdout.strip().removeprefix("v") != GITLEAKS_VERSION:
        raise CheckError(f"Gitleaks {GITLEAKS_VERSION} is required; review a version change before updating the pin.")
    return executable


def run_scan(executable: str, temporary: Path, label: str, command: list[str], names: dict[str, list[str]]) -> list[dict]:
    config = temporary / "scanner.toml"
    config.write_text("[extend]\nuseDefault = true\n", encoding="utf-8")
    report = temporary / (label + ".json")
    # Explicit flags override repository configuration, .gitleaksignore and inline allow comments.
    args = [executable, "--no-banner", "--no-color", "--redact=100", "--ignore-gitleaks-allow",
            "--config", str(config), "--gitleaks-ignore-path", str(temporary / "absent-ignore-file"),
            "--max-archive-depth", "3", "--max-decode-depth", "5", "--report-format", "json",
            "--report-path", str(report), *command]
    env = {key: value for key, value in os.environ.items() if not key.startswith("GITLEAKS_")}
    try:
        result = subprocess.run(args, cwd=temporary, env=env, capture_output=True, timeout=180)
    except (OSError, subprocess.TimeoutExpired):
        raise CheckError("Gitleaks did not complete; the check fails closed.") from None
    if result.returncode not in (0, 1) or not report.is_file():
        raise CheckError("Gitleaks failed; private scanner diagnostics were not printed.")
    try:
        findings = json.loads(report.read_text(encoding="utf-8"))
    except (ValueError, OSError):
        raise CheckError("Gitleaks returned an unreadable report; the check fails closed.") from None
    if not isinstance(findings, list) or (result.returncode == 1 and not findings):
        raise CheckError("Gitleaks returned inconsistent results; the check fails closed.")
    safe = []
    for finding in findings:
        source = str(finding.get("File", "unknown"))
        original = names.get(Path(source).name, [source])
        safe.append({"check": label, "rule": str(finding.get("RuleID", "unknown")),
                     "files": original, "line": int(finding.get("StartLine", 0))})
    return safe


def check(repo: Path, history: bool = False, all_objects: bool = False) -> dict:
    repo = Path(os.fsdecode(git(repo, "rev-parse", "--show-toplevel")).strip())
    executable = scanner()
    summary = {"scanner": "gitleaks", "scannerVersion": GITLEAKS_VERSION,
               "indexFiles": 0, "historyCommits": 0, "historyPaths": 0, "objectsScanned": {}, "findings": []}
    # On POSIX explicitly avoid TMPDIR pointing into the shared workspace.
    with tempfile.TemporaryDirectory(prefix="biosecurity-secret-check-", dir="/tmp" if os.name == "posix" else None) as temporary_name:
        temporary = Path(temporary_name)
        snapshot = temporary / "index"
        snapshot.mkdir(mode=0o700)
        names: dict[str, list[str]] = {}
        for record in git(repo, "ls-files", "--stage", "-z").split(b"\0"):
            if not record:
                continue
            fields, raw_name = record.split(b"\t", 1)
            mode, oid, stage = fields.decode("ascii").split()
            name = os.fsdecode(raw_name)
            summary["indexFiles"] += 1
            if stage != "0" or mode not in ("100644", "100755"):
                summary["findings"].append({"check": "index", "rule": "non-regular-or-unmerged-entry", "files": [name]})
                continue
            if forbidden_path(name):
                summary["findings"].append({"check": "index", "rule": "private-or-generated-path", "files": [name]})
            data = git(repo, "cat-file", "blob", oid)
            if name in REVIEWED_BINARIES:
                if hashlib.sha256(data).hexdigest() != REVIEWED_BINARIES[name]:
                    summary["findings"].append({"check": "index", "rule": "binary-needs-review", "files": [name]})
            else:
                try:
                    data.decode("utf-8")
                    if b"\0" in data:
                        raise UnicodeError()
                except UnicodeError:
                    summary["findings"].append({"check": "index", "rule": "unreviewed-binary", "files": [name]})
            # Synthetic paths avoid default scanner path exclusions for e.g. fixtures or vendors.
            target = oid + (".jar" if name.endswith(".jar") else ".txt")
            names.setdefault(target, []).append(name)
            (snapshot / target).write_bytes(data)
        summary["findings"].extend(run_scan(executable, temporary, "index", ["dir", str(snapshot)], names))
        if history:
            revisions = git(repo, "rev-list", "--all").splitlines()
            summary["historyCommits"] = len(revisions)
            historical_paths = set()
            for revision in revisions:
                historical_paths.update(os.fsdecode(name) for name in
                    git(repo, "ls-tree", "-rz", "--name-only", revision.decode("ascii")).split(b"\0") if name)
            summary["historyPaths"] = len(historical_paths)
            for name in sorted(historical_paths):
                if forbidden_path(name):
                    summary["findings"].append({"check": "history", "rule": "private-or-generated-path", "files": [name]})
            if revisions:
                summary["findings"].extend(run_scan(executable, temporary, "history",
                    ["git", str(repo), "--log-opts=--all --full-history --no-ext-diff --no-textconv"], {}))
        if all_objects:
            objects = temporary / "objects"
            objects.mkdir(mode=0o700)
            counts: Counter = Counter()
            for line in git(repo, "cat-file", "--batch-all-objects", "--batch-check=%(objectname) %(objecttype)").splitlines():
                oid, kind = line.decode("ascii").split()
                if kind in ("blob", "commit", "tag"):
                    counts[kind] += 1
                    (objects / (oid + "." + kind)).write_bytes(git(repo, "cat-file", kind, oid))
            summary["objectsScanned"] = dict(counts)
            summary["findings"].extend(run_scan(executable, temporary, "all-objects", ["dir", str(objects)], {}))
    summary["passed"] = not summary["findings"]
    return summary


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", type=Path, default=Path.cwd())
    parser.add_argument("--history", action="store_true", help="also scan every commit reachable from local refs")
    parser.add_argument("--all-objects", action="store_true", help="also scan blobs and metadata, including unreachable objects")
    parser.add_argument("--report", type=Path, help="write counts and redacted finding locations only")
    args = parser.parse_args()
    try:
        result = check(args.repo, args.history, args.all_objects)
        if args.report:
            args.report.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
        if not result["passed"]:
            print("Public repository check FAILED. Review the listed issues before committing.", file=sys.stderr)
            for finding in result["findings"]:
                print(json.dumps(finding, ensure_ascii=True), file=sys.stderr)
            return 1
        print(f"Public repository check passed: {result['indexFiles']} indexed files; Gitleaks {GITLEAKS_VERSION}; no findings.")
        if args.history or args.all_objects:
            print(f"History: {result['historyCommits']} commits; Git objects: {json.dumps(result['objectsScanned'], sort_keys=True)}.")
        return 0
    except (CheckError, OSError) as error:
        # OSError text can contain private file paths; keep diagnostics generic.
        print(str(error) if isinstance(error, CheckError) else "Repository check could not complete; no commit is allowed.", file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main())
