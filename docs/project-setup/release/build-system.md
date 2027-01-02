# Build System

Reference for packaging a game: every command, property, output file and release profile key. To release a game step by
step, follow [Deployment & Packaging](deployment.md). The [Build workspace](../../editor/core/build-workspace.md) in the editor
runs the same tasks.

Run the commands in the engine folder, with JDK 21. On Windows, use `.\jvnw.bat` and `.\gradlew.bat`.

Packaging works for projects with `type=vn` and `type=jes`. It refuses `type=gradle` and the engine workspace itself.

## Choosing A Format

| Format | What it is | Players need Java? | Where you can build it |
|---|---|---|---|
| **Portable zip** | The game with JVN and JavaFX. The smallest package. | Java 21 or later; a full JDK if the game has inline Java | Any computer, for every target |
| **Desktop bundle** | The same, with Java included. The usual choice. | No | Any computer, for every target |
| **Native package** | An app image or installer made with `jpackage`, which can be signed | No | Only a computer with the target system and processor |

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

Game commands need `-PjvnGameProject=<dir>`, the folder with `jvn.project`. Put the whole argument in quotes if the path
contains spaces.

| Command | Output |
|---------|--------|
| `./jvnw dist -PjvnGameProject=<dir>` | Portable ZIP for this computer's platform |
| `./jvnw dist-all -PjvnGameProject=<dir>` | Portable ZIPs for every supported target |
| `./jvnw dist-runtime -PjvnGameProject=<dir>` | Self-contained desktop bundle for the current target |
| `./jvnw dist-runtime-all -PjvnGameProject=<dir>` | Self-contained desktop bundles for every supported target |
| `./jvnw dist-preflight -PjvnGameProject=<dir>` | Validate the selected package plan and write JSON/Markdown build reports |
| `./jvnw dist-clean` | Delete the packages in the default output folder |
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
| `./gradlew releaseJvnGameNativeCurrent -PjvnGameProject=<dir>` | Same as `./jvnw release-native` |
| `./gradlew releaseJvnGamePortableCurrent -PjvnGameProject=<dir>` | Portable ZIP for this platform, then the publish commands |
| `./gradlew releaseJvnGameBundledRuntimeCurrent -PjvnGameProject=<dir>` | Desktop bundle for this platform, then the publish commands |
| `./gradlew validateJvnGameProject -PjvnGameProject=<dir>` | Validate and print selected game metadata |
| `./gradlew validateJvnGameDependencies -PjvnGameProject=<dir>` | Scan missing assets/audio/fonts/scripts, unused media, bad stage presets, menu links, timeline references, and packaging blockers |
| `./gradlew printJvnGamePortableTargets` | List supported platform targets |
| `./gradlew printJvnBundledRuntimeCache` | Print cached prebuilt desktop runtimes |
| `./gradlew clearJvnBundledRuntimeCache` | Clear cached prebuilt desktop runtimes |
| `./gradlew printJvnGameNativePackageTypes` | List supported native package types for this host |
| `./gradlew printJvnGameReleaseProfiles` | List available release profiles from the selected game project |

### What each kind of task does

