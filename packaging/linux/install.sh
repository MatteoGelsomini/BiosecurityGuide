#!/usr/bin/env bash
# Per-user, offline installer. User data lives separately in BiosecurityGuide/user.json.
set -euo pipefail
umask 077

console=false
unattended=false
for argument in "$@"; do
    case "$argument" in
        --console) console=true ;;
        --yes) unattended=true; console=true ;;
        --help)
            printf '%s\n' 'Usage: bash install.sh [--console] [--yes]' \
                'Default: graphical installer when DISPLAY is available; otherwise interactive console.' \
                '--console  Read licence notices and confirm in a terminal.' \
                '--yes      Explicit unattended installation; notices stay in the installed package.'
            exit 0 ;;
        *) printf 'Unknown installer option: %s\n' "$argument" >&2; exit 2 ;;
    esac
done

bundle_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)
cd -- "$bundle_dir"
read -r version < VERSION
read -r arch < ARCH
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo 'Invalid version' >&2; exit 1; }
[[ "$(uname -m)" == "$arch" ]] || { echo "This package requires Linux $arch" >&2; exit 1; }
for command in sha256sum flock cp mv ln readlink; do command -v "$command" >/dev/null; done
# Check paths and required entries before starting any binary from the archive.
declare -A required=([install.sh]=1 [VERSION]=1 [COMMIT]=1 [ARCH]=1 \
    [INSTALL-LICENCES.txt]=1 [BiosecurityGuide/bin/BiosecurityGuide]=1)
