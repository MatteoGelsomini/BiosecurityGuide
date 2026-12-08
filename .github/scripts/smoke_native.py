"""Exercise desktop packages only in disposable standard GitHub-hosted jobs."""
import json
import os
from pathlib import Path
import platform
import subprocess
import tarfile
import zipfile

from release_contract import check_archive, digest

NOTICES = ('LICENSE.txt', 'CONTENT-LICENSE.txt', 'CC-BY-4.0.txt',
           'THIRD_PARTY_NOTICES.txt', 'APACHE-2.0.txt', 'OFL-1.1.txt', 'INSTALL-LICENCES.txt')


def check_notices(folder, reference):
    for name in NOTICES:
        actual, original = folder/name, reference/name
        if (not actual.is_file() or actual.is_symlink() or not original.is_file()
                or not original.stat().st_size or digest(actual) != digest(original)):
            raise ValueError(f'Missing or changed installed licence notice: {name}')


def unpack(path, destination, expected):
    check_archive(path, expected)
    destination.mkdir()
    if path.suffix == '.zip':
        with zipfile.ZipFile(path) as archive:
            archive.extractall(destination)
    else:
        with tarfile.open(path, 'r:gz') as archive:
            archive.extractall(destination, filter='data')
    return next(destination.iterdir())


def verify_image(image, expected, environment, preferences, windows, log):
    launcher = image/('BiosecurityGuide.exe' if windows else 'bin/BiosecurityGuide')
    if log.exists() or log.is_symlink():
        raise ValueError('Native verification requires a fresh report file')
    subprocess.run([str(launcher), '--verify', '--output', str(log.resolve())], env=environment,
                   capture_output=True, text=True, check=True, timeout=90)
    if not log.is_file() or log.is_symlink():
        raise ValueError('Native launcher did not create its verification report')
    values = dict(line.split('=', 1) for line in log.read_text(encoding='utf-8').splitlines() if '=' in line)
    if (values.get('version') != expected['version'] or values.get('commit') != expected['commit']
            or int(values.get('topics', '0')) <= 0
            or Path(values.get('preferences', '')).resolve() != preferences.resolve()):
        raise ValueError('Installed runtime identity or profile location mismatch')
    if preferences.parent.exists():
        raise ValueError('Read-only package verification created a user profile directory')


def run_msi(msi, destination, log, *, uninstall=False):
    command = ['msiexec.exe', '/x' if uninstall else '/i', str(msi), '/qn', '/norestart', '/L*v', str(log)]
    command_line = subprocess.list2cmdline(command)
    if not uninstall:
        if any(char in str(destination) for char in ('"', '\r', '\n', '\0')):
            raise ValueError('Invalid Windows installation path')
        # msiexec parses PROPERTY="value with spaces", unlike the CRT argument
        # quoting used by Python lists (which quotes the entire PROPERTY=value).
        command_line += f' INSTALLDIR="{destination}"'
    print(f'Native MSI {"uninstall" if uninstall else "install"}: {log}', flush=True)
    result = subprocess.run(command_line, shell=False, timeout=600)
    if result.returncode != 0:
        raise RuntimeError(f'MSI {"uninstall" if uninstall else "install"} returned {result.returncode}; see {log}')


def smoke_native(desktop, expected, notices):
    # A real MSI changes the user's installed-products registry. Never run this
    # helper on a maintainer workstation or a self-hosted runner.
    if os.environ.get('GITHUB_ACTIONS') != 'true' or os.environ.get('RUNNER_ENVIRONMENT') != 'github-hosted':
        raise ValueError('Native package smoke requires a disposable GitHub-hosted runner')
    system = platform.system()
    if system not in {'Linux', 'Windows'}:
        raise ValueError('Unsupported native smoke platform')
    windows = system == 'Windows'
    work = Path(os.environ['RUNNER_TEMP']).resolve()/'biosecurity native smoke'
    work.mkdir()  # Refuse stale evidence or an existing installation.
    environment = dict(os.environ)
    data = work/'profile root'
    environment['APPDATA' if windows else 'XDG_DATA_HOME'] = str(data)
    environment.pop('DISPLAY', None)
    environment.pop('WAYLAND_DISPLAY', None)
    validations = []
    portable = [p for p in desktop.iterdir() if '-portable.' in p.name]
    if len(portable) != 1:
        raise ValueError('Expected exactly one portable package')
    portable_image = unpack(portable[0], work/'portable extracted', expected)
    check_notices(portable_image, notices)
    check_notices(portable_image/('app/licences' if windows else 'lib/app/licences'), notices)
    verify_image(portable_image, expected, environment, portable_image/'data/user.json', windows, work/'portable.log')
    validations.append('native portable launcher/runtime identity, full licences and no profile writes')
    if windows:
        candidates = list(desktop.glob('*.msi'))
        if len(candidates) != 1:
            raise ValueError('Expected exactly one MSI installer')
        installed = work/'installed application'
        failure = None
        try:
            run_msi(candidates[0].resolve(), installed, work/'msi-install.log')
            check_notices(installed/'app/licences', notices)
            verify_image(installed, expected, environment, data/'BiosecurityGuide/user.json', True, work/'installed.log')
        except Exception as error:
            failure = error
            raise
        finally:
            try:
                run_msi(candidates[0].resolve(), installed, work/'msi-uninstall.log', uninstall=True)
            except Exception as cleanup_error:
                if failure is None:
                    raise
                failure.add_note(f'MSI cleanup also failed: {cleanup_error}')
        if (installed/'BiosecurityGuide.exe').exists():
            raise ValueError('MSI uninstall left the application launcher installed')
        validations.append('native MSI unattended install, installed launcher/runtime, full licences and uninstall')
    else:
        installers = [p for p in desktop.glob('*.tar.gz') if '-portable.' not in p.name]
        if len(installers) != 1:
            raise ValueError('Expected exactly one Linux installer archive')
        bundle = unpack(installers[0], work/'installer extracted', expected)
        check_notices(bundle, notices)
        # CI has no terminal. Installation must require explicit --yes.
        rejected = subprocess.run(['bash', str(bundle/'install.sh'), '--console'], env=environment,
                                  stdin=subprocess.DEVNULL, capture_output=True, text=True, timeout=120)
        if rejected.returncode != 2 or data.exists():
            raise ValueError('Unattended Linux install did not require explicit consent')
        command = ['bash', str(bundle/'install.sh'), '--console', '--yes']
        for attempt in (1, 2):
            result = subprocess.run(command, env=environment, stdin=subprocess.DEVNULL,
                                    capture_output=True, text=True, check=True, timeout=180)
            (work/f'linux-install-{attempt}.log').write_text(result.stdout + result.stderr, encoding='utf-8')
        installed = data/'BiosecurityGuide-app/current/BiosecurityGuide'
        check_notices(installed/'lib/app/licences', notices)
        verify_image(installed, expected, environment, data/'BiosecurityGuide/user.json', False, work/'installed.log')
        validations.append('native Linux explicit unattended install and repeat install, full licences and no profile writes')
    (work/'receipt.json').write_text(json.dumps({'schemaVersion': 1, **expected, 'platform': system,
                                              'validation': validations}, indent=2)+'\n', encoding='utf-8')
    return validations
