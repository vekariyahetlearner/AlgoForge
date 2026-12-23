#!/usr/bin/env bash
# Verify hardened Linux Desktop .deb and portable .tar.gz release artifacts before publishing.
set -euo pipefail

if [[ $# -ne 2 ]]; then
    echo "Usage: $0 path/to/algoforge.deb path/to/AlgoForge-linux-amd64.tar.gz" >&2
    exit 2
fi

deb_file="$1"
tar_file="$2"

[[ -f "$deb_file" ]] || { echo "Missing .deb file: $deb_file" >&2; exit 1; }
[[ -f "$tar_file" ]] || { echo "Missing .tar.gz file: $tar_file" >&2; exit 1; }

tmp_ctrl="$(mktemp -d)"
trap 'rm -rf "$tmp_ctrl"' EXIT

dpkg-deb --info "$deb_file" >/dev/null
dpkg-deb --control "$deb_file" "$tmp_ctrl"

for script in preinst postinst prerm postrm; do
    [[ -f "$tmp_ctrl/$script" ]] || { echo "Missing maintainer script: $script" >&2; exit 1; }
    sh -n "$tmp_ctrl/$script"
done

control="$(cat "$tmp_ctrl/control")"
grep -q "^Package: algoforge$" <<<"$control" || { echo "Invalid Package field in control" >&2; exit 1; }
grep -q "^Architecture: amd64$" <<<"$control" || { echo "Expected amd64 architecture" >&2; exit 1; }
grep -q "^Replaces: algoforge$" <<<"$control" || { echo "Missing Replaces: algoforge for smooth upgrades" >&2; exit 1; }

depends_line="$(grep "^Depends:" <<<"$control")"
for t64_pair in "libasound2t64:libasound2" "libglib2.0-0t64:libglib2.0-0" "libpng16-16t64:libpng16-16"; do
    pkg_t64="${t64_pair%%:*}"
    pkg_old="${t64_pair##*:}"
    if grep -qE "(^|[,[:space:]])${pkg_t64}(,| |$)" <<<"$depends_line"; then
        grep -qF "${pkg_t64} | ${pkg_old}" <<<"$depends_line" || {
            echo "Missing cross-distro dependency fallback: ${pkg_t64} | ${pkg_old}" >&2
            exit 1
        }
    fi
done
grep -qF "libasound2t64 | libasound2" <<<"$depends_line" || {
    echo "Missing required audio dependency fallback (libasound2t64 | libasound2)" >&2
    exit 1
}

contents="$(dpkg-deb --contents "$deb_file")"
grep -q "opt/algoforge/bin/AlgoForge" <<<"$contents" || { echo "Missing /opt/algoforge/bin/AlgoForge in .deb" >&2; exit 1; }
grep -q "opt/algoforge/lib/algoforge-AlgoForge.desktop" <<<"$contents" || { echo "Missing .desktop entry in .deb" >&2; exit 1; }

tar_verbose="$(tar -tvzf "$tar_file")"
grep -q " AlgoForge/bin/AlgoForge\$" <<<"$tar_verbose" || { echo "Missing AlgoForge/bin/AlgoForge in portable archive" >&2; exit 1; }
grep -Eq '^-rwx.* AlgoForge/bin/AlgoForge$' <<<"$tar_verbose" || { echo "AlgoForge/bin/AlgoForge is not executable in tarball" >&2; exit 1; }

echo "Verified Linux Desktop .deb and portable .tar.gz artifacts:"
sha256sum "$deb_file" "$tar_file"
