# Rapfi Integration for gomoku-bot

This document describes how to integrate Rapfi (a strong Gomoku AI with NNUE evaluation) into gomoku-bot.

## Download Rapfi

Download Rapfi prebuilt binary from GitHub:

```bash
# Option 1: Using the download script
cd gomoku-bot
bash scripts/download-rapfi.sh

# Option 2: Manual download
# Download from: https://github.com/dhbloo/rapfi/releases
# - pbrain-rapfi-linux-avx2.zip (for most modern CPUs)
# - pbrain-rapfi-linux.zip (for older CPUs)

cd gomoku-bot/assets/rapfi
unzip pbrain-rapfi-linux-avx2.zip
chmod +x pbrain-rapfi
```

## Directory Structure

After downloading, your directory structure should be:

```
gomoku-bot/
├── assets/
│   ├── rapfi/
│   │   ├── pbrain-rapfi        # Rapfi executable
│   │   ├── config.toml         # Rapfi config
│   │   └── Networks/           # NNUE weight files
│   └── nnue/
│       └── mix9svqfreestyle_bsmix.bin.lz4
└── ...
```

## Build with Rapfi Feature

```bash
# Build with Rapfi support
cargo build -p gomoku-bot --features rapfi --release

# Or build without Rapfi (will fall back to native AI)
cargo build -p gomoku-bot
```

## Usage

```bash
# Native AI mode (Level 1-14)
cargo run -p gomoku-bot -- --level 10

# Rapfi NNUE mode (Level 15-20)
cargo run -p gomoku-bot --features rapfi --release -- --level 18
```

## Engine Selection

| Level | Engine | ELO Estimate |
|-------|--------|--------------|
| 1-10 | Native Alpha-Beta | ~1500 |
| 11-14 | Native + VCF | ~1800 |
| 15-20 | Rapfi NNUE | 3000+ |

## Troubleshooting

### Rapfi executable not found
```
Error: Rapfi executable not found: gomoku-bot/assets/rapfi/pbrain-rapfi
```
Make sure you downloaded and extracted the Rapfi binary to `gomoku-bot/assets/rapfi/`.

### Permission denied
```
chmod +x gomoku-bot/assets/rapfi/pbrain-rapfi
```

### Rapfi crashes or hangs
- Check that the `Networks/` directory is present with weight files
- Ensure you're using the correct binary for your CPU (AVX2, AVX512, etc.)

## Performance Notes

- Rapfi requires ~1GB RAM for NNUE evaluation
- First move may take a few seconds to load the neural network
- Subsequent moves are much faster due to NNUE caching

## License

Rapfi is licensed under GPL-3.0. When using Rapfi, gomoku-bot is also licensed under GPL-3.0.
This is acceptable for CLI distribution but note that `gomoku-ai` remains Apache 2.0 licensed for Android.
