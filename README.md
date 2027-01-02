# Java Vector Nexus (JVN)

<div align="left">
  <img src="docs/assets/images/jvn_logo.svg" width="460" alt="Java Vector Nexus logo">
  <br>
  <strong>Development version:</strong> v0.13.0<br>
  <strong>Latest packaged preview:</strong> <a href="https://github.com/S1mplector/Java-Vector-Nexus/releases/tag/engine-v0.11.0">v0.11.0</a>
</div>

JVN is a visual novel engine with an editor, written in Java 21 and JavaFX. Stories are written in **VNS**, a script
language for dialogue, choices and staging. Minigames and other interactive scenes are written in **JES**. The editor
previews both, animates characters with **Puppeteer**, lights scenes and packages finished games for Windows, macOS
and Linux.

```vns
@character hero "Aria"
@background park assets/backgrounds/park.png

@label start
[bg park]
hero: Shall we go?

> Yes -> walk
> Not yet -> wait

@label walk
hero: What a lovely day.
[end]

@label wait
hero: Tomorrow, then.
[end]
```

JVN is in heavy development. Script languages, file formats and APIs can still change between versions.
Read [what's new in 0.13.0](docs/project-setup/release/whats-new-0.13.0.md).

| You want to | Go to |
| --- | --- |
| install JVN and make a game | [Install the Engine Hub](#install-the-engine-hub), then [Getting Started](docs/guides/getting-started.md) |
| build JVN from source | [Build from source](#build-from-source) |
| write scripts in VS Code | [JVN Language Tools](#jvn-language-tools-for-vs-code) |
| look something up | [javavectornexus.com](https://javavectornexus.com) or the [documentation index](docs/INDEX.md) |
| work on JVN itself | [CONTRIBUTING.md](CONTRIBUTING.md) |

Games run on desktop computers. The Android, iOS and web modules are experiments that can't run a game yet; see
[platform status](docs/runtime/platforms/README.md).

## Install the Engine Hub

The Engine Hub is a small window that starts the editor, runs builds and installs updates. Preview installers are on
[GitHub Releases](https://github.com/S1mplector/Java-Vector-Nexus/releases). They contain JDK 21 and the matching engine
source.

| Platform | Download | Install |
| --- | --- | --- |
| Windows x64 | `.exe` | Run the installer, then open **JVN Engine Hub** from Start. |
| macOS Apple Silicon | `.dmg` | Open the disk image and drag **JVN Engine Hub** into **Applications**. |
| Ubuntu and Linux Mint x64 | `.deb` | Run `sudo apt install ./jvn-engine-hub-<version>-linux-x64.deb`, then open **JVN Engine Hub** from the applications menu. |
| Other Linux x64 distributions | `.tar.gz` | Extract the archive and run `bin/JVN Engine Hub`. |

The editor and game previews work offline. Building from source and packaging games can need a network connection.

## Build From Source

You need:

- **JDK 21.** [Eclipse Temurin 21](https://adoptium.net/temurin/releases/?version=21&package=jdk) is recommended. If you
  have several JDKs, point `JAVA_HOME` at this one.
- **Git**, to clone the repository and to update it from the Hub.

Gradle doesn't have to be installed.

```bash
git clone --branch stable https://github.com/S1mplector/Java-Vector-Nexus
cd Java-Vector-Nexus
./jvnw doctor
./jvn
```

`./jvnw doctor` checks Java, Gradle and the checkout. `./jvn` opens the Engine Hub; on Windows, start `jvn.bat`. To skip
the Hub, run `./jvnw editor`. The first start compiles the program and takes longer than later ones.

On Bazzite, `jvn` and `jvnw` can use a JDK 21 inside a Distrobox container. Set `JVN_DISTROBOX_CONTAINER=<name>` to choose
the container, `JVN_DISTROBOX=1` to use this on another distribution, or `JVN_DISTROBOX=0` to turn it off.

To start JVN from your applications menu, choose **Build Shortcuts** in the Hub or run `install-macos-launcher.sh`,
`install-linux-launcher.sh` or `install-windows-launcher.ps1`. [JVN Engine Hub](docs/editor/core/engine-hub.md) explains
where they are installed.

## Common Commands

On Windows, use `.\jvnw.bat` and `.\gradlew.bat`. `./jvnw help` lists all commands.

| Command | What it does |
| --- | --- |
| `./jvnw editor` | Opens the editor |
| `./jvnw runtime --assets <dir>` | Runs the game in a folder |
| `./jvnw compile` | Compiles every module |
| `./jvnw quick` | Compiles every module and tests the engine modules, without the editor and the Hub |
| `./jvnw ci` | Runs all checks, as CI does |
| `./jvnw build` | Builds and tests everything |
| `./jvnw build-info` | Prints the versions of Java, Gradle and JavaFX |
| `./gradlew :editor:test --tests "com.jvn.editor.ui.SomeTest"` | Runs one test class |

On macOS and Linux, `./jvnw editor` and `./jvnw runtime` ask Gradle for a build only after sources have changed. Set
`JVN_APP_LAUNCH_MODE=gradle` to always start through Gradle, or `JVN_APP_LAUNCH_MODE=direct` to never use it.

## Run A Game

```bash
# macOS and Linux
./jvnw runtime --assets /path/to/game

# Windows
.\jvnw.bat runtime --args="--assets C:\Games\MyGame"
```

The game's `jvn.project` names the first script, the window size and the audio backend. Options on the command line win
over it. [Runtime](docs/runtime/core/runtime.md#cli-options) explains all of them, such as `--script`, `--jes` and
`--locale`.

To try a JES scene directly, run `./jvnw runtime --assets /path/to/game --jes scripts/scenes/demo.jes`
on macOS or Linux. For audio, `--audio auto` tries the bundled Simp3 backend first and falls back to
JavaFX. Use `--audio fx` to compare playback. See the [audio guide](docs/runtime/systems/audio-system.md).

For an existing game, check the [project layout](docs/project-setup/onboarding/project-structure.md)
and [version control guide](docs/project-setup/collaboration/version-control.md) before sharing it.

## Package A Game

In the editor, open **Build → Build & Publish...**. On the command line:

```bash
./jvnw dist-runtime -PjvnGameProject=/path/to/game
```

This creates a ZIP for your platform that includes Java, in `build/distributions/games/`.

| Command | Result |
| --- | --- |
| `dist` / `dist-all` | ZIP for players who have Java 21, for this platform / for all platforms |
| `dist-runtime` / `dist-runtime-all` | ZIP that includes Java, for this platform / for all platforms |
| `native` / `release-native` | Installer for this platform / the same with signing and publishing from your release profile |
| `dist-preflight` | Checks the project and writes a build plan without packaging |

Follow [Deployment & Packaging](docs/project-setup/release/deployment.md) for a release, and
[Build System](docs/project-setup/release/build-system.md) for every command and property.

## JVN Language Tools For VS Code

<div align="left">
  <a href="https://marketplace.visualstudio.com/items?itemName=Simplector.jvn-language-tools&ssr=false#review-details">
    <img src="tools/vscode-jvn/images/jlt_icon.png" width="120" alt="JVN Language Tools logo">
  </a>
</div>

The extension adds highlighting and snippets for VNS, JES, Story Map and JVN config files.
[Install it from the Visual Studio Marketplace](https://marketplace.visualstudio.com/items?itemName=Simplector.jvn-language-tools&ssr=false#review-details).

## Modules

Gradle project `:name` is in `modules/name`.

| Module | Contains |
| --- | --- |
| `core` | VNS parser and story state, saves, menus, assets, 2D scene model and physics. No JavaFX. |
| `scripting` | JES parser and scenes |
| `render-api` | Contracts for renderers |
| `fx`, `swing` | JavaFX renderer for games, and a Swing renderer for JES scenes only |
| `audio` | Music, sounds and voices |
| `runtime` | The game player |
| `editor`, `hub` | The editor with Puppeteer, and the Engine Hub |
| `plugin-api`, `plugin-runtime` | Plugin contracts, and the host that loads plugins |
| `testkit` | Shared test support and benchmarks |
| `android-runtime`, `ios-runtime`, `web-runtime` | Scaffolds, not supported player targets |

[System Architecture](docs/architecture/core/system-architecture.md) lists the remaining modules and explains how they work
together.

## Troubleshooting

**Gradle can't lock its journal cache** (`Failed to ping owner of lock for journal cache`), mostly on Linux:

```bash
./gradlew --stop
rm -f ~/.gradle/caches/journal-1/*.lock
./gradlew build --no-daemon --no-watch-fs
```

**Something else doesn't start:** run `./jvnw doctor`, then see
[Debugging & Profiling](docs/architecture/quality/debugging.md).

## Contributing

Start with [CONTRIBUTING.md](CONTRIBUTING.md). Pull requests go to the `stable` branch. Run the checks of the main CI job
before you ask for a review:

```bash
./scripts/verify-contribution.sh
```

Community expectations are in [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md). Report vulnerabilities as described in
[SECURITY.md](SECURITY.md).

## Documentation

- [Documentation Home](docs/README.md) - short routes by task
- [Documentation Index](docs/INDEX.md) - every page
- [Guides](docs/guides/README.md) - tutorials and examples
- [Editor](docs/editor/README.md), [Scripting](docs/scripting/README.md), [Runtime](docs/runtime/README.md),
  [Plugins](docs/plugins/README.md) and [Architecture](docs/architecture/README.md)

The Markdown files in `docs/` are the source of [javavectornexus.com](https://javavectornexus.com).

## License

JVN is open source under the [Mozilla Public License 2.0](LICENSE.md)
(`MPL-2.0`). This covers JVN's own engine, tools and documentation unless
a separate notice applies. See [copyright and earlier MIT notices](JVN-ATTRIBUTION.txt).

You can sell games made with JVN and choose the license for separate game files
that contain no MPL-covered code. If you distribute the runtime, make its
covered source files, including your changes, available to recipients under
MPL 2.0 and tell them where to get the matching source.

The **Made with JVN** credit is optional. To hide it, uncheck **Show JVN credit
in Settings** in the project wizard or set `feature.settingsCredit=false` in
`jvn.project`. This leaves the packaged license and notices intact.

See [distributing a game](docs/project-setup/release/licensing.md) for examples
and third-party licenses. **Help → License & Terms** includes an
[optional local receipt](docs/project-setup/release/license-acceptance.md).
