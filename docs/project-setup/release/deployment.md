# Deployment & Packaging

For a first test release, build a **Desktop bundle** for your own computer. It includes Java so a tester can extract the ZIP and run the game. During export, JVN compares the copy with the checksum recorded at build time.

[Build in the editor](#overview) · [Build from the command line](#build-pipeline) · [Check the download](#distribution-checklist) · [Publish the Engine Hub](#publish-the-engine-hub-desktop-apps)

## Overview

1. Save the game, run it once and confirm the opening scene works. Open **Build → Build & Publish...** in the [editor](../../editor/core/build-workspace.md).
2. On **Package**, choose **Desktop bundle**, your platform and the correct architecture. Check the game name, version, entry script and selected release profile.
3. On **Checks**, run **Scan Game Content** and **Package Preflight**. Fix missing files and spelling or capitalization errors, then repeat the checks.
4. Choose **Ship Desktop**. If the selected runtime is missing from the cache, the build downloads and verifies it. Wait for a successful build. The other formats use **Ship Portable** and **Ship Native**.
5. To check the existing build again, open **Release → Advanced release workflows → Verify Packaged Build**. Keep the same package settings.
6. On **Artifacts**, select the new package for the correct target. Choose **Export verified package…** and select an empty folder outside the build output. Wait for **SHA-256 verified**. Keep both the package and its `.sha256` file.
7. Complete the [distribution checklist](#distribution-checklist) on the target machine before sharing the download.

## Build Pipeline

For an automated build, start in the engine checkout with JDK 21. Set the game path to the folder containing `jvn.project`. Check its `vn` or `jes` type and entry script. Run each command only after the previous one succeeds.

### Linux and macOS

```bash
GAME="/absolute/path/to/game"
./gradlew preflightJvnGameBuild "-PjvnGameProject=$GAME" -PjvnPackageMode=bundled -PjvnGameTarget=current
./gradlew assembleJvnGameRelease "-PjvnGameProject=$GAME" -PjvnPackageMode=bundled -PjvnGameTarget=current
./gradlew smokeTestJvnGameRelease "-PjvnGameProject=$GAME" -PjvnPackageMode=bundled -PjvnGameTarget=current
```

### Windows PowerShell

```powershell
$game = 'C:\Games\My Game'
.\gradlew.bat preflightJvnGameBuild "-PjvnGameProject=$game" -PjvnPackageMode=bundled -PjvnGameTarget=current
.\gradlew.bat assembleJvnGameRelease "-PjvnGameProject=$game" -PjvnPackageMode=bundled -PjvnGameTarget=current
.\gradlew.bat smokeTestJvnGameRelease "-PjvnGameProject=$game" -PjvnPackageMode=bundled -PjvnGameTarget=current
```

| Step | Expected result under the default build directory |
| --- | --- |
| Preflight | Review the targets and planned files in `build/reports/jvn-game-build/build-plan.md`. |
| Assemble | Find the package and checksum in `build/distributions/games/`. Review `build/reports/jvn-game-release/release-manifest.md`. Both reports also have JSON versions. |
| Smoke test | JVN reads the existing checksum and verifies the package contents. A successful check still needs a playtest on the target machine. |

Use the same project, mode, target, variant, profile and output directory for each command. `-PjvnBuildOutputDir=/path/to/output` overrides the package directory. Keep project-specific build reports private. For automated updates, store uploads and release profiles, see the [build system reference](build-system.md).

## Asset Bundling

JVN copies game files from the project folder. Keep private keys, passwords and unreleased content outside that folder. The default filters skip common editor state, Puppeteer drafts, backups, save directories, release configuration and generated files. Inspect the actual packaged files for anything specific to your project.

Add a `.jvnignore` file beside `jvn.project` with one exclusion pattern per line. For example, if your game only uses the exported images, you can omit the source art.

```text
source-art/**
**/*.psd
```

For a demo, set `variant.demo.exclude.1=assets/bonus/**` in `config/release/jvn-release.properties` and pass `-PjvnPackageVariant=demo` throughout the build. Check that no playable route needs the omitted files.

## Platform Targets

| Mode | What players receive | Where to build |
| --- | --- | --- |
| `bundled` | A desktop ZIP with Java and platform-specific JavaFX libraries | One host can build all supported desktop targets. |
| `portable` | A smaller ZIP for machines with Java 21 or later. Games with inline Java require a full JDK including `jdk.compiler`. | One host can build all supported desktop targets. |
| `native` | A native app image or installer with its own runtime | Use the matching operating system and architecture. |

For either ZIP mode, set `-PjvnGameTarget` to `current`, `all`, `windows-x64`, `linux-x64`, `macos-x64` or `macos-aarch64`. A desktop bundle built on Linux for Windows still needs a Windows playtest.

For a native app image use `-PjvnPackageMode=native -PjvnGameTarget=current -PjvnNativePackageType=app-image`. Add `-PjvnSmokeLaunch=true` to the native smoke test for a headless launcher check. For installers, see the [native build matrix](https://github.com/S1mplector/Java-Vector-Nexus/blob/stable/.github/workflows/native-builds.yml).

## Distribution Checklist

### Before Distribution

1. Test the exact files you plan to upload. In an empty folder put the package and its original `.sha256` file together. Keep both filenames unchanged.
2. Verify the transferred copy using the commands below. A matching checksum checks for changes since the build. Obtain the expected digest from a trusted source.
3. On a clean target machine without the editor or project checkout, extract the entire ZIP into a fresh directory or install the package.
4. For a ZIP, run the extracted launcher in `bin/` with `--jvn-verify-package`. A zero exit code means the [headless check](build-system.md#headless-game-launch-verification) passed. Launch again without the flag.
5. Play through the opening scene and at least one choice. Check text, images, music, language selection and settings. Save, quit, relaunch and [load that save](../../runtime/systems/save-system.md).
6. For an update, load a save from the previous release with the same game ID. Check that it continues [at the right line](../../runtime/systems/save-system.md#saves-after-a-script-change). Saves from before schema 13 resume at their old node index. Check a save made just before a choice or reward to catch changed routes or duplicate rewards. For installers, also check uninstall behavior.
7. Review licenses and credits. Upload the tested package and checksum together. Download the published copy and verify it once more.

### Package Contents

Run the appropriate check in the folder containing one exported pair.

| Platform | Command | Expected result |
| --- | --- | --- |
| Linux | `sha256sum -c *.sha256` | The package reports `OK`. |
| macOS | `shasum -a 256 -c *.sha256` | The package reports `OK`. |
| Windows PowerShell | `Get-FileHash -Algorithm SHA256 -LiteralPath '.\\MyGame.zip'` | Replace the example filename. Compare all 64 hexadecimal digits with the first field in the companion file, ignoring case. |

If a checksum is missing or differs, stop distribution. Check that the correct version and matching files were transferred. If the build output itself fails verification, rebuild from trusted sources with `assembleJvnGameRelease` and repeat the checks. Generating a new checksum for the suspect file would hide the discrepancy.

The standalone smoke test, release manifest, update bundle, store bundle and publish hook require matching checksums. Only run a configured publish command when you are ready to send the files to its destination.

## Save Data Location

Save files are stored at `~/.jvn/games/<game-id>/saves/` by default. This is outside the distribution directory, so saves persist across updates.

Settings are at `~/.jvn/games/<game-id>/settings.properties`, and cross-save
persistent variables are at `~/.jvn/games/<game-id>/persistent.json`.

`<game-id>` comes from the `id` field in `jvn.project`. Older manifests derive
it from `author` and `name`. Treat a released ID as permanent so updates keep
using the same data. These paths are user-specific and don't need to be
included in the distribution. Advanced launchers may set
`-Djvn.storage.root=/custom/path` to replace the resolved per-game root.

---

## Performance Considerations for Distribution

- **Compress audio:** Use OGG/MP3 instead of WAV for smaller download size
- **Optimize images:** Use `pngquant` or `optipng` for PNG assets
- **Remove unused assets:** Don't include demo assets in production builds
- **Remove dev files:** Don't include `.git/`, editor configs, or build artifacts

---

## Troubleshooting Distribution Issues

**"JavaFX runtime components are missing"**

Use the supplied launcher with the entire extracted folder. The ZIP places
JavaFX in `lib/javafx/` and the launcher supplies the module path. Check that
the package matches the target OS and CPU. For a portable build, also check
the installed Java version.

**Assets missing only in a packaged game**

Check the exact spelling and case of the path under `game/`. Review
[`.jvnignore` and variant filters](build-system.md#controlling-shipped-files).
Try the same build outside the checkout to catch dependencies on source files.

**Audio does not play**

Check the asset path and volume, then compare the [audio backends](../../runtime/systems/audio-system.md#backend-selection).
A file that plays through Simp3 can require a different codec on JavaFX.

**Save permission errors:**
`~/.jvn/games/<game-id>/` must be writable. On some locked-down systems, the storage root may need configuration.

---

## Related Docs

- [Runtime Guide](../../runtime/core/runtime.md)
- [Build System](build-system.md)
- [Asset Management](../../runtime/systems/asset-management.md)
- [Project Structure Conventions](../onboarding/project-structure.md)
- [Performance](../../architecture/quality/performance.md)
- [Getting Started](../../guides/getting-started.md)

## Publish the Engine Hub desktop apps

This section is for maintainers releasing JVN itself. To preview the intended tag locally, run `./jvnw ship 0.13.0 --dry-run` from the release commit. On Windows use `jvnw.bat ship 0.13.0 --dry-run`. Substitute the intended version. The command uses Python 3 and your existing Git push credentials for `origin`.

Removing `--dry-run` pushes the tag, for example `engine-v0.13.0`. Each native runner builds a Hub containing JDK 21 and the tagged Editor workspace. Windows installs the finished EXE into a temporary directory, runs the installed launcher, and uninstalls it. macOS verifies and mounts the finished DMG, copies its app, unmounts the image, and runs the copy. The Linux build checks the portable launcher and uses clean Ubuntu 22.04 and 24.04 environments to install, launch, and remove the `.deb`. These checks extract the Editor workspace and verify its launch script.

After all three runners pass, the workflow validates every SHA-256 file and uploads the downloads to a draft GitHub Release. Publishing a 0.x tag marks that release as a **prerelease**. A push to a branch named `release/engine-vX.Y.Z` can also publish a release. Set `jvnVersion` to the same number and push the version change to that branch. Once the installers pass, the workflow tags the exact tested commit. It refuses to move an existing tag to a different commit. Ordinary feature branches and manual runs on those branches produce test artifacts.

| Platform | Primary download | Portable download |
| --- | --- | --- |
| Windows x64 | Per-user `.exe` installer with Start menu shortcut and uninstaller | `.zip` |
| macOS Apple Silicon | `.dmg` containing the Hub and an Applications shortcut | `.tar.gz` |
| Ubuntu and Linux Mint x64 | `.deb` with an applications-menu shortcut | `.tar.gz` containing `bin/JVN Engine Hub` |

To add a `.deb` to an already published version, push the packaging tools to a branch named `release/linux-deb-engine-vX.Y.Z`. The workflow checks out that version's published tag and builds only the Debian package and its checksum.

Unsigned preview builds use ad-hoc signing on macOS. See [Desktop release checks](desktop-checks.md) for signing, offline startup, recovery and compatibility checks. For local packaging, use Python 3.11+, JDK 21, and Inno Setup 6 on Windows. Rerun a failed packaging job in Actions to finish the same tagged release.
