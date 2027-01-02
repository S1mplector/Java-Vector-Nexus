# Runtime

The runtime is the program that plays a game. It reads the project, opens a window, shows the main menu or a scene, and
runs the story. The editor uses the same program when you click **Run**, and packaged games contain it.

Entry point: `modules/runtime/src/main/java/com/jvn/runtime/JvnApp.java`

Use this page to start a game outside the editor, or to find out which setting wins when several name the same thing.

- Starting a game from the editor: [Run workspace](../../editor/core/run-console.md)
- Giving a game to players: [Deployment & Packaging](../../project-setup/release/deployment.md)

## Basic Launch

On macOS and Linux, write the options after `runtime`:

```bash
./jvnw runtime --assets /path/to/game
```

On Windows, and with Gradle on any system, put them into `--args`:

```bat
.\jvnw.bat runtime --args="--assets C:\Games\MyGame"
```

```bash
./gradlew :runtime:run --args='--assets /path/to/game'
```

> [!IMPORTANT]
> Don't use `--args` with `./jvnw runtime` on macOS and Linux. It starts Java directly, and the game then logs
> `Unknown argument` and ignores everything inside it.

`--assets` names the folder that contains `jvn.project`. Without it, the runtime only sees files on the class path.

## Common Launch Patterns

```bash
# Another script than the one in jvn.project
./jvnw runtime --assets /path/to/game --script scripts/story/chapter2.vns

# A JES scene instead of the main menu
./jvnw runtime --assets /path/to/game --jes scripts/minigames/arcade.jes

# Two JES files merged into one scene
./jvnw runtime --assets /path/to/game --jes scripts/minigames/base.jes,scripts/minigames/overlay.jes

# In Japanese, in a small window
./jvnw runtime --assets /path/to/game --locale ja --width 960 --height 540

# With CPU, memory and FPS figures in a corner
./jvnw runtime --assets /path/to/game --perf-hud
```

## CLI Options

An option can be written as `--option value` or `--option=value`. Options win over `jvn.project`.

| Option | Meaning | Key in `jvn.project` | Default |
| --- | --- | --- | --- |
| `--assets <dir>` | Project folder | | none |
| `--script <path>` | First story script | `entryVns` | [see below](#which-script-starts) |
| `--play-from=<label>` | Goes straight to this label of the story. Only the form with `=` works. | | |
| `--jes <path[,path…]>` | Opens JES scenes instead of the menu | | |
| `--title <text>` | Window title | `name` | `JVN Runtime` |
| `--width <px>`, `--height <px>` | Window size | `width`, `height` | 960 × 540 |
| `--locale <code>` | Language | `runtime.locale` | `en` |
| `--ui <fx\|swing>` | Renderer. [Swing](../platforms/swing-runtime.md) only draws JES scenes, no menus or stories. | `runtime.ui` | `fx` |
| `--audio <auto\|simp3\|fx>` | Audio backend | `runtime.audio` | `auto` |
| `--perf-hud [true\|false]` | Shows the performance display from the start | | off |
| `--jvn-verify-package` | Checks the game's files and exits without opening a window. Needs `--assets`. | | |

An unknown option is logged and ignored.

In a `type=jes` project, `entry` names the first scene. Only the launchers of packaged games pass it on as `--jes`. If you
start the runtime yourself, add `--jes`.

### Useful System Properties

Pass these to Java, for example with `JVN_APP_JAVA_OPTS="-Djvn.runtime.maxFps=0" ./jvnw runtime …` on macOS and Linux.

| Property | Meaning |
| --- | --- |
| `jvn.storage.root` | Folder for saves and settings, instead of `~/.jvn/games/<game-id>` |
| `jvn.runtime.maxFps` | [Frame limit](../../architecture/quality/performance.md#game-frame-pacing), 60 by default |
| `jvn.graphics.mode` | `auto`, `hardware` or `software` |
| `jvn.plugins.disabled` | `true` starts without plugins |
| `jvn.packaged` | `true` turns off [shortcuts for developers](../../project-setup/release/build-system.md#developer-shortcuts-in-packaged-games) |

## Which Script Starts

The first of these that names a script wins:

1. `--script`
2. `entryVns` in `jvn.project`
3. the system property `jvn.entryVns`
4. a script found in `scripts/`, or in `game/scripts/` if there is no `scripts/` folder

The search in step 4 prefers `story/prologue.vns`, `prologue.vns`, `story/main.vns`, `main.vns`, `story/start.vns` and
`start.vns`. Then come other files with `prologue`, `start` or `main` in their name, and then all others in alphabetical
order. If there is no script at all, the runtime tries `story/prologue.vns`.

Set `entryVns`, so that a new file can't change where your game begins:

```properties
entryVns=scripts/story/prologue.vns
```

## What Happens At Startup

1. The options and `jvn.project` are read.
2. The game's storage folder is chosen from `id`, or from `author` and `name`. See [Save System](../systems/save-system.md#storage-format).
3. Files are looked up in the project folder first, then on the class path.
4. Plugins are started, then the texts of the language are loaded.
5. The log shows how many files were found, and problems found by the project health check.
6. The engine starts with the audio backend and the player's settings.
7. The main menu opens, or the JES scene given with `--jes`. Then the window appears.

With `--audio auto` and `--audio simp3`, the runtime uses Simp3 and falls back to JavaFX audio if Simp3 can't start.
`--audio fx` uses JavaFX audio only.

## Runtime Interop Notes

The running game understands more commands than the core engine: `jes`, `menu`, `phone`, `vns` and `plugin`. The
[Interop Guide](interop.md) describes all of them.

## Troubleshooting

### Options have no effect

Look for `Unknown argument` in the log. On macOS and Linux, remove `--args` from `./jvnw runtime`.

### Gradle journal lock errors on Linux

If the build stops with lock errors under `~/.gradle/caches/journal-1`:

```bash
./gradlew --stop
rm -f ~/.gradle/caches/journal-1/*.lock
./gradlew build --no-daemon --no-watch-fs
```

If this happens often, add `org.gradle.vfs.watch=false` to `~/.gradle/gradle.properties`.

### Script not loading

If the first script can't be loaded, the game opens a short replacement story that names the problem. Check that
`--assets` points to the folder with `jvn.project`, and that the path is correct, including upper and lower case. A JES
scene that can't be loaded is replaced by a green panel, and the log has the reason.

### Assets load count shows zero

```text
Assets -> images=0, audio=0, scripts=0, fonts=0
```

These numbers only count files directly inside `game/images`, `game/audio`, `game/scripts` and `game/fonts`. A project
made with the wizard keeps its files in `assets/` and `scripts/`, so zeros are normal there. Look for warnings about single
missing files instead.

### Simp3 backend unavailable

Try `--audio fx`. If that works, the codec or audio device used by Simp3 is the problem. See [Audio System](../systems/audio-system.md#troubleshooting).
