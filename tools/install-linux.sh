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

WORK_DIR="$(mktemp -d /tmp/algoforge-install.XXXXXX)"
chmod 755 "$WORK_DIR"
trap 'rm -rf "$WORK_DIR"' EXIT

echo "Downloading ${DEB_NAME} from release ${TAG}..."
curl -fsSL "${BASE_URL}/${DEB_NAME}" -o "${WORK_DIR}/${DEB_NAME}"
curl -fsSL "${BASE_URL}/SHA256SUMS.txt" -o "${WORK_DIR}/SHA256SUMS.txt"

(
    cd "$WORK_DIR"
    grep " ${DEB_NAME}\$" SHA256SUMS.txt | sha256sum -c -
)

echo "Installing AlgoForge ${VERSION} (keeps your existing progress, bookmarks, and browser sessions)..."
sudo apt-get update -qq || true
if ! sudo apt-get install -y --reinstall "${WORK_DIR}/${DEB_NAME}"; then
    sudo dpkg -i "${WORK_DIR}/${DEB_NAME}" || true
    sudo apt-get install -f -y
fi

echo "AlgoForge Desktop ${VERSION} installed successfully. Launch from your App Menu or run: algoforge"
