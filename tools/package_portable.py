#!/usr/bin/env python3
"""Create a self-contained portable image; user data is created beside its marker."""
import argparse
import hashlib
import platform
import re
import shutil
import stat
import tarfile
import tempfile
import zipfile
from pathlib import Path
from package_linux import ROOT, content_identity


def package_portable(image: Path, version: str, commit: str, output: Path, system=None):
    system = system or platform.system()
    if system not in {'Linux', 'Windows'} or not re.fullmatch(r'\d+\.\d+\.\d+', version):
        raise ValueError('Portable packaging requires a numeric version and Linux or Windows image')
    content = content_identity(image)
    if (content['version'], content['commit']) != (version, commit):
        raise ValueError('Portable image does not match the release identity')
    launcher = 'BiosecurityGuide.exe' if system == 'Windows' else 'bin/BiosecurityGuide'
    if not (image / launcher).is_file():
        raise ValueError('Missing native launcher for the selected platform')
    # Never distribute preferences accidentally left by a packaging smoke test.
    if (image / 'data').exists() or (image / '.biosecurity-portable').exists():
        raise ValueError('Use a pristine application image without portable data')
    for path in image.rglob('*'):
        if path.is_symlink():
            path.resolve(strict=True).relative_to(image.resolve())
    output.mkdir(parents=True, exist_ok=True)
    name = f'BiosecurityGuide-{version}-{system.lower()}-{platform.machine()}-portable'
    target = output / (name + ('.zip' if system == 'Windows' else '.tar.gz'))
    if target.exists():
        raise FileExistsError(f'Refusing to replace existing artifact: {target}')
    with tempfile.TemporaryDirectory(prefix='.portable-', dir=output) as temp:
        stage = Path(temp) / name
        shutil.copytree(image, stage, symlinks=system != 'Windows')
        (stage / '.biosecurity-portable').write_text('Biosecurity Guide AU portable profile: data/user.json\n')
        (stage / 'VERSION').write_text(version + '\n')
        (stage / 'COMMIT').write_text(commit + '\n')
        for source, dest in [('LICENSE.txt', 'LICENSE.txt'), ('content/LICENSE.txt', 'CONTENT-LICENSE.txt'),
                             ('THIRD_PARTY_NOTICES.txt', 'THIRD_PARTY_NOTICES.txt')]:
            shutil.copy2(ROOT / source, stage / dest)
        launch = 'BiosecurityGuide.exe' if system == 'Windows' else './start.sh'
        (stage / 'PORTABLE.txt').write_text(
            f'Extract the whole archive to a writable folder, then run {launch}.\n'
            'A Java runtime is included. No installer, administrator access or internet is needed.\n'
            'Bookmarks, recents and settings are created in data/user.json inside this folder.\n'
            'Keep the .biosecurity-portable marker; without it the normal installed profile is used.\n'
            'To update: close the app, extract the new version to a NEW folder, then COPY the old\n'
            'data folder into it. Keep the old folder until the new version and preferences are verified.\n'
            'Do not extract an update over the running application. Do not delete data when updating.\n'
            'You may copy an installed user.json into data/user.json while both copies are closed.\n'
            'Portable and installed profiles do not synchronise. A writable removable drive may be used.\n'
            'Linux requires an executable filesystem and compatible desktop system libraries.\n'
        )
        if system == 'Linux':
            (stage / 'start.sh').write_text('#!/usr/bin/env bash\nset -euo pipefail\n'
                'app_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"\n'
                'exec "$app_dir/bin/BiosecurityGuide" "$@"\n')
            (stage / 'start.sh').chmod(0o770)
        hashes = []
        for path in sorted(stage.rglob('*')):
            if path.is_symlink():
                path.resolve().relative_to(stage.resolve())
            elif path.is_file():
                hashes.append(f'{hashlib.sha256(path.read_bytes()).hexdigest()}  {path.relative_to(stage).as_posix()}')
        (stage / 'SHA256SUMS').write_text('\n'.join(hashes) + '\n')
        if system == 'Windows':
            with zipfile.ZipFile(target, 'x', compression=zipfile.ZIP_DEFLATED) as archive:
                for path in sorted(stage.rglob('*')):
                    if path.is_file():
                        info = zipfile.ZipInfo.from_file(path, arcname=f'{name}/{path.relative_to(stage).as_posix()}')
                        info.external_attr = (stat.S_IFREG | 0o644) << 16
                        archive.writestr(info, path.read_bytes(), compress_type=zipfile.ZIP_DEFLATED)
        else:
            def metadata(info):
                info.uid = info.gid = 0
                info.uname = info.gname = ''
                info.mode = 0o755 if info.isdir() or info.mode & 0o111 else 0o644
                return info
            with tarfile.open(target, 'x:gz') as archive:
                archive.add(stage, arcname=name, filter=metadata)
    return target


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ['image', 'output']:
        parser.add_argument('--' + key, type=Path, required=True)
    for key in ['version', 'commit']:
        parser.add_argument('--' + key, required=True)
    args = parser.parse_args()
    print(package_portable(args.image, args.version, args.commit, args.output))
