#!/bin/bash
set -e

echo "Building HabitWork app using Docker..."

# Build the app
docker compose build habitwork-builder
docker compose run --rm habitwork-builder

echo "Build complete! APK location:"
ls -la app/build/outputs/apk/debug/app-debug.apk

echo ""
echo "To install on device:"
echo "  adb install app/build/outputs/apk/debug/app-debug.apk"
echo ""
echo "To decompile and inspect:"
echo "  docker compose run --rm habitwork-runtime"