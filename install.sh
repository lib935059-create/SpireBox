#!/data/data/com.termux/files/usr/bin/bash
# Fetch the public community toolbox. No packages are installed until the user chooses option 1.
set -eu
if [ -z "${PREFIX:-}" ] || [ ! -x "$PREFIX/bin/pkg" ] || [ "$(uname -m)" != aarch64 ]; then
  echo '请使用 Android ARM64 的 Termux。' >&2
  exit 1
fi
command -v curl >/dev/null || { echo '请先按 Termux 官方说明安装 curl。' >&2; exit 1; }
umask 077
tmp=$(mktemp "$HOME/.spire-box-download.XXXXXX")
trap 'rm -f "$tmp"' EXIT
curl -fL --retry 3 https://raw.githubusercontent.com/lib935059-create/SpireBox/main/spire-box.sh -o "$tmp"
bash -n "$tmp"
echo '下载完成。即将打开 SpireBox 菜单；环境部署需在菜单中确认。'
bash "$tmp"
