#!/bin/bash
# Download Rapfi prebuilt binary for gomoku-bot
# Rapfi is a strong Gomoku/Renju AI engine with NNUE evaluation

set -e

RAPFI_VERSION="240609"
RAPFI_URL="https://github.com/dhbloo/rapfi/releases/download/${RAPFI_VERSION}/pbrain-rapfi-linux-avx2.zip"
OUTPUT_DIR="gomoku-bot/assets/rapfi"
ZIP_FILE="pbrain-rapfi-linux-avx2.zip"

echo "Downloading Rapfi ${RAPFI_VERSION}..."

mkdir -p "${OUTPUT_DIR}"
cd "${OUTPUT_DIR}"

if [ -f "pbrain-rapfi" ]; then
    echo "Rapfi already downloaded!"
    chmod +x pbrain-rapfi
    exit 0
fi

wget "${RAPFI_URL}" -O "${ZIP_FILE}"
unzip -o "${ZIP_FILE}"
rm "${ZIP_FILE}"
chmod +x pbrain-rapfi

echo "Rapfi installed successfully!"
ls -la pbrain-rapfi config.toml Networks/
