import json
import os
from pathlib import Path, PureWindowsPath
import subprocess
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import build_public
import smoke_native


class AndroidReceiptTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.aab = self.root/'unsigned.aab'
        self.mapping = self.root/'mapping.txt'
        self.mapping.write_bytes(b'# compiler: R8\nexample.Main -> a:\n')
        self.expected = {'version': '0.4.0', 'versionCode': 5, 'commit': 'a'*40,
                         'packageName': 'com.mg.biosecurityguide'}
        tool = self.root/f'bundletool-{build_public.BUNDLETOOL_VERSION}.jar'
        tool.write_bytes(b'unit-test bundletool placeholder; subprocess is mocked')
        self.enterContext(patch.object(build_public, 'BUNDLETOOL_SHA256', build_public.digest(tool)))
        self.enterContext(patch.dict(os.environ, {'RUNNER_TEMP': str(self.root), 'JAVA_HOME': str(self.root),
                                                'RELEASE_TAG': 'v0.4.0'}))
        self.enterContext(patch.object(build_public.subprocess, 'run'))
        self.manifest = self.enterContext(patch.object(build_public.subprocess, 'check_output', return_value=
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android" '
            'package="com.mg.biosecurityguide" android:versionName="0.4.0" android:versionCode="5">'
            '<application android:debuggable="false"/></manifest>'))
        self.bundle()

    def bundle(self, signed=False, mapping=True):
        with zipfile.ZipFile(self.aab, 'w') as archive:
            archive.writestr('base/root/biosecurity/files/content.json', json.dumps(self.expected))
            if mapping:
                archive.writestr('BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map', self.mapping.read_bytes())
            if signed:
                archive.writestr('META-INF/UPLOAD.SF', 'fixture signature')

    def run_bundle(self):
        build_public.android_bundle(self.aab, self.expected, self.root/'output', self.mapping)

    def test_receipt_supports_local_signer_and_mapping_is_from_same_aab(self):
        self.run_bundle()
        receipt = json.loads((self.root/'output/receipt.json').read_text())
        self.assertEqual(receipt['tag'], 'v0.4.0')
        self.assertFalse(receipt['signed'])
        self.assertTrue(receipt['validation'])
        self.assertTrue(all(isinstance(value, str) and value.strip() for value in receipt['validation']))
        self.assertEqual(receipt['aab']['sha256'], build_public.digest(self.aab))
        self.assertEqual(receipt['mapping']['sha256'], build_public.digest(self.mapping))
        self.assertEqual((self.root/'output/mapping.txt').read_bytes(), self.mapping.read_bytes())

    def test_changed_or_missing_mapping_is_rejected_without_output(self):
        self.mapping.write_bytes(b'wrong build')
        with self.assertRaisesRegex(ValueError, 'R8 mapping'):
            self.run_bundle()
        self.assertFalse((self.root/'output').exists())
        self.bundle(mapping=False)
        with self.assertRaises(KeyError):
            self.run_bundle()

    def test_signed_or_debug_bundle_is_rejected(self):
        self.bundle(signed=True)
        with self.assertRaisesRegex(ValueError, 'unexpectedly signed'):
            self.run_bundle()
        self.bundle()
        self.manifest.return_value = self.manifest.return_value.replace('debuggable="false"', 'debuggable="true"')
        with self.assertRaisesRegex(ValueError, 'debuggable'):
            self.run_bundle()


class NativeSmokeTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)

    def test_real_msi_smoke_refuses_workstation_or_self_hosted_runner(self):
        for environment in ({}, {'GITHUB_ACTIONS': 'true', 'RUNNER_ENVIRONMENT': 'self-hosted'}):
            with patch.dict(os.environ, environment, clear=True), self.assertRaisesRegex(ValueError, 'GitHub-hosted'):
                smoke_native.smoke_native(self.root, {}, self.root)

    def test_installed_licences_must_match_full_generated_notices(self):
        original, actual = self.root/'original', self.root/'actual'
        original.mkdir(); actual.mkdir()
        for name in smoke_native.NOTICES:
            (original/name).write_text('complete literal notice: '+name)
            (actual/name).write_bytes((original/name).read_bytes())
        smoke_native.check_notices(actual, original)
        (actual/'OFL-1.1.txt').write_text('truncated')
        with self.assertRaisesRegex(ValueError, 'licence notice'):
            smoke_native.check_notices(actual, original)

    def test_msi_arguments_preserve_spaces_and_always_suppress_reboot(self):
        msi = PureWindowsPath('D:/runner temp/a package.msi')
        destination = PureWindowsPath('D:/runner temp/an install')
        log = PureWindowsPath('D:/runner temp/a log')
        with patch.object(smoke_native.subprocess, 'run', return_value=subprocess.CompletedProcess([], 0)) as run:
            smoke_native.run_msi(msi, destination, log)
            args = run.call_args.args[0]
            self.assertEqual(args, f'msiexec.exe /i "{msi}" /qn /norestart /L*v "{log}" INSTALLDIR="{destination}"')
            self.assertFalse(run.call_args.kwargs['shell'])
            smoke_native.run_msi(msi, destination, log, uninstall=True)
            self.assertEqual(run.call_args.args[0], f'msiexec.exe /x "{msi}" /qn /norestart /L*v "{log}"')
            with self.assertRaisesRegex(ValueError, 'installation path'):
                smoke_native.run_msi(msi, 'bad"path', log)

    def test_msi_cleanup_never_hides_the_original_install_failure(self):
        desktop = self.root/'desktop'; desktop.mkdir()
        (desktop/'app-portable.zip').write_bytes(b'fixture')
        (desktop/'app.msi').write_bytes(b'fixture')
        portable = self.root/'portable'; portable.mkdir()
        initial = subprocess.TimeoutExpired('MSI install fixture', 600)
        with patch.dict(os.environ, {'GITHUB_ACTIONS': 'true', 'RUNNER_ENVIRONMENT': 'github-hosted', 'RUNNER_TEMP': str(self.root)}), \
             patch.object(smoke_native.platform, 'system', return_value='Windows'), \
             patch.object(smoke_native, 'unpack', return_value=portable), \
             patch.object(smoke_native, 'check_notices'), patch.object(smoke_native, 'verify_image'), \
             patch.object(smoke_native, 'run_msi', side_effect=[initial, RuntimeError('cleanup 1605')]):
            with self.assertRaises(subprocess.TimeoutExpired) as raised:
                smoke_native.smoke_native(desktop, {}, self.root)
        self.assertIs(raised.exception, initial)
        self.assertIn('cleanup 1605', raised.exception.__notes__[0])

    def test_runtime_verification_rejects_profile_writes_and_wrong_identity(self):
        preferences = self.root/'profile/user.json'
        expected = {'version': '0.4.0', 'commit': 'a'*40}
        output = f'version=0.4.0\ncommit={expected["commit"]}\ntopics=4\npreferences={preferences}\n'
        def native_result(command, **kwargs):
            Path(command[-1]).write_text(output, encoding='utf-8')
            return subprocess.CompletedProcess(command, 0, '', '')
        with patch.object(smoke_native.subprocess, 'run', side_effect=native_result) as run:
            smoke_native.verify_image(self.root, expected, {}, preferences, False, self.root/'verify.log')
            self.assertEqual(run.call_args.args[0][1:3], ['--verify', '--output'])
            with self.assertRaisesRegex(ValueError, 'fresh report'):
                smoke_native.verify_image(self.root, expected, {}, preferences, False, self.root/'verify.log')
            with self.assertRaisesRegex(ValueError, 'identity'):
                smoke_native.verify_image(self.root, {**expected, 'commit': 'b'*40}, {}, preferences, False, self.root/'wrong.log')
            preferences.parent.mkdir()
            with self.assertRaisesRegex(ValueError, 'profile directory'):
                smoke_native.verify_image(self.root, expected, {}, preferences, False, self.root/'profile.log')


if __name__ == '__main__':
    unittest.main()
