# Build System

JVN's game packaging has three output layers:

- **Portable zip**: cross-target zip with runtime jars and JavaFX jars. Players still need Java 21 installed.
- **Desktop bundle**: self-contained zip with a prebuilt target runtime plus target-specific JavaFX natives. Players do not need Java installed.
- **Native package**: app image or installer built by `jpackage`. Locally this is current-host only. Players do not need Java installed.

Portable packaging supports `type=vn` and `type=jes` game manifests. It rejects `type=gradle` manifests and the engine workspace itself because those describe development run commands, not a distributable game.

Need the shipping-oriented overview first? Start at [JVN Build And Release Docs](README.md).

The [Build workspace](../../editor/core/build-workspace.md) exposes these tasks in the editor.

## Choosing A Format

| Format | Use It When | Player Needs Java? | Cross-Target From One Machine? |
|---|---|---:|---:|
| **Portable zip** | You want the lightest packaging path and Java 21 on the player machine is acceptable | Yes | Yes |
| **Desktop bundle** | You want a normal shippable desktop artifact without asking players to install Java | No | Yes |
| **Native package** | You need installer/app-bundle polish, host integration, signing, or store-ready packaging | No | Not locally |

## Editor Popup

Open a game project in the editor, then use one of:

```text
Build -> Build & Publish...
File -> Project -> Build & Publish...
Run -> Build & Publish...
Project Explorer -> Build
```

Use the left sidebar to switch between **Package**, **Checks**, **Release** and **Artifacts**. Select one of the three format buttons on the Package page. The selected build stays visible beside the form, and the Ship button remains available on every page.

The editor reads `jvn.project`. Check the release name and version, choose a target and format, then select a profile. Run **Scan Game Content** to find missing assets, broken links and invalid references. Open a finding directly or copy it for review.

Choose **Ship Portable**, **Ship Desktop** or **Ship Native** to build the selection and write release manifests in one step. Run **Verify Packaged Build** before sharing. Under **Artifacts**, select a package and choose **Export verified package…** to copy that file with its checksum.

If a game does not have release configuration yet, **Create Release Config** writes a safe cross-platform starter profile at `config/release/jvn-release.properties`, selects it, and reveals it for authoring. Existing configurations remain untouched.

Before enabling build actions, the popup validates:

- the selected project is not the JVN engine workspace
- `jvn.project` is readable and uses `type=vn` or `type=jes`
- VN `entryVns` or JES `entry` resolves to an existing script
- the selected target is supported
- the output folder is writable

Warnings are shown for easy-to-miss cases such as a project folder with leading/trailing whitespace, a script-only package without an `assets/` folder, or missing release-profile config for native packaging.

