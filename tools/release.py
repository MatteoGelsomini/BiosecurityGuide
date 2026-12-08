#!/usr/bin/env python3
"""Prepare once, build that committed identity, and tag only after successful checks."""
import argparse
import contextlib
import hashlib
import json
import os
import platform
import re
import shutil
import subprocess
from pathlib import Path

from package_linux import package
from package_portable import package_portable

ROOT = Path(__file__).resolve().parents[1]


def run(*args):
    return subprocess.check_output(args, cwd=ROOT, text=True).strip()


def versions():
    text = (ROOT / 'gradle.properties').read_text()
    return (re.search(r'^app.version=(.+)$', text, re.M)[1],
            int(re.search(r'^app.versionCode=(\d+)$', text, re.M)[1]))


def bump(version, increment):
    if not re.fullmatch(r'(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)', version):
        raise ValueError('Expected numeric SemVer without a prerelease suffix')
    major, minor, patch = map(int, version.split('.'))
    result = {'major': (major + 1, 0, 0), 'minor': (major, minor + 1, 0),
              'patch': (major, minor, patch + 1)}[increment]
    if result[0] > 255 or result[1] > 255 or result[2] > 65535:
        raise ValueError('Version exceeds Windows MSI version limits')
    return '.'.join(map(str, result))


def require_clean():
    if run('git', 'status', '--porcelain'):
        raise ValueError('Commit and review all source changes before preparing or building a release')


def tag_commit(version):
    result = subprocess.run(['git', 'rev-parse', '--verify', f'refs/tags/v{version}^{{commit}}'],
                            cwd=ROOT, capture_output=True, text=True)
    return result.stdout.strip() if result.returncode == 0 else None


@contextlib.contextmanager
def release_lock():
    lock = ROOT / '.release.lock'
    fd = os.open(lock, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o660)
    try:
        os.write(fd, f'{os.getpid()}\n'.encode())
        yield
    finally:
        os.close(fd)
        lock.unlink()


def prepare(expected, increment):
    require_clean()
    current, code = versions()
    if current != expected:
        raise ValueError(f'Stale version: expected {expected}, found {current}')
    reservation = ROOT / 'release.json'
    if reservation.exists() and tag_commit(current) is None:
        raise ValueError('The current prepared release is not yet tagged; finish or explicitly abandon it first')
    next_version = bump(current, increment)
    if tag_commit(next_version):
        raise ValueError('The next version already has a tag')
    props = ROOT / 'gradle.properties'
    text = re.sub(r'^app.version=.*$', f'app.version={next_version}', props.read_text(), flags=re.M)
    text = re.sub(r'^app.versionCode=.*$', f'app.versionCode={code + 1}', text, flags=re.M)
    props.write_text(text)
    reservation.write_text(json.dumps({'version': next_version, 'versionCode': code + 1,
                                      'previousVersion': current}, indent=2) + '\n')
    subprocess.run(['git', 'add', '--', 'gradle.properties', 'release.json'], cwd=ROOT, check=True)
    subprocess.run(['git', 'commit', '-m', f'Prepare Biosecurity Guide AU {next_version}'], cwd=ROOT, check=True)
    print(f'Prepared {next_version} at {run("git", "rev-parse", "HEAD")}; build without bumping again.')


