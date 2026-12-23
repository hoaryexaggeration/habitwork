#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

usage() {
    echo "Usage: ./build.sh [phase-number]"
    echo "  phase-number: 0, 1, 2, ... (default: read from current branch name, for example phase-01-foundation -> 1)"
    echo "  First build of a phase is vN (for example v1)."
    echo "  Each later build of that phase with changed sources is vN.01, vN.02, and so on."
}

phase_arg="${1:-}"
branch="$(git rev-parse --abbrev-ref HEAD 2>/dev/null || true)"

if [ -n "$phase_arg" ]; then
    if ! [[ "$phase_arg" =~ ^[0-9]+$ ]]; then
        echo "Error: phase number must be a non-negative integer." >&2
        usage >&2
        exit 1
    fi
    phase=$((10#$phase_arg))
elif [[ "$branch" =~ ^phase-([0-9]+) ]]; then
    phase=$((10#${BASH_REMATCH[1]}))
else
    echo "Error: cannot read a phase number from branch '$branch'." >&2
    usage >&2
    exit 1
fi

phase_pad="$(printf '%02d' "$phase")"
state_dir="$ROOT_DIR/.build-state"
state_file="$state_dir/phase-${phase_pad}.state"
mkdir -p "$state_dir"

# Hash only files that change the APK. Build outputs and local reports are excluded.
source_fingerprint() {
    {
        for file in build.gradle.kts settings.gradle.kts gradle.properties docker-compose.yml app/build.gradle.kts app/proguard-rules.pro; do
            if [ -f "$file" ]; then
                sha256sum "$file"
            fi
        done
        for dir in app/src app/schemas; do
            if [ -d "$dir" ]; then
                find "$dir" -type f -print0 | LC_ALL=C sort -z | xargs -0 -r sha256sum
            fi
        done
    } | sha256sum | awk '{print $1}'
}

STATE_FINGERPRINT=""
STATE_REVISION=0
if [ -f "$state_file" ]; then
    # shellcheck disable=SC1090
    source "$state_file"
fi

fingerprint="$(source_fingerprint)"
if [ -z "$STATE_FINGERPRINT" ]; then
    revision=0
elif [ "$fingerprint" = "$STATE_FINGERPRINT" ]; then
    revision=$STATE_REVISION
else
    revision=$((STATE_REVISION + 1))
fi

version="v${phase}"
if [ "$revision" -gt 0 ]; then
    version="$(printf 'v%s.%02d' "$phase" "$revision")"
fi
# Monotonic across phases and revisions. Version 1 base is 10001.
version_code=$((phase * 10000 + revision + 1))
dist_dir="dist/phase-${phase_pad}"
apk_path="$dist_dir/habitwork-${version}.apk"
built_apk="app/build/outputs/apk/debug/app-debug.apk"

# Build the build image only when it is missing or Dockerfile changed.
image_name="habitwork-habitwork-builder:latest"
image_stamp="$state_dir/docker-image.sha"
dockerfile_hash="$(sha256sum Dockerfile | awk '{print $1}')"
if ! docker image inspect "$image_name" >/dev/null 2>&1 \
    || [ ! -f "$image_stamp" ] \
    || [ "$(cat "$image_stamp")" != "$dockerfile_hash" ]; then
    echo "Preparing Docker build image (cached after first run)..."
    docker compose build habitwork-builder
    printf '%s\n' "$dockerfile_hash" > "$image_stamp"
else
    echo "Using cached Docker build image."
fi

mkdir -p "$ROOT_DIR/.gradle"
# Keep the debug signing key across builds, so new APKs install over old APKs.
mkdir -p "$ROOT_DIR/.android"
echo "Building HabitWork phase $phase_pad as $version (versionCode $version_code)..."
docker compose run --rm \
    -e HABITWORK_API_BASE_URL="${HABITWORK_API_BASE_URL:-}" \
    habitwork-builder \
    gradle :app:assembleDebug --no-daemon --console=plain \
    -Phabitwork.versionName="$version" \
    -Phabitwork.versionCode="$version_code"

if [ ! -f "$built_apk" ]; then
    echo "Error: build finished but APK was not found at $built_apk" >&2
    exit 1
fi

mkdir -p "$dist_dir"
rm -f "$apk_path"
cp "$built_apk" "$apk_path"
chmod 644 "$apk_path" 2>/dev/null || true

{
    printf 'STATE_FINGERPRINT=%s\n' "$fingerprint"
    printf 'STATE_REVISION=%s\n' "$revision"
    printf 'STATE_VERSION=%s\n' "$version"
    printf 'STATE_VERSION_CODE=%s\n' "$version_code"
    printf 'STATE_APK=%s\n' "$apk_path"
} > "$state_file.tmp"
mv "$state_file.tmp" "$state_file"

echo ""
echo "Build complete!"
echo "  Phase:       $phase_pad"
echo "  Version:     $version (versionCode $version_code)"
echo "  APK:         $apk_path"
echo "  Size:        $(wc -c < "$apk_path") bytes"
echo ""
echo "To install on device:"
echo "  adb install $apk_path"
