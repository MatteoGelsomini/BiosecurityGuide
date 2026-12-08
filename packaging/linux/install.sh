#!/usr/bin/env bash
# Per-user, offline installer. User data lives separately in BiosecurityGuide/user.json.
set -euo pipefail
umask 077

bundle_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)
cd -- "$bundle_dir"
read -r version < VERSION
read -r arch < ARCH
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo 'Invalid version' >&2; exit 1; }
[[ "$(uname -m)" == "$arch" ]] || { echo "This package requires Linux $arch" >&2; exit 1; }
for command in sha256sum flock cp mv ln; do command -v "$command" >/dev/null; done
sha256sum --check --quiet SHA256SUMS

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
