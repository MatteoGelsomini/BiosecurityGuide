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
        self.env.pop('DISPLAY', None)

    def bundle(self, version, label=None):
        dest = self.root / (label or version)
        (dest / 'BiosecurityGuide/bin').mkdir(parents=True)
        (dest / 'BiosecurityGuide/lib').mkdir()
        (dest / 'BiosecurityGuide/bin/BiosecurityGuide').write_text('test app ' + version)
        (dest / 'BiosecurityGuide/lib/BiosecurityGuide.png').write_bytes(b'test icon')
        (dest / 'VERSION').write_text(version + '\n')
        (dest / 'COMMIT').write_text('fixture\n')
        (dest / 'ARCH').write_text(os.uname().machine + '\n')
        (dest / 'INSTALL-LICENCES.txt').write_text('Fixture licence notices. No extra licence terms.\n')
        shutil.copy2(ROOT / 'packaging/linux/install.sh', dest / 'install.sh')
        self.checksums(dest)
        return dest

    def checksums(self, dest):
        rows = [f'{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.relative_to(dest).as_posix()}'
                for p in sorted(dest.rglob('*')) if p.is_file() and p.name != 'SHA256SUMS']
        (dest / 'SHA256SUMS').write_text('\n'.join(rows) + '\n')

    def install(self, bundle, success=True):
        result = subprocess.run(['bash', str(bundle / 'install.sh'), '--console', '--yes'], env=self.env, capture_output=True, text=True)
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

    def test_unattended_install_requires_explicit_yes_before_any_directory_is_created(self):
        bundle = self.bundle('1.0.0')
        result = subprocess.run(['bash', str(bundle / 'install.sh'), '--console'], env=self.env,
                                input='', capture_output=True, text=True)
        self.assertEqual(result.returncode, 2, result.stderr)
        self.assertFalse(self.data.exists())
        self.assertIn('--yes', result.stderr)

    def test_console_cancel_does_not_create_installation_or_profile(self):
        bundle = self.bundle('1.0.0')
        master, slave = os.openpty()
        try:
            process = subprocess.Popen(['bash', str(bundle / 'install.sh'), '--console'], env=self.env,
                                       stdin=slave, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
            os.write(master, b'n\n')
            stdout, stderr = process.communicate(timeout=15)
            self.assertEqual(process.returncode, 0, stdout + stderr)
            self.assertIn('Fixture licence notices', stdout)
            self.assertIn('Installation cancelled', stdout)
            self.assertFalse(self.data.exists())
        finally:
            os.close(master)
            os.close(slave)

    def test_gui_dispatch_uses_literal_bundle_path_and_cancel_leaves_no_data(self):
        bundle = self.bundle('1.0.0', 'bundle with spaces $(not-a-command)')
        launcher = bundle / 'BiosecurityGuide/bin/BiosecurityGuide'
        launcher.write_text('#!/bin/bash\nprintf "<%s>\\n" "$@"\n')
        launcher.chmod(0o755)
        self.checksums(bundle)
        result = subprocess.run(['bash', str(bundle / 'install.sh')], env=dict(self.env, DISPLAY=':fixture'),
                                capture_output=True, text=True)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(result.stdout.splitlines(), ['<--installer>', f'<{bundle}>'])
        self.assertFalse(self.data.exists())

    def test_corrupt_or_unlisted_launcher_is_never_executed(self):
        bundle = self.bundle('1.0.0')
        marker = self.root / 'executed'
        launcher = bundle / 'BiosecurityGuide/bin/BiosecurityGuide'
        launcher.write_text('#!/bin/bash\ntouch -- "$EXECUTION_MARKER"\n')
        launcher.chmod(0o755)
        self.checksums(bundle)
        launcher.write_text(launcher.read_text() + '# corrupted\n')
        command = ['bash', str(bundle / 'install.sh')]
        env = dict(self.env, DISPLAY=':fixture', EXECUTION_MARKER=str(marker))
        result = subprocess.run(command, env=env, capture_output=True, text=True)
        self.assertNotEqual(result.returncode, 0)
        self.assertFalse(marker.exists())
        self.checksums(bundle)
        sums = bundle / 'SHA256SUMS'
        sums.write_text('\n'.join(row for row in sums.read_text().splitlines()
                                  if not row.endswith('  BiosecurityGuide/bin/BiosecurityGuide')) + '\n')
        result = subprocess.run(command, env=env, capture_output=True, text=True)
        self.assertNotEqual(result.returncode, 0)
        self.assertFalse(marker.exists())
        self.assertFalse(self.data.exists())

    def test_manifest_parent_traversal_is_rejected_without_installation(self):
        bundle = self.bundle('1.0.0')
        with (bundle / 'SHA256SUMS').open('a') as stream:
            stream.write('0' * 64 + '  ../outside\n')
        self.install(bundle, success=False)
        self.assertFalse(self.data.exists())

    def test_unlisted_dependency_and_external_symlink_block_gui_start(self):
        bundle = self.bundle('1.0.0')
        launcher = bundle / 'BiosecurityGuide/bin/BiosecurityGuide'
        launcher.write_text('#!/bin/bash\ntouch -- "$EXECUTION_MARKER"\n')
        launcher.chmod(0o755)
        self.checksums(bundle)
        dependency = bundle / 'BiosecurityGuide/lib/unlisted.jar'
        dependency.write_text('omitted dependency')
        marker = self.root / 'executed'
        env = dict(self.env, DISPLAY=':fixture', EXECUTION_MARKER=str(marker))
        command = ['bash', str(bundle / 'install.sh')]
        result = subprocess.run(command, env=env, capture_output=True, text=True)
        self.assertNotEqual(result.returncode, 0)
        self.assertFalse(marker.exists())
        dependency.unlink()
        (bundle / 'outside').symlink_to(self.root)
        result = subprocess.run(command, env=env, capture_output=True, text=True)
        self.assertNotEqual(result.returncode, 0)
        self.assertFalse(marker.exists())
        self.assertFalse(self.data.exists())

    def test_duplicate_checksum_entries_are_rejected(self):
        bundle = self.bundle('1.0.0')
        sums = bundle / 'SHA256SUMS'
        sums.write_text(sums.read_text() + sums.read_text().splitlines()[0] + '\n')
        self.install(bundle, success=False)
        self.assertFalse(self.data.exists())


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
