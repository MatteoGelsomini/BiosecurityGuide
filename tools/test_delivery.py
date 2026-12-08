import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
from unittest.mock import patch

import release

ROOT = Path(__file__).resolve().parents[1]


class LinuxInstallerTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.data = self.root / 'data with spaces and %'
        self.env = dict(os.environ, XDG_DATA_HOME=str(self.data))

    def bundle(self, version, label=None):
        dest = self.root / (label or version)
        (dest / 'BiosecurityGuide/bin').mkdir(parents=True)
        (dest / 'BiosecurityGuide/lib').mkdir()
        (dest / 'BiosecurityGuide/bin/BiosecurityGuide').write_text('test app ' + version)
        (dest / 'BiosecurityGuide/lib/BiosecurityGuide.png').write_bytes(b'test icon')
        (dest / 'VERSION').write_text(version + '\n')
        (dest / 'ARCH').write_text(os.uname().machine + '\n')
        shutil.copy2(ROOT / 'packaging/linux/install.sh', dest / 'install.sh')
        self.checksums(dest)
        return dest

    def checksums(self, dest):
        rows = [f'{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.relative_to(dest).as_posix()}'
                for p in sorted(dest.rglob('*')) if p.is_file() and p.name != 'SHA256SUMS']
        (dest / 'SHA256SUMS').write_text('\n'.join(rows) + '\n')

    def install(self, bundle, success=True):
        result = subprocess.run(['bash', str(bundle / 'install.sh')], env=self.env, capture_output=True, text=True)
        self.assertEqual(result.returncode == 0, success, result.stdout + result.stderr)

    def test_upgrade_preserves_data_and_rejects_downgrade_or_conflicting_version(self):
        first = self.bundle('0.1.0')
        self.install(first)
        user = self.data / 'BiosecurityGuide/user.json'
        user.parent.mkdir()
        original = '{"bookmarks":["aa-class-1-1"],"theme":"Dark"}'
        user.write_text(original)
        second = self.bundle('0.2.0')
        self.install(second)
        self.install(second)  # Same artifact is idempotent.
        self.assertEqual(user.read_text(), original)
        self.assertEqual((self.data / 'BiosecurityGuide-app/current/VERSION').read_text(), '0.2.0\n')
        self.assertTrue((self.data / 'BiosecurityGuide-app/releases/0.1.0').is_dir())
        self.install(first, success=False)
        conflict = self.bundle('0.2.0', 'conflict')
        (conflict / 'BiosecurityGuide/bin/BiosecurityGuide').write_text('different binary')
        self.checksums(conflict)
        self.install(conflict, success=False)
        desktop = (self.data / 'applications/biosecurity-guide.desktop').read_text()
        self.assertIn('Exec="', desktop)
        self.assertIn('spaces and %%', desktop)

    def test_corrupt_package_never_replaces_working_version(self):
        self.install(self.bundle('1.0.0'))
        broken = self.bundle('1.1.0')
        (broken / 'BiosecurityGuide/bin/BiosecurityGuide').write_text('tampered')
        self.install(broken, success=False)
        self.assertEqual((self.data / 'BiosecurityGuide-app/current/VERSION').read_text(), '1.0.0\n')


class ReleaseIdentityTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.patch = patch.object(release, 'ROOT', self.root)
        self.patch.start()
        self.addCleanup(self.patch.stop)
        self.git('init', '-q')
        self.git('config', 'user.name', 'Delivery Test')
        self.git('config', 'user.email', 'delivery-test@example.invalid')
        (self.root / '.gitignore').write_text('.release.lock\n')
        (self.root / 'gradle.properties').write_text('app.version=0.1.0\napp.versionCode=1\n')
        self.git('add', '.')
        self.git('commit', '-qm', 'Initial test')

    def git(self, *args):
        return subprocess.check_output(['git', *args], cwd=self.root, text=True).strip()

    def test_prepare_increments_once_and_rejects_stale_or_pending_release(self):
        with release.release_lock():
            release.prepare('0.1.0', 'minor')
        self.assertEqual(release.versions(), ('0.2.0', 2))
        self.assertEqual(self.git('status', '--porcelain'), '')
        with self.assertRaises(ValueError):
            release.prepare('0.1.0', 'patch')
        with self.assertRaises(ValueError):
            release.prepare('0.2.0', 'patch')
        self.assertEqual(release.versions(), ('0.2.0', 2))

    def test_dirty_checkout_and_concurrent_preparation_are_rejected(self):
        (self.root / 'unrelated.txt').write_text('user work')
        with self.assertRaises(ValueError):
            release.prepare('0.1.0', 'patch')
        with release.release_lock():
            with self.assertRaises(FileExistsError):
                with release.release_lock():
                    pass
        self.assertEqual(release.versions(), ('0.1.0', 1))

    def test_conflicting_tag_blocks_build(self):
        old = self.git('rev-parse', 'HEAD')
        release.prepare('0.1.0', 'minor')
        self.git('tag', 'v0.2.0', old)
        with self.assertRaisesRegex(ValueError, 'different commit'):
            release.build('0.2.0', False)

    def test_semver_and_msi_limits(self):
        self.assertEqual(release.bump('0.2.3', 'patch'), '0.2.4')
        self.assertEqual(release.bump('0.2.3', 'major'), '1.0.0')
        for value in ['01.2.3', '1.2', '1.2.3-rc.1', '255.0.0']:
            with self.assertRaises(ValueError):
                release.bump(value, 'major')


if __name__ == '__main__':
    unittest.main()
