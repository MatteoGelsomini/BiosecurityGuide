"""Run the repository's native build/package commands without signing credentials."""
import argparse
import json
import os
from pathlib import Path
import platform
import shutil
import subprocess
import sys
import urllib.request
import xml.etree.ElementTree as ET
import zipfile

from release_contract import check_archive, digest, git, identity
from smoke_native import smoke_native

BUNDLETOOL_VERSION = '1.18.3'
BUNDLETOOL_SHA256 = 'a099cfa1543f55593bc2ed16a70a7c67fe54b1747bb7301f37fdfd6d91028e29'


def run(*args):
    subprocess.run([str(arg) for arg in args], check=True)


def gradle(*tasks):
    wrapper = Path.cwd()/('gradlew.bat' if os.name == 'nt' else 'gradlew')
    run(wrapper, *tasks, '--console=plain', '--no-daemon', '--no-configuration-cache',
        '-Pcontent.strictLinks=true', f'-Prelease.commit={git("rev-parse", "HEAD")}',
        '--project-cache-dir', str(Path(os.environ['BIOSECURITY_BUILD_ROOT'])/'project-cache'))


def android_bundle(aab, expected, output, mapping):
    """Produce a clearly unsigned artifact and receipt for a separate trusted signer."""
    tool = Path(os.environ['RUNNER_TEMP'])/f'bundletool-{BUNDLETOOL_VERSION}.jar'
    if not tool.exists():
        urllib.request.urlretrieve(f'https://github.com/google/bundletool/releases/download/{BUNDLETOOL_VERSION}/bundletool-all-{BUNDLETOOL_VERSION}.jar', tool)
    if digest(tool) != BUNDLETOOL_SHA256:
        raise ValueError('Pinned bundletool checksum mismatch')
    with zipfile.ZipFile(aab) as archive:
        for name in archive.namelist():
            upper = name.upper()
            if upper.startswith('META-INF/') and (upper.endswith(('.SF', '.RSA', '.DSA', '.EC')) or upper.split('/')[-1].startswith('SIG-')):
                raise ValueError('Public build unexpectedly signed Android output')
        content = json.loads(archive.read('base/root/biosecurity/files/content.json'))
        if (content['version'], content['commit']) != (expected['version'], expected['commit']):
            raise ValueError('Bundled guide identity mismatch')
        embedded_mapping = archive.read('BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map')
        if not embedded_mapping or mapping.is_symlink() or not mapping.is_file() or mapping.read_bytes() != embedded_mapping:
            raise ValueError('R8 mapping differs from the same unsigned Android bundle')
    java = Path(os.environ['JAVA_HOME'])/'bin'/('java.exe' if os.name == 'nt' else 'java')
    subprocess.run([str(java), '-jar', str(tool), 'validate', f'--bundle={aab}'], capture_output=True, text=True, check=True, timeout=120)
    manifest = subprocess.check_output([str(java), '-jar', str(tool), 'dump', 'manifest', f'--bundle={aab}', '--module=base'], text=True)
    document = ET.fromstring(manifest)
    ns = '{http://schemas.android.com/apk/res/android}'
    if (document.get('package'), document.get(ns+'versionName'), int(document.get(ns+'versionCode', '0'))) != (expected['packageName'], expected['version'], expected['versionCode']):
        raise ValueError('Android manifest identity mismatch')
    application = document.find('application')
    if application is None or application.get(ns+'debuggable', 'false') != 'false':
        raise ValueError('Release bundle is debuggable')
    output.mkdir()
    dest = output/f"BiosecurityGuide-{expected['version']}-android-unsigned.aab"
    shutil.copy2(aab, dest)
    mapping_dest = output/'mapping.txt'
    mapping_dest.write_bytes(embedded_mapping)
    receipt = {'schemaVersion': 1, **expected, 'tag': os.environ.get('RELEASE_TAG'), 'signed': False,
               'aab': {'file': dest.name, 'sha256': digest(dest), 'bytes': dest.stat().st_size},
               'mapping': {'file': mapping_dest.name, 'sha256': digest(mapping_dest), 'bytes': mapping_dest.stat().st_size,
                           'source': 'BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map'},
               'bundletool': {'version': BUNDLETOOL_VERSION, 'sha256': BUNDLETOOL_SHA256},
               'validation': ['unsigned JAR signature check', 'bundled content version and commit',
                              'bundletool validate', 'Android manifest package/version/versionCode',
                              'release application is not debuggable', 'R8 mapping matches the same unsigned AAB'],
               'uploadPerformed': False, 'classification': 'unsigned-build-output-not-installable'}
    (output/'receipt.json').write_text(json.dumps(receipt, indent=2)+'\n', encoding='utf-8')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mode', choices=['ci', 'release'])
    args = parser.parse_args()
    if any(name in os.environ for name in ('BIOSECURITY_KEYSTORE', 'BIOSECURITY_KEY_ALIAS', 'BIOSECURITY_STORE_PASSWORD', 'BIOSECURITY_KEY_PASSWORD')):
        raise ValueError('Signing configuration must never enter a public runner')
    if git('status', '--porcelain'):
        raise ValueError('Build requires a clean committed checkout')
    expected = identity(os.environ.get('RELEASE_COMMIT') if args.mode == 'release' else None)
    system = platform.system()
    if system not in {'Linux', 'Windows'}:
        raise ValueError('Only native Linux and Windows builds are supported')
    version, commit = expected['version'], expected['commit']
    build = Path(os.environ['BIOSECURITY_BUILD_ROOT'])
    artifacts = Path(os.environ['PUBLIC_ARTIFACT_ROOT'])
    if artifacts.exists():
        raise ValueError('Refusing to overwrite existing build artifacts')
    artifacts.mkdir(parents=True)
    if args.mode == 'release':
        if os.environ.get('RELEASE_TAG') != f'v{version}' or git('rev-parse', f'refs/tags/v{version}^{{commit}}') != commit:
            raise ValueError('Build does not match the reviewed immutable tag')
        run(sys.executable, 'tools/release.py', 'build', '--expected', version)
        generated = Path('dist')/version/system.lower()
    else:
        tasks = [':shared:test', ':desktopApp:test', ':androidApp:assembleRelease', ':androidApp:lintRelease', ':desktopApp:createDistributable']
        if system == 'Windows':
            tasks += [':desktopApp:packageMsi', ':desktopApp:packageExe']
        gradle(*tasks)
        generated = artifacts/'packaged'
        generated.mkdir()
        sys.path.insert(0, str(Path.cwd()/'tools'))
        from package_linux import package
        from package_portable import package_portable
        image = build/'desktopApp/compose/binaries/main/app/BiosecurityGuide'
        package_portable(image, version, commit, generated)
        if system == 'Linux':
            package(image, version, commit, generated)
        else:
            for suffix in ('msi', 'exe'):
                installers = list((build/f'desktopApp/compose/binaries/main/{suffix}').glob(f'*.{suffix}'))
                if len(installers) != 1:
                    raise ValueError(f'Expected exactly one native {suffix} installer')
                shutil.copy2(installers[0], generated/installers[0].name)
    desktop = artifacts/'desktop'
    desktop.mkdir()
    entries = []
    for path in sorted(generated.iterdir()):
        if path.name.endswith(('.msi', '.exe', '.zip', '.tar.gz')):
            if path.name.endswith(('.zip', '.tar.gz')):
                check_archive(path, expected)
            dest = desktop/path.name
            shutil.copy2(path, dest)
            entries.append({'file': dest.name, 'bytes': dest.stat().st_size, 'sha256': digest(dest)})
    if len(entries) != (3 if system == 'Windows' else 2):
        raise ValueError('Incomplete native desktop package set')
    smoke = smoke_native(desktop, expected, build/'desktopApp/installer/notices')
    (desktop/f'release-{system.lower()}.json').write_text(json.dumps({
        'schemaVersion': 1, **expected, 'platform': system.lower(), 'architecture': platform.machine(),
        'artifacts': entries, 'validation': ['Java shared and desktop tests', 'Android compilation and lint', 'native installer/portable packaging', 'archive identity and no user profile', *smoke],
        'limits': ['Not code-signed', 'Windows EXE wizard and interactive installer/update acceptance remain manual', 'Linux compatibility is not proven across every distribution']}, indent=2)+'\n', encoding='utf-8')
    if system == 'Linux':
        gradle(':androidApp:bundleRelease')
        candidates = list((build/'androidApp/outputs/bundle/release').glob('*.aab'))
        if len(candidates) != 1:
            raise ValueError('Expected exactly one unsigned Android bundle')
        android_bundle(candidates[0], expected, artifacts/'android-unsigned', build/'androidApp/outputs/mapping/release/mapping.txt')
    if git('status', '--porcelain') or git('rev-parse', 'HEAD') != commit:
        raise ValueError('Build changed the committed checkout')
    print(f'Validated native {system} packages for {version} / {commit}')


if __name__ == '__main__':
    main()