pattern='^([a-f0-9]{64})  (.+)$'
verified=()
is_listed() {
    local candidate
    for candidate in "${verified[@]}"; do [[ "$candidate" == "$1" ]] && return 0; done
    return 1
}
while IFS= read -r row; do
    [[ "$row" =~ $pattern ]] || { echo 'Invalid checksum manifest' >&2; exit 1; }
    relative=${BASH_REMATCH[2]}
    [[ "$relative" != /* && "/$relative/" != */../* && "/$relative/" != */./* && "$relative" != *//* ]] || { echo 'Unsafe checksum path' >&2; exit 1; }
    is_listed "$relative" && { echo 'Duplicate checksum entry' >&2; exit 1; }
    resolved=$(readlink -f -- "$bundle_dir/$relative")
    [[ "$resolved" == "$bundle_dir/"* && -f "$resolved" ]] || { echo 'Checksum path leaves the package' >&2; exit 1; }
    verified+=("$relative")
    for name in "${!required[@]}"; do
        if [[ "$relative" == "$name" ]]; then unset "required[$name]"; fi
    done
done < SHA256SUMS
(( ${#required[@]} == 0 )) || { echo 'Required installer files are missing from the checksum manifest' >&2; exit 1; }
# Every loadable dependency must be covered, not just the top-level launcher.
# Bash globstar does not descend through directory symlinks; validate each link separately.
shopt -s globstar nullglob dotglob
for relative in **/*; do
    if [[ -L "$relative" ]]; then
        resolved=$(readlink -f -- "$bundle_dir/$relative")
        [[ "$resolved" == "$bundle_dir/"* && -e "$resolved" ]] || { echo 'A package symlink leaves the bundle' >&2; exit 1; }
    elif [[ -f "$relative" && "$relative" != SHA256SUMS ]]; then
        is_listed "$relative" || { echo 'A package file is missing from the checksum manifest' >&2; exit 1; }
    fi
done
shopt -u globstar nullglob dotglob
sha256sum --check --quiet SHA256SUMS

if [[ "$console" == false && -n "${DISPLAY:-}" ]]; then
    [[ -x "$bundle_dir/BiosecurityGuide/bin/BiosecurityGuide" ]] || { echo 'Application launcher is not executable' >&2; exit 1; }
    exec "$bundle_dir/BiosecurityGuide/bin/BiosecurityGuide" --installer "$bundle_dir"
fi
printf 'Biosecurity Guide AU %s — per-user installer\n' "$version"
if [[ "$unattended" == false ]]; then
    [[ -t 0 ]] || { echo 'Use a terminal to review the notices, or --yes for an explicit unattended install.' >&2; exit 2; }
    cat -- INSTALL-LICENCES.txt
    printf '\nClose the app before updating. Install for your account now? [y/N] '
    read -r answer || exit 0
    [[ "$answer" == y || "$answer" == Y || "$answer" == yes ]] || { echo 'Installation cancelled. No installation files changed.'; exit 0; }
else
    printf 'Unattended installation requested. Full licence notices: %s/INSTALL-LICENCES.txt\n' "$bundle_dir"
fi

# No installation directories or user profile have been touched before confirmation.
data_root=${XDG_DATA_HOME:-"$HOME/.local/share"}
[[ "$data_root" == /* ]] || { echo 'XDG_DATA_HOME must be absolute' >&2; exit 1; }
app_root="$data_root/BiosecurityGuide-app"
mkdir -p -- "$app_root/releases" "$data_root/applications"
exec 9>"$app_root/install.lock"
flock -n 9 || { echo 'Another Biosecurity Guide AU install is running' >&2; exit 1; }

if [[ -e "$app_root/current/VERSION" ]]; then
    read -r installed < "$app_root/current/VERSION"
    [[ "$installed" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo 'Invalid installed version' >&2; exit 1; }
    IFS=. read -r old_major old_minor old_patch <<< "$installed"
    IFS=. read -r new_major new_minor new_patch <<< "$version"
    if (( 10#$new_major < 10#$old_major || (10#$new_major == 10#$old_major && 10#$new_minor < 10#$old_minor) ||
          (10#$new_major == 10#$old_major && 10#$new_minor == 10#$old_minor && 10#$new_patch < 10#$old_patch) )); then
        echo "Refusing downgrade from $installed to $version" >&2; exit 1
    fi
fi

release_dir="$app_root/releases/$version"
stage_dir=''
link_tmp="$app_root/current.pending.$$"
desktop_tmp="$data_root/applications/biosecurity-guide.desktop.pending.$$"
cleanup() {
    [[ -z "$stage_dir" ]] || rm -rf -- "$stage_dir"
    rm -f -- "$link_tmp" "$desktop_tmp"
}
trap cleanup EXIT
if [[ -e "$release_dir" ]]; then
    cmp -s SHA256SUMS "$release_dir/SHA256SUMS" || { echo 'This version is already installed with different content' >&2; exit 1; }
    (cd -- "$release_dir" && sha256sum --check --quiet SHA256SUMS)
else
    stage_dir=$(mktemp -d "$app_root/releases/.install-$version.XXXXXX")
    cp -a -- . "$stage_dir/"
    (cd -- "$stage_dir" && sha256sum --check --quiet SHA256SUMS)
    mv -- "$stage_dir" "$release_dir"
    stage_dir=''
fi

# Atomic switch: an interrupted copy never replaces the active installation.
ln -s -- "releases/$version" "$link_tmp"
mv -Tf -- "$link_tmp" "$app_root/current"
launcher="$app_root/current/BiosecurityGuide/bin/BiosecurityGuide"
icon="$app_root/current/BiosecurityGuide/lib/BiosecurityGuide.png"
# Escape desktop Exec reserved characters, including field-code percent signs.
exec_path=${launcher//\\/\\\\}
exec_path=${exec_path//\"/\\\"}
exec_path=${exec_path//\`/\\\`}
exec_path=${exec_path//\$/\\\$}
exec_path=${exec_path//%/%%}
cat > "$desktop_tmp" <<EOF
[Desktop Entry]
Type=Application
Name=Biosecurity Guide AU
Comment=Offline Australian biosecurity and customs reference
Exec="$exec_path"
Icon=$icon
Terminal=false
Categories=Education;Reference;
EOF
mv -f -- "$desktop_tmp" "$data_root/applications/biosecurity-guide.desktop"
printf 'Installed Biosecurity Guide AU %s\nLaunch from your application menu or run:\n%s\n' "$version" "$launcher"
printf 'Bookmarks and preferences preserved in %s/BiosecurityGuide/\n' "$data_root"
