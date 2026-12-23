#!/usr/bin/env bash
# Safe Linux installer/updater for AlgoForge Desktop (.deb on Debian/Ubuntu/Mint).
# Downloads into /tmp (world-readable for apt) and upgrades existing versions in place cleanly.
set -euo pipefail

TAG="${ALGOFORGE_RELEASE_TAG:-desktop-v0.5.10}"
VERSION="${TAG#desktop-v}"
DEB_NAME="algoforge_${VERSION}-1_amd64.deb"
BASE_URL="https://github.com/vekariyahetlearner/AlgoForge/releases/download/${TAG}"

if ! command -v dpkg >/dev/null 2>&1 || ! command -v apt-get >/dev/null 2>&1; then
    echo "Debian/Ubuntu apt/dpkg not found. Use the portable AlgoForge-${VERSION}-linux-amd64.tar.gz archive instead." >&2
    exit 1
fi

ARCH="$(dpkg --print-architecture)"
if [[ "$ARCH" != "amd64" ]]; then
    echo "Unsupported architecture '$ARCH'. Official AlgoForge Linux packages currently target amd64." >&2
    exit 1
fi

download_file() {
    local url="$1" dest="$2"
    if command -v curl >/dev/null 2>&1; then
        curl -fSL --retry 3 --retry-delay 2 "$url" -o "$dest"
    elif command -v wget >/dev/null 2>&1; then
        wget -q -O "$dest" "$url"
    else
        echo "Please install curl or wget first." >&2
        exit 1
    fi
}

run_sudo() {
    if [[ "${EUID:-$(id -u)}" -eq 0 ]]; then
        "$@"
    elif [[ -r /dev/tty ]]; then
        sudo "$@" < /dev/tty
    else
        sudo "$@"
    fi
}

WORK_DIR="$(mktemp -d /tmp/algoforge-install.XXXXXX)"
chmod 755 "$WORK_DIR"
trap 'rm -rf "$WORK_DIR"' EXIT

echo "Downloading ${DEB_NAME} from release ${TAG}..."
download_file "${BASE_URL}/${DEB_NAME}" "${WORK_DIR}/${DEB_NAME}"
download_file "${BASE_URL}/SHA256SUMS.txt" "${WORK_DIR}/SHA256SUMS.txt"
chmod 644 "${WORK_DIR}/${DEB_NAME}" "${WORK_DIR}/SHA256SUMS.txt"

(
    cd "$WORK_DIR"
    grep " ${DEB_NAME}\$" SHA256SUMS.txt | sha256sum -c -
)

echo "Installing AlgoForge ${VERSION} (preserves your progress, bookmarks, and browser sessions)..."
run_sudo apt-get update -qq || true
if ! run_sudo apt-get install -y --reinstall "${WORK_DIR}/${DEB_NAME}"; then
    run_sudo dpkg -i "${WORK_DIR}/${DEB_NAME}" || true
    run_sudo apt-get install -f -y
fi

echo "AlgoForge Desktop ${VERSION} installed successfully. Launch from your App Menu or run: algoforge"
