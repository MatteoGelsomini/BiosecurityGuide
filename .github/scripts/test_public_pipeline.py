import io
import json
import os
from pathlib import Path
import subprocess
import tarfile
import tempfile
import unittest
import zipfile

import release_contract as contract


class ArtifactBoundaryTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.expected = {'version': '0.4.0', 'versionCode': 5, 'commit': 'a'*40}
        for system in ('linux', 'windows'):
            folder = self.root/system
            folder.mkdir()
            if system == 'linux':
                self.archive(folder/'BiosecurityGuide-0.4.0-linux-x86_64.tar.gz', portable=False)
                self.archive(folder/'BiosecurityGuide-0.4.0-linux-x86_64-portable.tar.gz', portable=True)
            else:
                for suffix in ('msi', 'exe'):
                    (folder/f'BiosecurityGuide-0.4.0.{suffix}').write_bytes(b'fixture installer bytes')
                self.archive(folder/'BiosecurityGuide-0.4.0-windows-AMD64-portable.zip', portable=True)
            self.manifest(system)

    def archive(self, path, portable=True, extra=None):
        entries = {'app/VERSION': '0.4.0', 'app/COMMIT': 'a'*40}
        entries['app/.biosecurity-portable' if portable else 'app/install.sh'] = 'fixture'
        entries.update(extra or {})
        if path.suffix == '.zip':
            with zipfile.ZipFile(path, 'w') as archive:
                for name, text in entries.items():
                    archive.writestr(name, text)
        else:
            with tarfile.open(path, 'w:gz') as archive:
                for name, text in entries.items():
                    data = text.encode()
                    item = tarfile.TarInfo(name)
                    item.size = len(data)
                    archive.addfile(item, io.BytesIO(data))

    def manifest(self, system):
        folder = self.root/system
        files = sorted(path for path in folder.iterdir() if path.suffix != '.json')
        (folder/f'release-{system}.json').write_text(json.dumps({**self.expected, 'platform': system,
            'artifacts': [{'file': p.name, 'bytes': p.stat().st_size, 'sha256': contract.digest(p)} for p in files]}))

    def test_complete_platform_sets_are_accepted_as_data(self):
        self.assertEqual(len(contract.verify_desktop(self.root, self.expected)), 7)

    def test_changed_artifact_hash_is_rejected(self):
        (self.root/'windows/BiosecurityGuide-0.4.0.exe').write_bytes(b'tampered')
        with self.assertRaisesRegex(ValueError, 'checksum'):
            contract.verify_desktop(self.root, self.expected)

    def test_manifest_from_another_commit_is_rejected(self):
        with self.assertRaisesRegex(ValueError, 'identity mismatch'):
            contract.verify_desktop(self.root, {**self.expected, 'commit': 'b'*40})

    def test_extra_assets_are_rejected(self):
        (self.root/'linux/unexpected.apk').write_bytes(b'not a desktop download')
        with self.assertRaisesRegex(ValueError, 'unexpected release assets'):
            contract.verify_desktop(self.root, self.expected)

    def test_profile_and_path_traversal_are_rejected_even_with_valid_hashes(self):
        portable = self.root/'windows/BiosecurityGuide-0.4.0-windows-AMD64-portable.zip'
        for name in ('app/data/user.json', 'app/user.json', 'app/DATA/User.JSON', '../outside', '/absolute'):
            with self.subTest(name=name):
                self.archive(portable, extra={name: 'fixture'})
                self.manifest('windows')
                with self.assertRaises(ValueError):
                    contract.verify_desktop(self.root, self.expected)

    def test_runtime_license_symlinks_stay_inside_application_root(self):
        archive = self.root/'linux/BiosecurityGuide-0.4.0-linux-x86_64-portable.tar.gz'
        for target, accepted in [('../java.base/LICENSE', True), ('../../../../../../../outside', False)]:
            self.archive(archive)
            with tarfile.open(archive, 'r:gz') as current:
                existing = [(member, current.extractfile(member).read()) for member in current.getmembers()]
            with tarfile.open(archive, 'w:gz') as updated:
                for member, data in existing:
                    updated.addfile(member, io.BytesIO(data))
                link = tarfile.TarInfo('app/lib/runtime/legal/java.logging/LICENSE')
                link.type = tarfile.SYMTYPE
                link.linkname = target
                updated.addfile(link)
            self.manifest('linux')
            if accepted:
                contract.verify_desktop(self.root, self.expected)
            else:
                with self.assertRaisesRegex(ValueError, 'Unsafe archive symlink'):
                    contract.verify_desktop(self.root, self.expected)

    def test_archive_identity_is_checked_independently_of_manifest_hashes(self):
        portable = self.root/'windows/BiosecurityGuide-0.4.0-windows-AMD64-portable.zip'
        self.archive(portable, extra={'app/COMMIT': 'b'*40})
        self.manifest('windows')
        with self.assertRaisesRegex(ValueError, 'Archive identity'):
            contract.verify_desktop(self.root, self.expected)


class ReleaseTagTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.remote = self.root/'remote'
        self.remote.mkdir()
        self.command('git', 'init', '--quiet', '--initial-branch=main', str(self.remote))
        self.command('git', '-C', str(self.remote), 'config', 'user.name', 'Fixture')
        self.command('git', '-C', str(self.remote), 'config', 'user.email', 'fixture@example.invalid')
        (self.remote/'androidApp').mkdir()
        (self.remote/'androidApp/build.gradle').write_text(f"applicationId = '{contract.PACKAGE}'")
        (self.remote/'gradle.properties').write_text('app.version=0.4.0\napp.versionCode=5\n')
        (self.remote/'release.json').write_text(json.dumps({'version': '0.4.0', 'versionCode': 5}))
        self.command('git', '-C', str(self.remote), 'add', '.')
        self.command('git', '-C', str(self.remote), 'commit', '--quiet', '-m', 'Fixture')
        self.commit = self.command('git', '-C', str(self.remote), 'rev-parse', 'HEAD')
        self.command('git', '-C', str(self.remote), 'tag', 'v0.4.0')
        self.checkout = self.root/'checkout'
        self.command('git', 'clone', '--quiet', '--no-local', str(self.remote), str(self.checkout))
        original = Path.cwd()
        os.chdir(self.checkout)
        self.addCleanup(os.chdir, original)

    @staticmethod
    def command(*args):
        return subprocess.check_output(args, text=True, stderr=subprocess.DEVNULL).strip()

    def test_exact_main_tag_is_accepted(self):
        identity = contract.verify_tag('v0.4.0', self.commit)
        self.assertEqual(identity['version'], '0.4.0')
        self.assertEqual(identity['commit'], self.commit)

    def test_prototype_application_id_is_rejected(self):
        (self.remote/'androidApp/build.gradle').write_text("applicationId = 'com.matteogelsomini.biosecurityguide'")
        (self.remote/'gradle.properties').write_text('app.version=0.4.1\napp.versionCode=6\n')
        (self.remote/'release.json').write_text(json.dumps({'version': '0.4.1', 'versionCode': 6}))
        self.command('git', '-C', str(self.remote), 'add', '.')
        self.command('git', '-C', str(self.remote), 'commit', '--quiet', '-m', 'Wrong application identity fixture')
        commit = self.command('git', '-C', str(self.remote), 'rev-parse', 'HEAD')
        self.command('git', '-C', str(self.remote), 'tag', 'v0.4.1')
        with self.assertRaisesRegex(ValueError, 'application ID'):
            contract.verify_tag('v0.4.1', commit)

    def test_wrong_sha_and_malformed_inputs_are_rejected(self):
        for tag, commit in [('v0.4.0', '0'*40), ('v0.4.0;touch outside', self.commit), ('main', self.commit), ('v0.4.0', 'HEAD')]:
            with self.subTest(tag=tag, commit=commit), self.assertRaises(ValueError):
                contract.verify_tag(tag, commit)

    def test_release_reservation_mismatch_is_rejected(self):
        (self.remote/'gradle.properties').write_text('app.version=0.5.0\napp.versionCode=6\n')
        (self.remote/'release.json').write_text(json.dumps({'version': '0.5.0', 'versionCode': 7}))
        self.command('git', '-C', str(self.remote), 'add', '.')
        self.command('git', '-C', str(self.remote), 'commit', '--quiet', '-m', 'Conflicting reservation')
        commit = self.command('git', '-C', str(self.remote), 'rev-parse', 'HEAD')
        self.command('git', '-C', str(self.remote), 'tag', 'v0.5.0')
        with self.assertRaisesRegex(ValueError, 'reservation differ'):
            contract.verify_tag('v0.5.0', commit)

    def test_tag_outside_main_history_is_rejected(self):
        self.command('git', '-C', str(self.remote), 'checkout', '--quiet', '-b', 'feature')
        (self.remote/'feature.txt').write_text('not on main')
        self.command('git', '-C', str(self.remote), 'add', '.')
        self.command('git', '-C', str(self.remote), 'commit', '--quiet', '-m', 'Feature')
        commit = self.command('git', '-C', str(self.remote), 'rev-parse', 'HEAD')
        self.command('git', '-C', str(self.remote), 'tag', 'v0.5.0')
        with self.assertRaises(subprocess.CalledProcessError):
            contract.verify_tag('v0.5.0', commit)


if __name__ == '__main__':
    unittest.main()
