#!/usr/bin/env python3
"""Package the tested jpackage image with an offline per-user installer."""
import argparse
import hashlib
import json
import platform
import re
import shutil
import tarfile
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def copy_installer_notices(image: Path, destination: Path, system: str):
    """Use the same generated, complete notices as the native Windows installer."""
    source = image / ('lib/app/licences' if system == 'Linux' else 'app/licences')
    files = ('LICENSE.txt', 'CONTENT-LICENSE.txt', 'CC-BY-4.0.txt', 'THIRD_PARTY_NOTICES.txt',
             'APACHE-2.0.txt', 'OFL-1.1.txt', 'INSTALL-LICENCES.txt')
    for name in files:
        if not (source / name).is_file():
            raise ValueError(f'Missing packaged licence notice: {name}')
        (source / name).resolve(strict=True).relative_to(image.resolve())
    for name in files:
        shutil.copy2(source / name, destination / name)


def content_identity(image):
    bundles = []
    for jar in image.rglob('*.jar'):
        with zipfile.ZipFile(jar) as archive:
            for name in archive.namelist():
                if name.endswith('/files/content.json'):
                    bundles.append(json.loads(archive.read(name)))
    if len(bundles) != 1:
        raise ValueError(f'Expected exactly one content bundle, found {len(bundles)}')
    return bundles[0]


def package(image: Path, version: str, commit: str, output: Path):
    if platform.system() != 'Linux' or not re.fullmatch(r'\d+\.\d+\.\d+', version):
        raise ValueError('A Linux host and a numeric release version are required')
    content = content_identity(image)
    if (content['version'], content['commit']) != (version, commit):
        raise ValueError('The application content does not match the requested release identity')
    if not (image / 'bin/BiosecurityGuide').is_file():
        raise ValueError('Missing application launcher')
    output.mkdir(parents=True, exist_ok=True)
    name = f'BiosecurityGuide-{version}-linux-{platform.machine()}'
    target = output / f'{name}.tar.gz'
    if target.exists():
        raise FileExistsError(f'Refusing to replace an existing artifact: {target}')
    with tempfile.TemporaryDirectory(prefix='.package-', dir=output) as temp:
        stage = Path(temp) / name
        stage.mkdir()
        shutil.copytree(image, stage / 'BiosecurityGuide', symlinks=True)
        shutil.copy2(ROOT / 'packaging/linux/install.sh', stage / 'install.sh')
        (stage / 'install.sh').chmod(0o770)
        copy_installer_notices(image, stage, 'Linux')
        (stage / 'VERSION').write_text(version + '\n')
        (stage / 'COMMIT').write_text(commit + '\n')
        (stage / 'ARCH').write_text(platform.machine() + '\n')
        (stage / 'INSTALL.txt').write_text(
            'Close Biosecurity Guide AU, extract this archive, then run: bash install.sh\n'
            'The graphical installer shows the app licence notices before you choose Install.\n'
            'Cancel leaves your installation and profile unchanged.\n'
            'For a terminal use: bash install.sh --console\n'
            'For an explicit unattended install use: bash install.sh --console --yes\n'
            'All licence notices are in INSTALL-LICENCES.txt and the separate licence files.\n'
            'No root privileges, internet connection or separate Java installation are needed.\n'
            'Requires Bash, coreutils, util-linux (flock) and compatible Linux system libraries.\n'
            'Install newer versions the same way. Saved pages and settings remain in\n'
            '$XDG_DATA_HOME/BiosecurityGuide (default ~/.local/share/BiosecurityGuide).\n'
            'The application files live separately in BiosecurityGuide-app.\n'
            'Old versions are retained there. Downgrades and conflicting versions are rejected.\n'
        )
        hashes = []
        for path in sorted(stage.rglob('*')):
            if path.is_symlink():
                path.resolve().relative_to(stage.resolve())
            elif path.is_file():
                hashes.append(f'{hashlib.sha256(path.read_bytes()).hexdigest()}  {path.relative_to(stage).as_posix()}')
        (stage / 'SHA256SUMS').write_text('\n'.join(hashes) + '\n')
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
    parser.add_argument('--image', type=Path, required=True)
    parser.add_argument('--version', required=True)
    parser.add_argument('--commit', required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    print(package(args.image, args.version, args.commit, args.output))
