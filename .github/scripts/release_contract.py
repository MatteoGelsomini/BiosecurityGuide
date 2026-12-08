"""Read-only release identity and data-only artifact checks for public Actions."""
import argparse
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import posixpath
import re
import subprocess
import tarfile
import zipfile

PACKAGE = 'com.mg.biosecurityguide'


def git(*args):
    return subprocess.check_output(['git', *args], text=True).strip()


def identity(commit=None):
    text = Path('gradle.properties').read_text(encoding='utf-8')
    versions = re.findall(r'^app\.version=(\d+\.\d+\.\d+)$', text, re.M)
    codes = re.findall(r'^app\.versionCode=(\d+)$', text, re.M)
    if len(versions) != 1 or len(codes) != 1:
        raise ValueError('Missing or ambiguous authoritative version')
    version, code = versions[0], int(codes[0])
    if not 1 <= code <= 2_100_000_000:
        raise ValueError('Unsupported Android versionCode')
    reservation = json.loads(Path('release.json').read_text(encoding='utf-8'))
    if reservation.get('version') != version or type(reservation.get('versionCode')) is not int or reservation['versionCode'] != code:
        raise ValueError('Release reservation differs from authoritative version')
    android = Path('androidApp/build.gradle').read_text(encoding='utf-8')
    if re.findall(r"\bapplicationId\s*=\s*['\"]([^'\"]+)['\"]", android) != [PACKAGE]:
        raise ValueError('Unexpected Android application ID')
    actual = git('rev-parse', 'HEAD')
    if commit and commit != actual:
        raise ValueError('Checkout differs from the reviewed commit')
    return {'version': version, 'versionCode': code, 'commit': actual, 'packageName': PACKAGE}


def verify_tag(tag, commit):
    if not re.fullmatch(r'v(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)', tag or ''):
        raise ValueError('An exact numeric release tag is required')
    if not re.fullmatch(r'[0-9a-f]{40}', commit or ''):
        raise ValueError('An exact reviewed 40-character commit SHA is required')
    subprocess.run(['git', 'fetch', '--no-tags', 'origin', 'refs/heads/main:refs/remotes/origin/main', f'refs/tags/{tag}:refs/tags/{tag}'], check=True)
    if git('rev-parse', f'refs/tags/{tag}^{{commit}}') != commit:
        raise ValueError('Tag differs from the reviewed commit')
    subprocess.run(['git', 'merge-base', '--is-ancestor', commit, 'refs/remotes/origin/main'], check=True)
    # The verification job checks out only committed data; no application code runs.
    props = git('show', f'{commit}:gradle.properties')
    reservation = json.loads(git('show', f'{commit}:release.json'))
    versions = re.findall(r'^app\.version=(.+)$', props, re.M)
    codes = re.findall(r'^app\.versionCode=(\d+)$', props, re.M)
    if versions != [tag[1:]] or len(codes) != 1 or not 1 <= int(codes[0]) <= 2_100_000_000:
        raise ValueError('Tag and version metadata differ')
    if reservation.get('version') != tag[1:] or type(reservation.get('versionCode')) is not int or reservation['versionCode'] != int(codes[0]):
        raise ValueError('Tag and release reservation differ')
    android = git('show', f'{commit}:androidApp/build.gradle')
    if re.findall(r"\bapplicationId\s*=\s*['\"]([^'\"]+)['\"]", android) != [PACKAGE]:
        raise ValueError('Unexpected Android application ID')
    return {'version': tag[1:], 'versionCode': int(codes[0]), 'commit': commit, 'tag': tag, 'packageName': PACKAGE}


