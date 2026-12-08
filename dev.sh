#!/usr/bin/env bash
# Local desktop development. No installation or release preparation.
set -euo pipefail
umask 0007
project_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
mode="${1:-run}"
if (( $# > 1 )) || [[ "$mode" != run && "$mode" != debug && "$mode" != verify && "$mode" != help ]]; then
    printf 'Usage: %s [run|debug|verify|help]\n' "$0" >&2
    exit 2
fi
if [[ "$mode" == help ]]; then
    printf '%s\n' './dev.sh        Open the desktop app from source.' './dev.sh debug  Wait for an IDE debugger at localhost:5005.' './dev.sh verify Check the development build without opening a window.' 'After editing, close the app and rerun the command. No installer or version bump is needed.'
    exit 0
fi

if [[ "$mode" != verify && -z "${DISPLAY:-}" ]]; then
    printf '%s\n' 'A graphical desktop session is required. Run this command from your desktop terminal.' "For a build-only check, use: $0 verify" >&2
    exit 1
fi

# The toolchain is pinned to JDK 25. Prefer the caller's matching JDK, then this workstation's JDK.
dev_java_home=''
for candidate in "${JAVA_HOME:-}" /usr/lib/jvm/java-25-openjdk; do
    if [[ -n "$candidate" && -x "$candidate/bin/javac" ]]; then
        if compiler_version="$("$candidate/bin/javac" --version 2>/dev/null)" && [[ "$compiler_version" =~ ^javac\ 25([.+-]|$) ]]; then
            dev_java_home="$candidate"
            break
        fi
    fi
done
if [[ -z "$dev_java_home" ]]; then
    printf '%s\n' 'JDK 25 is required. Set JAVA_HOME to your JDK 25 installation and retry.' >&2
    exit 1
fi
export JAVA_HOME="$dev_java_home"

if [[ -n "${BIOSECURITY_DEV_ROOT:-}" ]]; then
    dev_root="$BIOSECURITY_DEV_ROOT"
elif [[ -d /work/artifacts && -w /work/artifacts ]]; then
    dev_root="/work/artifacts/biosecurity-dev-$(id -un)"
else
    dev_root="$project_dir/.dev-build"
fi
mkdir -p -- "$dev_root"
dev_root="$(cd -- "$dev_root" && pwd)"
export BIOSECURITY_BUILD_ROOT="$dev_root"
# Gradle daemon registries are private (0700); a writable shared parent is not enough.
# Ignore an inherited shared GRADLE_USER_HOME. A dedicated override must belong to this user.
export GRADLE_USER_HOME="${BIOSECURITY_DEV_GRADLE_HOME:-${XDG_CACHE_HOME:-$HOME/.cache}/BiosecurityGuide/gradle}"
if [[ "$GRADLE_USER_HOME" != /* ]]; then
    printf '%s\n' 'BIOSECURITY_DEV_GRADLE_HOME (or XDG_CACHE_HOME) must be an absolute path.' >&2
    exit 1
fi
(umask 0077; mkdir -p -- "$GRADLE_USER_HOME")
if [[ ! -O "$GRADLE_USER_HOME" || ! -w "$GRADLE_USER_HOME" ]]; then
    printf 'Gradle needs a private cache owned by %s: %s\n' "$(id -un)" "$GRADLE_USER_HOME" >&2
    exit 1
fi
# Development preferences belong to the current user, apart from the installed application.
export XDG_DATA_HOME="${BIOSECURITY_DEV_DATA_HOME:-${XDG_DATA_HOME:-$HOME/.local/share}/BiosecurityGuide-development}"

arguments=(:desktopApp:run --project-cache-dir "$dev_root/project-cache" --console=plain)
if [[ "$mode" == debug ]]; then
    arguments+=(--debug-jvm)
    printf '%s\n' 'Waiting for a Remote JVM Debug connection at localhost:5005. The window opens after attaching.'
elif [[ "$mode" == verify ]]; then
    arguments+=(--args=--verify)
else
    printf '%s\n' 'Opening Biosecurity Guide AU from source. Close the window or press Ctrl+C to stop.'
fi
cd -- "$project_dir"
exec "$project_dir/gradlew" "${arguments[@]}"
