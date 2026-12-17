# JVN 0.11.0 — Offline editing and recovery

Install Engine Hub and open the Editor or preview a visual novel without a first-run Gradle download. Source builds and game exports may still require internet access.

- The Hub verifies installed files and keeps the previous workspace when repairing a damaged installation.
- The Editor writes files atomically and takes recovery snapshots of unsaved file tabs every 15 seconds. Choose **Open Recovery Draft** under File and use **Save As** to restore a copy.
- Text undo and redo follow the focused editor. Failed saves stop hot reload.
- Save migration preserves the original JSON file. Older engines with this protection refuse to overwrite saves from newer schemas.

Choose the Windows x64 installer, Apple Silicon disk image or Linux x64 Debian package. Portable archives and the tutorial are included below. This is a preview build. The macOS app uses an ad-hoc signature.
