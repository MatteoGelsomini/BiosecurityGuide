import json
from pathlib import Path
import tempfile
import unittest
import zipfile
import tarfile
from package_portable import package_portable


class PortableTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)

    def image(self, system):
        image = self.root / system
        jar = image / ('app/shared.jar' if system == 'Windows' else 'lib/app/shared.jar')
        jar.parent.mkdir(parents=True)
        with zipfile.ZipFile(jar, 'w') as archive:
            archive.writestr('biosecurity/files/content.json', json.dumps({'version': '0.3.0', 'commit': 'test'}))
        launcher = image / ('BiosecurityGuide.exe' if system == 'Windows' else 'bin/BiosecurityGuide')
        launcher.parent.mkdir(exist_ok=True)
        launcher.write_bytes(b'native launcher fixture')
        launcher.chmod(0o755)
        notices = jar.parent / 'licences'
        notices.mkdir()
        for name in ['LICENSE.txt', 'CONTENT-LICENSE.txt', 'CC-BY-4.0.txt', 'THIRD_PARTY_NOTICES.txt',
                     'APACHE-2.0.txt', 'OFL-1.1.txt', 'INSTALL-LICENCES.txt']:
            (notices / name).write_text('Packaged licence fixture: ' + name)
        return image

    def test_both_formats_include_marker_not_user_data_and_are_immutable(self):
        for system in ['Linux', 'Windows']:
            with self.subTest(system=system):
                image = self.image(system)
                output = package_portable(image, '0.3.0', 'test', self.root / 'output', system)
                if system == 'Windows':
                    with zipfile.ZipFile(output) as archive:
                        names = archive.namelist()
                else:
                    with tarfile.open(output) as archive:
                        names = archive.getnames()
                self.assertTrue(any(p.endswith('/.biosecurity-portable') for p in names))
                self.assertTrue(any(p.endswith('/SHA256SUMS') for p in names))
                for notice in ['CC-BY-4.0.txt', 'APACHE-2.0.txt', 'OFL-1.1.txt', 'INSTALL-LICENCES.txt']:
                    self.assertTrue(any(p.endswith('/' + notice) for p in names), notice)
                self.assertFalse(any('/data/' in p for p in names))
                with self.assertRaises(FileExistsError):
                    package_portable(image, '0.3.0', 'test', self.root / 'output', system)

    def test_wrong_identity_or_profiles_are_never_packaged(self):
        image = self.image('Linux')
        with self.assertRaises(ValueError):
            package_portable(image, '0.3.0', 'wrong', self.root / 'output', 'Linux')
        (image / 'data').mkdir()
        with self.assertRaises(ValueError):
            package_portable(image, '0.3.0', 'test', self.root / 'output', 'Linux')

    def test_external_symlinks_are_rejected(self):
        image = self.image('Linux')
        secret = self.root / 'private.txt'
        secret.write_text('never included')
        (image / 'outside').symlink_to(secret)
        with self.assertRaises(ValueError):
            package_portable(image, '0.3.0', 'test', self.root / 'output', 'Linux')

    def test_missing_full_licence_blocks_packaging(self):
        image = self.image('Windows')
        (image / 'app/licences/CC-BY-4.0.txt').unlink()
        with self.assertRaisesRegex(ValueError, 'Missing packaged licence'):
            package_portable(image, '0.3.0', 'test', self.root / 'output', 'Windows')