| Step | `dist`, `dist-runtime`, `native` | `assembleJvnGameRelease`, **Ship …** in the editor | `release…` tasks, **Run Release Hooks** and **Sign & Release Package** in the editor |
| --- | :-: | :-: | :-: |
| Check `jvn.project` and the first script | Yes | Yes | Yes |
| [Scan for missing files](#asset-and-dependency-validation) | No | Yes | No |
| Verify the package and write its checksum | Yes | Yes | Yes |
| Write a release manifest | No | Yes | No |
| Sign for macOS (`mac.sign`) | Native only | Native only | Native only |
| Sign for Windows (`win.sign`), notarize for macOS | No | No | Native only |
| Run publish commands | No | No | Yes |

> [!IMPORTANT]
> `assembleJvnGameRelease` and **Ship Native** never sign Windows packages. Use `./jvnw release-native` or **Sign & Release Package**
> if your profile has `win.sign=true`.

### Properties

`assembleJvnGameRelease`, `preflightJvnGameBuild`, `smokeTestJvnGameRelease` and the manifest, store and update tasks work on a selection.
Pass the same selection to each of them:

| Property | Values | Default |
|----------|---------|---|
| `-PjvnPackageMode=<mode>` | `portable`, `bundled`, `native` | `portable` |
| `-PjvnGameTarget=<target>` | `current`, `all` or a [target](#portable-targets). Native packages only accept the current one. | `current` |
| `-PjvnNativePackageType=<type>` | See [Local Native Packaging](#local-native-packaging) | `dmg`, `exe` or `deb` |
| `-PjvnReleaseProfile=<name>` | A [release profile](#release-profiles) | `defaultProfile`, or else `default` |
| `-PjvnPackageVariant=<name>` | A [variant](#variants) | `defaultVariant`, or else `standard` |

Other properties:

| Property | Purpose |
|----------|---------|
| `-PjvnGameName=<name>` | Override the archive/launcher display name |
| `-PjvnGameVersion=<version>` | Override the game version. Without it, `version`, `releaseVersion` or `build.version` in `jvn.project` is used, and otherwise the engine's version. |
| `-PjvnNativeVersion=<version>` | Override version used for native packages when installer rules require numeric versions |
| `-PjvnBundledRuntimeImageType=<jre\|jdk>` | Choose a runtime image for desktop bundles. Inline Java requires the automatic choice or `jdk`. |
| `-PjvnBundledRuntimeVendor=<vendor>` | Override the Adoptium vendor segment used for desktop-bundle runtime downloads (default: `eclipse`) |
| `-PjvnRefreshBundledRuntime=true` | Force a fresh download of the prebuilt runtime archive instead of reusing the local cache |
| `-PjvnSmokeLaunch=true` | Also start the launcher of a native package to check the game's files, without a window |
| `-PjvnZipCompression=<deflate\|store>` | `store` makes larger ZIPs faster |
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

If `-PjvnBuildOutputDir=<dir>` is set, packages and their `.sha256` files are written there instead. `dist-clean` doesn't delete files
from such a folder.

| Format | File name |
| --- | --- |
| Portable zip | `<name>-<version>-<target>.zip` |
| Desktop bundle | `<name>-<version>-<target>-runtime.zip` |
| Native package | `<name>-<native version>-<target>-<type>` with the ending of its type. An app image is a ZIP. |

A variant other than `standard` is added after the version.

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

Errors fail the task and therefore `assembleJvnGameRelease`. Warnings are printed but do not fail unless `-PjvnFailOnWarning=true` is set. Informational cleanup findings, including unused media, are printed when `-PjvnShowInfo=true` is set.

## Portable Targets

| Target | JavaFX classifier | Per-target Gradle task |
|--------|-------------------|------------------------|
| `windows-x64` | `win` | `assembleJvnGamePortableWindowsX64` |
| `linux-x64` | `linux` | `assembleJvnGamePortableLinuxX64` |
| `macos-x64` | `mac` | `assembleJvnGamePortableMacosX64` |
| `macos-aarch64` | `mac-aarch64` | `assembleJvnGamePortableMacosAarch64` |

Linux aarch64 is not part of the current supported target set. Add the target definition and release validation before publishing Linux aarch64 bundles.

## Desktop Bundles

A desktop bundle is a folder with the game and its own Java, so players don't have to install anything. One computer can
build bundles for all targets.

Internally a desktop bundle stages:

- the JVN runtime jars
- the game project files
- target-specific JavaFX native jars
- a downloaded prebuilt Eclipse Temurin runtime for the selected target

The downloaded runtime archive is SHA-256 verified against the metadata returned by the Adoptium API before JVN reuses it. Each build extracts the verified archive directly into the package staging directory. Automatic selection tries a JDK when the JRE lacks modules required by the game or JavaFX. Games with inline Java require a JDK.

The first bundle for a target needs a network connection. Later builds use the cached archive. With Gradle's `--offline`, only
the cache is used.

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

The default is `dmg`, `exe` or `deb`. Notarization skips app images.

## Cross-Host Native Builds

True cross-host native packaging is handled through the reusable CI matrix workflow at [native-builds.yml](../../../.github/workflows/native-builds.yml).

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

With `run_release_profile_hooks: true`, the `release…` tasks run, and your publish commands run once for every package. The workflow builds the engine revision specified by its `uses` reference.

For monorepos, set `game_project_path` to the game folder. For manual dispatches in the engine repository, set `game_repository` to the external game repo you want to package. Use `game_version` when you need to override the version coming from `jvn.project`.

## Archive Layout

A portable ZIP expands into this folder. It expects Java on the player’s machine.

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
|-- JVN-ATTRIBUTION.txt
|-- JVN-EXPORT-CONTRACT.properties
|-- JVN-LICENSE.md
`-- README.txt
```

Keep the three `JVN-` files. They hold the engine's license, its notices, and the hashes used to verify the package.

Windows archives use `.bat` launchers. Linux and macOS archives use executable shell scripts.

The launchers keep JavaFX jars on the module path and the rest of JVN on the classpath. They stop with a message if Java or `game/jvn.project` is missing. On Linux and macOS, they also refuse Java versions before 21. Players on Windows with an older Java see Java's own error, so a desktop bundle is safer for them.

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
|-- JVN-*                  (the same three files as above)
`-- README.txt
```

The `runtime/` directory contains the downloaded prebuilt runtime archive contents for the selected target. The launcher points directly at that runtime, keeps JavaFX jars on the module path, and launches the bundled game with the same `--assets`, `--script`, or `--jes` wiring used by the portable packages.

## Native Packages

Native packaging uses `jpackage` with:

- input jars from the JVN runtime modules
- the bundled `game/` directory in macOS app content or beside the launcher JARs on Windows and Linux
- a Java runtime made with `jlink` from your JDK (`createJvnGameRuntimeImageCurrent`)
- `com.jvn.runtime.GamePackageLauncher` as the package entrypoint

Installers only accept versions of three numbers, and the first may not be 0. JVN therefore derives a native version: `1.2-beta` becomes `1.2.0`, and `0.4.2` becomes `1.4.2`. Before version 1.0, pass `-PjvnNativeVersion=...` if you don't want that.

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

A key is looked up as `profile.<selected profile>.<key>`, then `profile.default.<key>`, then `<key>`. So put shared values into
`profile.default.`. For switches, `false`, `no`, `off`, `0` and an empty value mean no, and anything else means yes. Files are searched
relative to the folder of the release file and then to the project.

| For | Keys |
| --- | --- |
| Package information | `appName`, `vendor`, `description`, `aboutUrl`, `copyright`, `licenseFile`, `icon`, `installDir` |
| Java | `runtime.modules`, additional modules for the included runtime |
| macOS package | `mac.packageIdentifier`, `mac.packageName`, `mac.appCategory`, `mac.appStore` |
| macOS signing | `mac.sign`, `mac.signingIdentity`, or `mac.appImageSignIdentity` and `mac.installerSignIdentity`; `mac.signingKeyUserName`, `mac.packageSigningPrefix`, `mac.keychain`, `mac.entitlements` |
| macOS notarization | `mac.notarize`, `mac.notarytoolProfile`, `mac.staple` (on by default) |
| Windows installer | `win.dirChooser`, `win.menu`, `win.shortcut`, `win.perUserInstall`, `win.console` |
| Windows signing | `win.sign`, `win.certificateFile` with `win.certificatePasswordEnv`, or `win.subjectName`; `win.signtool`, `win.timestamp` (on by default), `win.timestampUrl` |
| Linux | `linux.shortcut`, `linux.packageName`, `linux.appCategory`, `linux.debMaintainer`, `linux.rpmLicenseType` |
| Left out of packages | `package.exclude.<n>`, and `package.windows.exclude.<n>`, `package.linux.exclude.<n>` or `package.macos.exclude.<n>` for one platform |
| Publishing | `publish.command.<n>` |
| Stores and updates | `store.…` and `update.…`, explained below |

`win.certificatePasswordEnv` is the name of an environment variable, not the password. Keep passwords and keys out of this file.

`icon` names a file of the right type for each system: `.icns`, `.ico` or `.png`. If the type differs, the file with the same name and the right
ending beside it is used. Without `icon`, JVN looks for `icon.icns`, `icon.ico` or `icon.png` in the project folder and in `assets/`.

The `package.exclude` keys are only read from the selected profile, not from `profile.default.`.

Publish commands run in the order of their numbers. They can contain `{artifact}`, `{artifactName}`, `{artifactDir}`, `{artifactType}`,
`{packageType}`, `{gameName}`, `{gameVersion}`, `{nativeVersion}`, `{target}` and `{releaseProfile}`. Any other name in braces fails the build.

### Variants

A variant is a second edition of the game with fewer files, such as a demo. List what it leaves out:

```properties
variant.demo.exclude.1=assets/bonus/**
variant.demo.exclude.2=scripts/story/chapter3.vns
variant.demo.windows.exclude.1=assets/mac-only/**
```

Build it with `-PjvnPackageVariant=demo`. `defaultVariant` in the release file chooses the variant that is built without this property.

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

[Deployment & Packaging](deployment.md) lists the steps. In short, for a desktop bundle:

```bash
./gradlew assembleJvnGameRelease \
  -PjvnGameProject=/absolute/path/to/my-game \
  -PjvnGameVersion=1.0.0 \
  -PjvnPackageMode=bundled
```

## Remaining Gaps

- Native packages for another platform need a computer of that platform or the GitHub workflow.
- Linux on ARM isn't supported.
- Uploading to a store needs your own publish command and the store's tools.
- Signing and notarization need your own certificates and accounts.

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
