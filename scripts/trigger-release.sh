#!/usr/bin/env bash
# @license
# Copyright 2027 Sikik AAAA x CPPxCBBxADB
# SPDX-License-Identifier: Apache-2.0
#
# Skrip helper lokal buat bikin tag v* dan nge-push ke GitHub supaya workflow Release Android APK langsung jalan otomatis.

set -euo pipefail

VERSION_ARG="${1:-}"
REMOTE_NAME="${2:-origin}"

if [ "$VERSION_ARG" = "-h" ] || [ "$VERSION_ARG" = "--help" ]; then
  echo "Penggunaan: ./scripts/trigger-release.sh [versi-tag] [remote]"
  echo "Contoh:     ./scripts/trigger-release.sh v1.0.5 origin"
  echo "Versi tanpa awalan v akan ditambahkan otomatis."
  exit 0
fi

if [ -z "$VERSION_ARG" ]; then
  if [ -f "app/build.gradle.kts" ]; then
    DETECTED="$(grep -m1 -E '^\s*versionName\s*=' app/build.gradle.kts | sed -E 's/.*"([^"]+)".*/\1/' || true)"
    VERSION_ARG="v${DETECTED:-1.0.0}"
  else
    echo "Penggunaan: ./scripts/trigger-release.sh <versi-tag> [remote]"
    echo "Contoh:     ./scripts/trigger-release.sh v1.0.0"
    exit 1
  fi
fi

# Pastikan awalan 'v' agar cocok dengan trigger tag 'v*' di GitHub Actions
case "$VERSION_ARG" in
  v*) TAG_NAME="$VERSION_ARG" ;;
  *)  TAG_NAME="v${VERSION_ARG}" ;;
esac

if ! git rev-parse --is-inside-work-tree > /dev/null 2>&1; then
  echo "Error: folder ini bukan repository git."
  exit 1
fi

if ! git remote get-url "$REMOTE_NAME" > /dev/null 2>&1; then
  echo "Error: git remote '$REMOTE_NAME' tidak ditemukan."
  exit 1
fi

if [ -n "$(git status --porcelain)" ]; then
  echo "Error: masih ada perubahan belum di-commit. Commit atau stash dulu sebelum membuat tag rilis."
  exit 1
fi

if git rev-parse -q --verify "refs/tags/${TAG_NAME}" > /dev/null; then
  echo "Error: tag '${TAG_NAME}' sudah ada secara lokal. Gunakan versi baru (mis. v1.0.1)."
  exit 1
fi

if git ls-remote --tags "$REMOTE_NAME" "refs/tags/${TAG_NAME}" | grep -q "refs/tags/${TAG_NAME}"; then
  echo "Error: tag '${TAG_NAME}' sudah ada di remote '${REMOTE_NAME}'. Gunakan versi baru."
  exit 1
fi

CURRENT_BRANCH="$(git rev-parse --abbrev-ref HEAD)"
echo "Mem-push branch '${CURRENT_BRANCH}' dan tag '${TAG_NAME}' ke '${REMOTE_NAME}'..."
git push "$REMOTE_NAME" "$CURRENT_BRANCH"
git tag -a "$TAG_NAME" -m "Release Vaultline ${TAG_NAME}"
git push "$REMOTE_NAME" "$TAG_NAME"

echo "Selesai! GitHub Actions 'Release Android APK' otomatis berjalan untuk tag ${TAG_NAME}."