def digest(path):
    with Path(path).open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def check_archive(path, expected):
    """Inspect archives without extracting or running downloaded release assets."""
    is_zip = path.suffix == '.zip'
    with zipfile.ZipFile(path) if is_zip else tarfile.open(path, 'r:gz') as archive:
        entries = archive.namelist() if is_zip else archive.getnames()
        if len(set(entries)) != len(entries):
            raise ValueError('Duplicate archive entries')
        roots = {PurePosixPath(entry).parts[0] for entry in entries if PurePosixPath(entry).parts}
        if len(roots) != 1:
            raise ValueError('Release archive must have one application root')
        root = next(iter(roots))
        for entry in entries:
            name = PurePosixPath(entry)
            parts = [part.casefold() for part in name.parts]
            if name.is_absolute() or '..' in name.parts or '\\' in entry or 'data' in parts or name.name.casefold() == 'user.json':
                raise ValueError('Unsafe archive path or bundled user profile')
        if not is_zip:
            for entry in archive.getmembers():
                if entry.isdev() or entry.isfifo():
                    raise ValueError('Unsupported special file in release archive')
                if entry.issym() or entry.islnk():
                    target = PurePosixPath(entry.linkname)
                    base = str(PurePosixPath(entry.name).parent) if entry.issym() else ''
                    resolved = posixpath.normpath(posixpath.join(base, entry.linkname))
                    if target.is_absolute() or '\\' in entry.linkname or not resolved.startswith(root + '/'):
                        raise ValueError('Unsafe archive symlink')
        def content(suffix):
            names = [name for name in entries if name.endswith('/' + suffix)]
            if len(names) != 1:
                raise ValueError('Missing or duplicated archive identity')
            if is_zip:
                if archive.getinfo(names[0]).file_size > 512:
                    raise ValueError('Oversized archive identity')
                return archive.read(names[0]).decode('utf-8').strip()
            if archive.getmember(names[0]).size > 512:
                raise ValueError('Oversized archive identity')
            with archive.extractfile(names[0]) as stream:
                return stream.read().decode('utf-8').strip()
        if content('VERSION') != expected['version'] or content('COMMIT') != expected['commit']:
            raise ValueError('Archive identity differs from selected release')
        portable = '-portable.' in path.name
        if portable != any(name.endswith('/.biosecurity-portable') for name in entries):
            raise ValueError('Portable marker differs from archive classification')
        if not portable and not any(name.endswith('/install.sh') for name in entries):
            raise ValueError('Linux installer script missing')


def verify_desktop(root, expected):
    root = Path(root)
    expected_platforms = {'linux', 'windows'}
    if {p.name for p in root.iterdir()} != expected_platforms:
        raise ValueError('Expected exactly the Linux and Windows artifact sets')
    all_assets = []
    for platform in sorted(expected_platforms):
        folder = root / platform
        manifest_name = f'release-{platform}.json'
        if folder.is_symlink() or not folder.is_dir() or (folder/manifest_name).is_symlink():
            raise ValueError('Artifact directories and manifests must be regular local paths')
        manifest = json.loads((folder/manifest_name).read_text(encoding='utf-8'))
        if any(manifest.get(key) != expected[key] for key in ('version', 'versionCode', 'commit')) or manifest.get('platform') != platform:
            raise ValueError('Artifact manifest identity mismatch')
        artifacts = manifest.get('artifacts', [])
        names = [item['file'] for item in artifacts]
        if len(set(names)) != len(names) or {p.name for p in folder.iterdir()} != set(names + [manifest_name]):
            raise ValueError('Duplicate, missing or unexpected release assets')
        endings = {'.msi': 1, '.exe': 1, '-portable.zip': 1} if platform == 'windows' else {'-portable.tar.gz': 1, '.tar.gz': 2}
        if len(names) != (3 if platform == 'windows' else 2) or any(sum(name.endswith(ending) for name in names) != count for ending, count in endings.items()):
            raise ValueError('Native installer or portable artifact missing')
        for item in artifacts:
            name = item['file']
            if not re.fullmatch(r'BiosecurityGuide[-A-Za-z0-9_.]+', name) or '/' in name or '\\' in name or expected['version'] not in name:
                raise ValueError('Unexpected release asset filename')
            path = folder / name
            if path.is_symlink() or not path.is_file() or path.stat().st_size != item['bytes'] or digest(path) != item['sha256']:
                raise ValueError('Release asset checksum mismatch')
            if name.endswith(('.zip', '.tar.gz')):
                check_archive(path, expected)
            all_assets.append(path)
        all_assets.append(folder/manifest_name)
    return all_assets


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action', choices=['verify-tag', 'verify-desktop'])
    parser.add_argument('--artifacts', type=Path)
    args = parser.parse_args()
    expected = verify_tag(os.environ.get('RELEASE_TAG'), os.environ.get('RELEASE_COMMIT'))
    if args.action == 'verify-tag':
        with open(os.environ['GITHUB_OUTPUT'], 'a', encoding='utf-8') as out:
            for key in ('version', 'versionCode', 'commit', 'tag'):
                out.write(f'{key}={expected[key]}\n')
    else:
        assets = verify_desktop(args.artifacts, expected)
        checksums = args.artifacts/'SHA256SUMS'
        checksums.write_text(''.join(f'{digest(path)}  {path.name}\n' for path in assets), encoding='utf-8')
        notes = args.artifacts/'release-notes.txt'
        notes.write_text(f"Biosecurity Guide AU {expected['version']}\n\nSource commit: {expected['commit']}\n\nLinux: installer archive and portable archive.\nWindows: MSI/EXE installers and portable ZIP.\nJava runtime included; consult the guide entirely offline.\n\nAndroid is distributed through Google Play. Unsigned Android build outputs are not installable release downloads.\n\nThese desktop packages are not code-signed. Review native installation and update acceptance before publishing this draft.\n", encoding='utf-8')
        print(f'Validated {len(assets)} desktop assets and manifests')


if __name__ == '__main__':
    main()