The popup is described from the editor side in [Editor Guide](../../editor/core/editor.md#game-build-publish).

## CLI Commands

All CLI builds require `-PjvnGameProject=<dir>`. The path is used exactly as provided, so quote paths with spaces or intentional trailing whitespace.

For engine development, the root build now exposes a few short feedback-loop commands:

| Command | Purpose |
|---------|---------|
| `./jvnw compile` / `./gradlew compileAll` | Compile every module without running tests |
| `./jvnw quick` / `./gradlew quickCheck` | Compile every module and run the fast core/runtime verification slice |
| `./jvnw build-info` / `./gradlew printJvnBuildEnvironment` | Print active Java, Gradle, JavaFX, build-dir, and module configuration |
| `./gradlew buildSystemHelp` | Print the recommended build commands from Gradle |

Use `./jvnw quick` while iterating and `./jvnw ci` before sharing a larger change.

| Command | Output |
|---------|--------|
| `./jvnw dist -PjvnGameProject=<dir>` | Game archive for the current host OS/arch |
| `./jvnw dist-all -PjvnGameProject=<dir>` | Game archives for every supported target |
| `./jvnw dist-runtime -PjvnGameProject=<dir>` | Self-contained desktop bundle for the current target |
| `./jvnw dist-runtime-all -PjvnGameProject=<dir>` | Self-contained desktop bundles for every supported target |
| `./jvnw dist-preflight -PjvnGameProject=<dir>` | Validate the selected package plan and write JSON/Markdown build reports |
| `./jvnw runtime-cache` | Print cached prebuilt desktop runtimes |
| `./jvnw runtime-cache-clear` | Clear cached prebuilt desktop runtimes |
| `./jvnw native -PjvnGameProject=<dir>` | Current-host native package using the host default type |
| `./jvnw release-native -PjvnGameProject=<dir>` | Current-host native package plus release-profile hooks |
| `./gradlew assembleJvnGameRelease -PjvnGameProject=<dir>` | Build the selected package plan and write release manifests |
| `./gradlew smokeTestJvnGameRelease -PjvnGameProject=<dir>` | Check built packages and their existing checksums |
| `./gradlew assembleJvnGameStoreBundle -PjvnGameProject=<dir>` | Prepare a clean upload folder for the configured store |
| `./gradlew writeJvnGameUpdateBundle -PjvnGameProject=<dir>` | Generate a signed catalog when updates are enabled |
| `./gradlew writeJvnGameReleaseManifest -PjvnGameProject=<dir>` | Write release manifests for already-built selected artifacts |
| `./gradlew assembleJvnGamePortableCurrent -PjvnGameProject=<dir>` | Same as `./jvnw dist` |
| `./gradlew assembleJvnGamePortable -PjvnGameProject=<dir>` | Same as `./jvnw dist-all` |
| `./gradlew assembleJvnGameBundledRuntimeCurrent -PjvnGameProject=<dir>` | Self-contained desktop bundle for the current target |
| `./gradlew assembleJvnGameBundledRuntime -PjvnGameProject=<dir>` | Self-contained desktop bundles for every supported target |
| `./gradlew packageJvnGameNativeCurrent -PjvnGameProject=<dir>` | Current-host native package |
| `./gradlew releaseJvnGameNativeCurrent -PjvnGameProject=<dir>` | Native package + signing/notarization/publish hooks |
| `./gradlew validateJvnGameProject -PjvnGameProject=<dir>` | Validate and print selected game metadata |
| `./gradlew validateJvnGameDependencies -PjvnGameProject=<dir>` | Scan missing assets/audio/fonts/scripts, unused media, bad stage presets, menu links, timeline references, and packaging blockers |
| `./gradlew printJvnGamePortableTargets` | List supported platform targets |
| `./gradlew printJvnBundledRuntimeCache` | Print cached prebuilt desktop runtimes |
| `./gradlew clearJvnBundledRuntimeCache` | Clear cached prebuilt desktop runtimes |
| `./gradlew printJvnGameNativePackageTypes` | List supported native package types for this host |
| `./gradlew printJvnGameReleaseProfiles` | List available release profiles from the selected game project |

Optional properties:

| Property | Purpose |
|----------|---------|
| `-PjvnGameName=<name>` | Override the archive/launcher display name |
| `-PjvnGameVersion=<version>` | Override release version used in archive names |
| `-PjvnNativeVersion=<version>` | Override version used for native packages when installer rules require numeric versions |
| `-PjvnNativePackageType=<type>` | Override current-host native package type (`app-image`, `dmg`, `pkg`, `exe`, `msi`, `deb`, `rpm`) |
| `-PjvnBundledRuntimeImageType=<jre|jdk>` | Prefer a specific prebuilt runtime image type for desktop bundles |
| `-PjvnBundledRuntimeVendor=<vendor>` | Override the Adoptium vendor segment used for desktop-bundle runtime downloads (default: `eclipse`) |
| `-PjvnRefreshBundledRuntime=true` | Force a fresh download of the prebuilt runtime archive instead of reusing the local cache |
| `-PjvnReleaseProfile=<name>` | Select release profile from `jvn-release.properties` |
| `-PjvnDependencyProject=<dir>` | Override the project scanned by `validateJvnGameDependencies`; defaults to `jvnGameProject`, `jvnProject`, then the workspace root |
| `-PjvnShowInfo=true` | Include informational dependency-scan findings such as unused media assets |
| `-PjvnFailOnWarning=true` | Make `validateJvnGameDependencies` fail when warnings are present |
| `-PjvnBuildDir=<dir>` | Override the workspace build root; relative paths resolve from the JVN workspace root |
| `-PjvnBuildOutputDir=<dir>` | Override only the packaged game artifact output folder; reports and generated intermediates stay under `jvnBuildDir` |
| `-PjvnAllowEngineWorkspacePackage=true` | Advanced escape hatch for intentionally packaging the engine workspace |

Archives are written to:

```text
<jvnBuildDir>/distributions/games/   (default: build/distributions/games/)
```

If `-PjvnBuildOutputDir=<dir>` is set, packaged game artifacts and their `.sha256` sidecars are written there instead.

Each completed game artifact also receives a sibling `.sha256` file. The checksum sidecar is written after the package has been opened and checked for required launch content, so a missing checksum is a useful sign that the build did not finish its packaging verification step.

Keep each package and checksum together. The smoke test, standalone manifest, store bundle, update bundle and configured publish hooks check the original SHA-256 and exact file name. A mismatch stops the operation and preserves the checksum. Rebuild from trusted sources with `assembleJvnGameRelease` if either file changed. A checksum can detect a damaged download. To authenticate updates, use signed update catalogs.

### Controlling Shipped Files

Add a `.jvnignore` file at the game project root to exclude authoring-only content from every desktop package. Use one Gradle/Ant-style path pattern per line; blank lines and lines beginning with `#` are ignored.

```text
# Source art and local production notes
source-art/**
notes/**
**/*.kra
**/*.psd
```

Portable ZIPs, bundled runtimes and native installers share the same filters. JVN excludes version-control metadata, IDE state, build outputs, saves, logs, backups, Puppeteer drafts, local release profiles and `.jvnignore` itself. It skips common credential files, including `.env`, `.pem`, `.key`, `.p12`, `.pfx` and keystores, plus configured signing key paths. Check for legitimate assets with these extensions before shipping. Keep private material outside your game project and review the finished package for any other files you need to exclude.

`dist-preflight` writes both machine-readable and human-readable reports:

```text
<jvnBuildDir>/reports/jvn-game-build/build-plan.json
<jvnBuildDir>/reports/jvn-game-build/build-plan.md
```

`assembleJvnGameRelease` writes the final shipping manifest pair:

```text
<jvnBuildDir>/reports/jvn-game-release/release-manifest.json
<jvnBuildDir>/reports/jvn-game-release/release-manifest.md
```

Keep these reports local because they include paths on your machine. To share a single build, use **Artifacts → Export verified package…** and choose an empty directory outside the build output. For store uploads, run `assembleJvnGameStoreBundle` with the same version, mode, target, profile and variant. The store copy of the manifest uses relative paths.

Store and update tasks replace the generated folder for that selection, including files added by hand. Keep store artwork and other material elsewhere. If an interruption leaves the output missing, check its parent directory for `.jvn-bundle-*/previous` before rebuilding.

## Asset And Dependency Validation

Run the deep project scan before packaging a release candidate:

```bash
./gradlew validateJvnGameDependencies -PjvnGameProject=/path/to/game -PjvnShowInfo=true
```

The scan reports:

- missing images, audio, fonts, scripts, stage presets, and config references
- broken menu links and `RUN_SCRIPT` targets
- bad VNS stage preset usage such as `[stage id]` without a matching declaration/export
- bad Puppeteer/JES timeline calls such as `[call jes_timeline name]` without `scripts/timelines/name.jes`
- parse errors in VNS scripts and JES timeline files
- packaging blockers such as missing `jvn.project`, unsupported game type, or missing entry script
- unused conventional media under `assets/`, `images/`, `audio/`, `fonts/`, `ui/`, `video/`, and `game/`

Errors fail the task. Warnings are printed but do not fail unless `-PjvnFailOnWarning=true` is set. Informational cleanup findings, including unused media, are printed when `-PjvnShowInfo=true` is set.

## Portable Targets

| Target | JavaFX classifier | Per-target Gradle task |
|--------|-------------------|------------------------|
| `windows-x64` | `win` | `assembleJvnGamePortableWindowsX64` |
| `linux-x64` | `linux` | `assembleJvnGamePortableLinuxX64` |
| `macos-x64` | `mac` | `assembleJvnGamePortableMacosX64` |
| `macos-aarch64` | `mac-aarch64` | `assembleJvnGamePortableMacosAarch64` |

Linux aarch64 is not part of the current supported target set. Add the target definition and release validation before publishing Linux aarch64 bundles.

## Desktop Bundles

Desktop bundles are the Ren'Py-like packaging path:

- buildable for every supported desktop target from one machine
- no Java install required on the player machine
- game files stay visible as a normal packaged folder
- launch scripts stay platform-native for the selected target

Internally a desktop bundle stages:

- the JVN runtime jars
- the game project files
- target-specific JavaFX native jars
- a downloaded prebuilt Eclipse Temurin runtime for the selected target

The downloaded runtime archive is SHA-256 verified against the metadata returned by the Adoptium API before JVN reuses it. Each build extracts the verified archive directly into the package staging directory. Automatic selection tries a JDK when the JRE lacks modules required by the game or JavaFX. Games with inline Java require a JDK.

That means JVN no longer depends on local `jlink` for cross-target self-contained desktop builds.

Downloaded runtime archives and their selection metadata live under `<jvnBuildDir>/downloads/jvnRuntime/` and `<jvnBuildDir>/vendor-runtimes/` (default: `build/...`). Use `./jvnw runtime-cache` to inspect them and `./jvnw runtime-cache-clear` to wipe them.

## Local Native Packaging

Local `jpackage` runs are still **host-bound**:

- build mac packages on macOS
- build Windows packages on Windows
- build Linux packages on Linux

Supported native package types by host:

- macOS: `app-image`, `dmg`, `pkg`
- Windows: `app-image`, `exe`, `msi`
- Linux: `app-image`, `deb`, `rpm`

## Cross-Host Native Builds

True cross-host native packaging is handled through the reusable CI matrix workflow at [native-builds.yml](../../../.github/workflows/native-builds.yml).

Treat GitHub here as the current execution backend, not as a packaging requirement. The real requirement is matching host builders for the native targets.

That workflow fans out to matching GitHub-hosted runners for:

- `linux-x64` on `ubuntu-24.04`
- `windows-x64` on `windows-2022`
- `macos-x64` on `macos-15-intel`
- `macos-aarch64` on `macos-15`

It checks out the engine, checks out the selected game repository, validates the chosen `jvn.project`, then builds:

- portable ZIPs when `build_portable: true` is selected
- self-contained desktop bundles when requested
- native `app-image` bundles
- native installer packages for the target host (`deb`/`rpm`, `exe`/`msi`, `dmg`/`pkg`)

Example caller workflow inside a game repository:

```yaml
name: Release Native Builds

on:
  workflow_dispatch:
  push:
    tags:
      - "v*"

jobs:
  native:
    uses: S1mplector/Java-Vector-Nexus/.github/workflows/native-builds.yml@stable
    with:
      game_project_path: .
      build_portable: true
      release_profile: release
      run_release_profile_hooks: true
```

This workflow needs no acceptance receipt. Remove the old receipt secret mapping when updating your workflow. The reusable workflow builds the engine revision specified by its `uses` reference.

For monorepos, set `game_project_path` to the game folder. For manual dispatches in the engine repository, set `game_repository` to the external game repo you want to package. Use `game_version` when you need to override the version coming from `jvn.project`.

## Archive Layout

Each archive expands into a self-contained game folder:

```text
<game>-<version>-<target>/
|-- bin/
|   `-- <game-launcher>
|-- game/
|   |-- jvn.project
|   |-- scripts/
|   |-- assets/
|   `-- config/
|-- lib/
|   |-- *.jar
|   `-- javafx/
|       `-- javafx native jars for the target
|-- BUILD-METADATA.txt
`-- README.txt
```

Windows archives use `.bat` launchers. Linux and macOS archives use executable shell scripts.

The launchers keep JavaFX jars on the module path and the rest of JVN on the classpath. They fail early with a clear message when Java is missing, Java is older than 21, or the bundled `game/jvn.project` file is missing.

Runtime configuration such as `entryVns`, `width`, `height`, `runtime.ui`, `runtime.audio`, and `runtime.locale` is read from the bundled `game/jvn.project`. VN builds also pass the resolved entry script to `--script`; JES builds pass the configured `entry` file to `--jes`.

## Desktop Bundle Layout

Desktop bundles expand into this shape:

```text
<game>-<version>-<target>-runtime/
|-- bin/
|-- game/
|-- lib/
|-- runtime/
|-- BUILD-METADATA.txt
`-- README.txt
```

The `runtime/` directory contains the downloaded prebuilt runtime archive contents for the selected target. The launcher points directly at that runtime, keeps JavaFX jars on the module path, and launches the bundled game with the same `--assets`, `--script`, or `--jes` wiring used by the portable packages.

## Native Packages

Native packaging uses `jpackage` with:

- input jars from the JVN runtime modules
- the bundled `game/` directory in macOS app content or beside the launcher JARs on Windows and Linux
- a prebuilt runtime image from `createJvnGameRuntimeImageCurrent`
- `com.jvn.runtime.GamePackageLauncher` as the package entrypoint

Current-host native app versions must satisfy installer rules, so JVN derives a numeric native version automatically when the game version is a development label such as `0.1.2-SNAPSHOT`. Override it with `-PjvnNativeVersion=...` when needed.

## Release Profiles

Release profiles live in one of these locations inside the game project:

```text
config/release/jvn-release.properties
config/release/release.properties
release/jvn-release.properties
jvn-release.properties
```

Example:

```properties
defaultProfile=release

profile.release.vendor=Studio Name
profile.release.description=Was I Write?
profile.release.aboutUrl=https://example.com/was-i-write
profile.release.icon=packaging/icon.icns
profile.release.mac.packageIdentifier=com.example.wasiwrite
profile.release.mac.sign=true
profile.release.mac.signingIdentity=Developer ID Application: Studio Name
profile.release.mac.notarize=true
profile.release.mac.notarytoolProfile=AC_PASSWORD
profile.release.publish.command.1=butler push "{artifact}" user/game:mac
```

Supported first-pass profile categories:

- package metadata: `vendor`, `description`, `aboutUrl`, `copyright`, `licenseFile`, `icon`
- runtime tuning: `runtime.modules`
- mac packaging: `mac.packageIdentifier`, `mac.packageName`, `mac.sign`, `mac.signingIdentity`, `mac.keychain`, `mac.notarize`, `mac.notarytoolProfile`, `mac.entitlements`, `mac.appStore`
- Windows packaging/signing: `win.dirChooser`, `win.menu`, `win.shortcut`, `win.perUserInstall`, `win.console`, `win.sign`, `win.signtool`, `win.certificateFile`, `win.certificatePasswordEnv`, `win.subjectName`, `win.timestampUrl`
- Linux packaging: `linux.shortcut`, `linux.packageName`, `linux.appCategory`, `linux.debMaintainer`, `linux.rpmLicenseType`
- publish hooks: `publish.command.<n>`

## Store bundles for Steam and itch.io

Build the game first. Keep the same version, profile, variant, target and package type selected when opening **Release → Advanced release workflows → Build Store Bundle**. This prepares local files for review. Upload them with the store's own tools.

Set one preset in the active release profile. The example uses a profile named `release`. Replace the sample IDs with your own.

```properties
profile.release.store.preset=steam
profile.release.store.steam.appId=123456
profile.release.store.steam.depotId=123457
```

Steam requires an app ID and JVN writes it to `steam_appid.txt`. For itch.io use `store.preset=itch` with the same profile prefix and set `profile.release.store.itch.project=account/game`. Use `generic` for a folder without store-specific settings.

Review the package names, targets, sizes and hashes in `store-manifest.json` under `<jvnBuildDir>/distributions/stores/<preset>/`. If you need several targets together, select them in one build. A later run for the same game version and variant replaces that folder.

## Signed update catalogs

To sign a catalog for a game you already built, add these properties to the active profile. Substitute the download location and paths to your existing signing keys. The example uses the default Ed25519 algorithm with a PKCS#8 private key and an X.509 public key.

```properties
profile.release.update.enabled=true
profile.release.update.baseUrl=https://downloads.example.com/my-game/1.0.0
profile.release.update.privateKey=/path/outside/game/update-private.pem
profile.release.update.publicKey=/path/outside/game/update-public.pem
```

Choose **Build Signed Update** or run `writeJvnGameUpdateBundle` with the same package selection. When updates are enabled, **Ship Desktop**, **Ship Portable** and **Ship Native** also generate the catalog. JVN checks that the configured public key verifies the signature before replacing the previous bundle.

Inspect `<jvnBuildDir>/distributions/updates/<game>/` for the version folder. Check the URLs in `updates.json` against the intended download location. Keep the catalog bytes unchanged alongside `updates.sig`, the packages and their checksums. Update clients need a separately trusted public key to authenticate that catalog. The optional exported public key alone cannot establish trust.

## Release Workflow

1. Open the game in the editor and run it once from the editor.
2. Open `Build & Publish...`.
3. Set `version=1.0.0` (or your planned game version) in `jvn.project`. The editor starts at `0.1.0` for unversioned games and command-line builds can fall back to the engine version. Use `-PjvnGameVersion` to override it for a specific build.
4. Build the current target for smoke testing.
5. Build desktop bundles locally for the targets you want to ship.
6. Smoke-test at least the current host locally, then use matching machines or CI for native installers when you need them.
7. Run the release profile when signing, notarization, or publish commands are configured.
8. Select the intended package in **Artifacts**, choose **Export verified package…**, and upload the exported pair or the matching CI files.

CLI equivalent:

```bash
./jvnw dist-runtime \
  -PjvnGameProject=/absolute/path/to/my-game \
  -PjvnGameVersion=1.0.0
```

## Remaining Gaps

What is still not solved:

- local `jpackage` remains host-bound; cross-host native packaging depends on CI or self-hosted matching runners
- Linux aarch64 remains unsupported
- platform-store specific publishing still needs profile command templates and external tooling
- mac signing/notarization and Windows signing require real local credentials/tools; JVN now provides hooks, not credentials


## Final release validation

Developer tools, exports and CI run without an acceptance receipt.
Review MPL 2.0 in **Help → License & Terms** or run
`./gradlew :licensing:run --args=show`.

The Settings credit is optional. Set `feature.settingsCredit=false` in
`jvn.project` to hide it. See [distributing a game](licensing.md) for
source requirements and custom wordmarks.

Packaging adds `JVN-EXPORT-CONTRACT.properties` with the policy, engine version,
logo/license/notice hashes, and expected runtime jar hashes. Final verification
opens the actual archive or extracted native payload and checks those values and
required runtime classes. It rejects stale/missing/modified jars, damaged bundled fallback logos,
missing notices, ambiguous paths, and unsafe or case-colliding ZIP entries.
Verification precedes checksums, release manifests, update/store bundles, and
publish hooks. Cached archive tasks cannot bypass the check.

Native verification requires platform extraction tools: `hdiutil` for DMG,
`pkgutil` for PKG, `msiexec` for MSI, PowerShell plus `msiexec` for the JDK 21 EXE wrapper,
`dpkg-deb` for DEB, and `bsdtar` for RPM. Missing tools or uninspectable payloads
fail validation. Use `app-image` ZIPs when installer extraction tools are unavailable.
These platform paths require testing on their respective hosts.

Package verification checks the engine files and notices regardless of the
credit preference. Check that recipients can obtain the matching engine source.

## Developer shortcuts in packaged games

While you work on a game, its window reloads changed files, **Shift+R** reloads everything and **F10** opens a 2D demo.
Packaged games turn this off. Their launchers set the system property `jvn.packaged=true`. If you start
`com.jvn.runtime.JvnApp` from a launcher of your own, add `-Djvn.packaged=true` before the class name. The performance
display on **F3** stays available for problem reports.

## Headless game launch verification

Run the packaged launcher with `--jvn-verify-package` to scan the game files it resolves and return an exit code. This opens no game window. Errors such as an invalid opening script or a missing asset fail the check. Warnings appear in the report.

On a supported host with Python 3.11+, JDK 21 and its native packaging tools, run `python3 scripts/test-game-packages.py` from the engine checkout. It builds a fixture in a temporary directory, checks each release manifest and SHA-256 against the artifact, then invokes the extracted player launcher. The suite also checks project exclusions, a modified ZIP, stale upload files, signature verification and recovery from a failed bundle replacement. Contributor CI runs it on all four desktop targets. Use `-PjvnSmokeLaunch=true` to start the extracted native launcher during an individual game build. Signing and publishing use the game's release profile.

On Windows, a release profile with `win.sign=true` signs the game launcher before it is archived or embedded in an installer. MSI and EXE installers also receive their own signature. The release checks both signatures before publishing. Timestamping is enabled by default. An offline test profile can use `win.timestamp=false` with a disposable certificate. The Windows CI runner exercises this path with a temporary test identity.
