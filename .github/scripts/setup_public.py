"""Set up declared SDK/WiX prerequisites on disposable GitHub-hosted runners."""
import os
from pathlib import Path
import subprocess


def main():
    temporary = Path(os.environ['RUNNER_TEMP'])
    with open(os.environ['GITHUB_ENV'], 'a', encoding='utf-8') as out:
        for name, folder in [('BIOSECURITY_BUILD_ROOT', 'biosecurity-build'), ('PUBLIC_ARTIFACT_ROOT', 'biosecurity-artifacts'), ('GRADLE_USER_HOME', 'gradle')]:
            out.write(f'{name}={temporary/folder}\n')
    sdk = Path(os.environ['ANDROID_HOME'])
    manager = sdk/'cmdline-tools/latest/bin'/('sdkmanager.bat' if os.name == 'nt' else 'sdkmanager')
    if not manager.is_file():
        raise ValueError('Expected Android SDK command-line tools on the standard hosted image')
    subprocess.run([str(manager), '--licenses'], input='y\n'*100, text=True, check=True)
    subprocess.run([str(manager), 'platforms;android-37.2', 'build-tools;37.0.0', 'platform-tools'], check=True)
    if os.name == 'nt':
        wix = Path(os.environ.get('WIX', r'C:\Program Files (x86)\WiX Toolset v3.14'))/'bin'
        if not (wix/'candle.exe').is_file() or not (wix/'light.exe').is_file():
            raise ValueError('WiX 3.x candle/light are required by this JDK25 packaging configuration')
        with open(os.environ['GITHUB_PATH'], 'a', encoding='utf-8') as out:
            out.write(str(wix)+'\n')
        subprocess.run([str(wix/'candle.exe'), '-?'], check=True)


if __name__ == '__main__':
    main()