def build(expected, make_tag):
    require_clean()
    version, code = versions()
    if version != expected:
        raise ValueError('Build version does not match --expected')
    reservation = json.loads((ROOT / 'release.json').read_text())
    if (reservation['version'], reservation['versionCode']) != (version, code):
        raise ValueError('Release reservation and authoritative version disagree')
    commit = run('git', 'rev-parse', 'HEAD')
    existing = tag_commit(version)
    if existing and existing != commit:
        raise ValueError('Immutable tag belongs to a different commit')
    for name in run('git', 'ls-files').splitlines():
        path = Path(name)
        if any(p.lower() in {'certs', 'certificates', '.source-text'} for p in path.parts) or path.suffix in {
            '.keystore', '.jks', '.p12', '.pfx', '.pem', '.key', '.pdf', '.rtf', '.doc', '.docx', '.log'
        }:
            raise ValueError(f'Private material or unreviewed source attachment in tracked files: {name}')
    system = platform.system()
    if system not in {'Linux', 'Windows'}:
        raise ValueError('Release builds currently support Linux and Windows')
    output = ROOT / 'dist' / version / system.lower()
    output.mkdir(parents=True, exist_ok=True)
    if (output / 'release-manifest.json').exists():
        raise ValueError('Existing release artifacts are immutable; reuse them or choose a separate rebuild checkout')
    env = dict(os.environ)
    # Signed Android builds must not persist signing credentials in a configuration cache.
    gradle = str(ROOT / ('gradlew.bat' if system == 'Windows' else 'gradlew'))
    tasks = [':shared:test', ':desktopApp:test', ':androidApp:assembleRelease', ':androidApp:lintRelease', ':desktopApp:createDistributable']
    if system == 'Windows':
        tasks += [':desktopApp:packageMsi', ':desktopApp:packageExe']
    command = [gradle, *tasks, '--console=plain', '--no-configuration-cache',
               '-Pcontent.strictLinks=true', f'-Prelease.commit={commit}']
    if env.get('BIOSECURITY_BUILD_ROOT'):
        command += ['--project-cache-dir', str(Path(env['BIOSECURITY_BUILD_ROOT']) / 'project-cache')]
    subprocess.run(command, cwd=ROOT, env=env, check=True)
    require_clean()
    if run('git', 'rev-parse', 'HEAD') != commit:
        raise ValueError('HEAD changed during the build')
    def build_dir(module):
        return Path(env['BIOSECURITY_BUILD_ROOT']) / module if env.get('BIOSECURITY_BUILD_ROOT') else ROOT / module / 'build'
    if system == 'Linux':
        package(build_dir('desktopApp') / 'compose/binaries/main/app/BiosecurityGuide', version, commit, output)
    else:
        for suffix in ('msi', 'exe'):
            candidates = list((build_dir('desktopApp') / 'compose/binaries/main' / suffix).glob(f'*.{suffix}'))
            if len(candidates) != 1:
                raise ValueError(f'Expected one {suffix} installer')
            shutil.copy2(candidates[0], output / candidates[0].name)
    package_portable(build_dir('desktopApp') / 'compose/binaries/main/app/BiosecurityGuide', version, commit, output)
    apks = list((build_dir('androidApp') / 'outputs/apk/release').glob('*.apk'))
    if len(apks) != 1:
        raise ValueError('Expected one Android release APK')
    signed = not apks[0].name.endswith('-unsigned.apk')
    apk_name = f'BiosecurityGuide-{version}-android' + ('.apk' if signed else '-unsigned.apk')
    shutil.copy2(apks[0], output / apk_name)
    artifacts = [{'file': p.name, 'bytes': p.stat().st_size,
                  'sha256': hashlib.sha256(p.read_bytes()).hexdigest()} for p in sorted(output.iterdir()) if p.is_file()]
    manifest = {'version': version, 'versionCode': code, 'commit': commit, 'platform': system,
                'architecture': platform.machine(), 'androidSigned': signed,
                'validation': ['strict content validation', 'Java shared and desktop tests with off-screen Swing rendering', 'Android release compilation and full lint'],
                'limits': ['No native Windows acceptance on Linux', 'No Android device acceptance',
                           'Editorial review required before public distribution'], 'artifacts': artifacts}
    (output / 'release-manifest.json').write_text(json.dumps(manifest, indent=2) + '\n')
    if make_tag and existing is None:
        subprocess.run(['git', 'tag', '-a', f'v{version}', commit, '-m', f'Biosecurity Guide AU {version}'], cwd=ROOT, check=True)
    print(output / 'release-manifest.json')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    actions = parser.add_subparsers(dest='action', required=True)
    prep = actions.add_parser('prepare')
    prep.add_argument('--expected', required=True)
    prep.add_argument('--bump', choices=['patch', 'minor', 'major'], required=True)
    compile_ = actions.add_parser('build')
    compile_.add_argument('--expected', required=True)
    compile_.add_argument('--tag', action='store_true')
    args = parser.parse_args()
    with release_lock():
        if args.action == 'prepare':
            prepare(args.expected, args.bump)
        else:
            build(args.expected, args.tag)


if __name__ == '__main__':
    try:
        main()
    except (ValueError, FileExistsError, subprocess.CalledProcessError) as error:
        raise SystemExit(str(error))
