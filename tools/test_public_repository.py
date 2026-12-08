"""Integration checks against real temporary Git indexes and the pinned scanner."""
from pathlib import Path
import os
import secrets
import subprocess
import tempfile
import unittest
from unittest.mock import patch

import check_public_repository as audit


class PublicRepositoryTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory(prefix="biosecurity-audit-test-", dir="/tmp" if os.name == "posix" else None)
        self.addCleanup(self.temporary.cleanup)
        self.repo = Path(self.temporary.name)
        self.git("init", "-q")
        self.git("config", "user.name", "Audit fixture")
        self.git("config", "user.email", "fixture@example.invalid")
        self.git("config", "core.hooksPath", str(self.repo / "no-hooks"))

    def git(self, *args):
        result = subprocess.run(["git", "-C", str(self.repo), *args], capture_output=True)
        self.assertEqual(result.returncode, 0, "Fixture Git command failed")
        return result.stdout

    def stage(self, name, content):
        path = self.repo / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(content.encode() if isinstance(content, str) else content)
        self.git("add", "-f", "--", name)

    def token(self):
        # Generated synthetic test material; never a real credential or a literal checked-in token.
        return "gh" + "p_" + secrets.token_hex(18)

    def test_clean_index_does_not_scan_unstaged_or_untracked_private_material(self):
        self.stage("Guide.java", "class Guide {}\n")
        (self.repo / "Guide.java").write_text(self.token())
        (self.repo / "Certs").mkdir()
        (self.repo / "Certs" / "personal.pdf").write_text(self.token())
        result = audit.check(self.repo)
        self.assertTrue(result["passed"])
        self.assertEqual(result["indexFiles"], 1)

    def test_staged_secret_is_detected_after_working_file_is_cleaned(self):
        token = self.token()
        self.stage("sample.txt", "credential=" + token + "\n")
        (self.repo / "sample.txt").write_text("clean working copy\n")
        result = audit.check(self.repo)
        self.assertFalse(result["passed"])
        self.assertTrue(any(finding["rule"] == "github-pat" for finding in result["findings"]))
        self.assertTrue(all(token not in str(finding) for finding in result["findings"]), "Report exposed fixture contents")

    def test_force_added_private_paths_are_rejected(self):
        self.stage(".gitignore", ".env*\n*.jks\nCerts/\n")
        for name in [".env.production", "release.jks", "CERTIFICATES/personal.pdf", "Certs/private.txt", "data/user.json"]:
            self.stage(name, "not a credential\n")
        result = audit.check(self.repo)
        rejected = {name for finding in result["findings"] if finding["rule"] == "private-or-generated-path" for name in finding["files"]}
        self.assertEqual(len(rejected), 5)
        self.assertFalse(result["passed"])

    def test_repository_config_and_inline_allow_cannot_hide_a_secret(self):
        self.stage(".gitleaks.toml", '[allowlist]\npaths = [".*"]\n')
        self.stage("sample.txt", "credential=" + self.token() + " # gitleaks:allow\n")
        result = audit.check(self.repo)
        self.assertFalse(result["passed"])
        self.assertTrue(any(finding["rule"] == "github-pat" for finding in result["findings"]))

    def test_symlinks_submodules_and_unknown_binary_or_archive_are_rejected(self):
        self.stage("normal.txt", "guide\n")
        blob = self.git("hash-object", "normal.txt").decode().strip()
        self.git("update-index", "--add", "--cacheinfo", "120000," + blob + ",link")
        self.git("update-index", "--add", "--cacheinfo", "160000," + blob + ",module")
        self.stage("new-icon.png", b"\x00\x01\xff")
        self.stage("archive.zip", "not a real archive")
        result = audit.check(self.repo)
        rules = [finding["rule"] for finding in result["findings"]]
        self.assertEqual(rules.count("non-regular-or-unmerged-entry"), 2)
        self.assertIn("unreviewed-binary", rules)
        self.assertIn("private-or-generated-path", rules)

    def test_changed_reviewed_binary_requires_a_new_review(self):
        self.stage("gradle/wrapper/gradle-wrapper.jar", "changed wrapper\n")
        result = audit.check(self.repo)
        self.assertFalse(result["passed"])
        self.assertIn("binary-needs-review", [finding["rule"] for finding in result["findings"]])

    def test_deleted_secret_is_still_detected_in_history(self):
        self.stage("sample.txt", "credential=" + self.token() + "\n")
        self.git("commit", "-qm", "Fixture initial content")
        self.git("rm", "sample.txt")
        self.git("commit", "-qm", "Remove fixture content")
        result = audit.check(self.repo, history=True)
        self.assertEqual(result["historyCommits"], 2)
        self.assertFalse(result["passed"])
        self.assertTrue(any(finding["check"] == "history" for finding in result["findings"]))

    def test_deleted_personal_document_path_is_rejected_even_without_a_token(self):
        self.stage("Certs/document.pdf", "not a credential\n")
        self.git("commit", "-qm", "Fixture document")
        self.git("rm", "Certs/document.pdf")
        self.git("commit", "-qm", "Remove fixture document")
        result = audit.check(self.repo, history=True)
        self.assertFalse(result["passed"])
        self.assertTrue(any(finding["rule"] == "private-or-generated-path" and finding["check"] == "history"
                            for finding in result["findings"]))

    def test_unreachable_objects_and_commit_messages_are_scanned(self):
        self.stage("normal.txt", "guide\n")
        self.git("commit", "-qm", "credential=" + self.token())
        unreachable = self.repo / "orphan.txt"
        unreachable.write_text("credential=" + self.token() + "\n")
        self.git("hash-object", "-w", "orphan.txt")
        result = audit.check(self.repo, all_objects=True)
        self.assertFalse(result["passed"])
        self.assertEqual(result["objectsScanned"]["commit"], 1)
        self.assertGreaterEqual(sum(finding["check"] == "all-objects" for finding in result["findings"]), 2)

    def test_missing_scanner_fails_closed(self):
        with patch.dict(os.environ, {"GITLEAKS_BINARY": str(self.repo / "absent-gitleaks")}):
            with self.assertRaises(audit.CheckError):
                audit.check(self.repo)

    def test_cli_redacts_findings(self):
        token = self.token()
        self.stage("sample.txt", "credential=" + token + "\n")
        result = subprocess.run([os.sys.executable, str(Path(audit.__file__).resolve()), "--repo", str(self.repo)], capture_output=True, text=True)
        self.assertEqual(result.returncode, 1)
        self.assertIn("github-pat", result.stderr)
        self.assertTrue(token not in result.stdout + result.stderr, "CLI exposed fixture contents")


if __name__ == "__main__":
    unittest.main()
