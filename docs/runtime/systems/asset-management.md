# Asset Management & Path Resolution

Where JVN looks for images, sounds, scripts and configuration files, and what to check when one isn't found.

Core classes:
- `modules/core/src/main/java/com/jvn/core/assets/AssetCatalog.java`
- `modules/core/src/main/java/com/jvn/core/assets/AssetPaths.java`
- `modules/core/src/main/java/com/jvn/core/assets/AssetType.java`

---

## Overview

A game's files come from two places:

- the **project folder**, given with `--assets`
- the **class path**, which holds what comes with the engine

The project folder is asked first. The editor, `./jvnw runtime --assets …` and packaged games all work this way. Scripts
and menu files name a file by its path in the project, such as `assets/backgrounds/park.png`.

---

## Asset Types

The `AssetType` enum classifies assets for path construction:

| Type | Standard folder | Typical Content |
|------|--------|----------------|
| `IMAGE` | `game/images/` | Backgrounds, sprites, CG |
| `AUDIO` | `game/audio/` | BGM, SFX, voice |
| `SCRIPT` | `game/scripts/` | VNS and JES scripts |
| `FONT` | `game/fonts/` | TTF and OTF fonts |
| `UI` | `game/ui/` | UI elements, button skins |
| `VIDEO` | `game/video/` | Video files |
| `CONFIG` | `game/config/` | Configuration files |
| `OTHER` | `game/` | Everything else |

You don't need these folders in a project. They are the first place where the engine looks, and the only one on the class
path.

`AssetPaths.build(type, id)` constructs a canonical path:

```java
AssetPaths.build(AssetType.IMAGE, "backgrounds/park.png")
// → "game/images/backgrounds/park.png"

AssetPaths.build(AssetType.AUDIO, "bgm/title.ogg")
// → "game/audio/bgm/title.ogg"
```

---

## Resolution Order

With `--assets <projectDir>`, a file is searched in this order:

1. `<projectDir>/game/<type folder>/<path>`
2. `<projectDir>/<path>`. This is how `assets/backgrounds/park.png` is found.
3. Other usual folders of the type:

   | Type | Folders |
   | --- | --- |
   | Image | `assets/`, `assets/images/` |
   | Audio | `assets/audio/`, `audio/` |
   | Script | `scripts/` |
   | Font | `assets/fonts/`, `fonts/` |

4. The standard folder on the class path

Without `--assets`, only step 4 remains.

```bash
./jvnw runtime --assets /path/to/MyProject --script scripts/story/prologue.vns
```

On Windows, see [Basic Launch](../core/runtime.md#basic-launch).

---

For editor discovery, character ownership and VNS declarations, see [Review asset labels](../../editor/tools/asset-label-review.md). Runtime lookup resolves a file path when the game requests media.

## Path Conventions

### Project-Relative Paths

All asset references in VNS scripts, menu files, and layout files use **project-relative paths**:

```vns
@background park assets/backgrounds/park.png
@charimg hero neutral assets/characters/aria/neutral.png
[bgm assets/audio/bgm/calm.ogg]
```

```properties
# dialogue.layout
textBoxAsset=assets/ui/textbox.png

# menu style
backgroundAsset=assets/backgrounds/title.png
```

### Recommended Directory Structure

```text
MyProject/
├── assets/
│   ├── backgrounds/        # Scene backgrounds
│   │   ├── classroom.png
│   │   └── forest.png
│   ├── characters/         # Character sprites
│   │   └── aria/
│   │       ├── neutral.png
│   │       ├── happy.png
│   │       └── angry.png
│   ├── portraits/          # Character portraits/thumbnails
│   ├── cg/                 # Full-screen CG images
│   ├── ui/                 # UI elements
│   │   ├── textbox.png
│   │   ├── namebox.png
│   │   ├── choice/
│   │   └── menu/
│   ├── fonts/              # Custom font files
│   └── audio/
│       ├── bgm/            # Background music
│       ├── sfx/            # Sound effects
│       └── voices/         # Voice clips
├── scripts/
│   ├── story/              # VNS story scripts
│   ├── common/             # Shared script includes
│   └── system/             # System scripts
├── config/
│   ├── ui/                 # Dialogue layout
│   ├── menu/               # Menu configuration
│   ├── settings/           # VN settings
│   └── story/              # Story map
├── jvn.project             # Project manifest
└── README.md
```

---

Player saves and preferences live [outside the project](save-system.md#storage-format).

## Audio Path Resolution (Detailed)

All audio backends find files with `AudioAssetResolver`. It tries:

1. the path as it is, from the working folder
2. the path in the project folder
3. the path without the project's or the working folder's name at its start, such as `MyProject/assets/audio/theme.ogg`
4. the file in `game/audio/`, `audio/`, `assets/audio/` and `assets/demo/audio/`

So `bgm/theme.ogg` finds `assets/audio/bgm/theme.ogg`. Sounds from the class path are copied to a temporary file if the
backend needs a file.

---

## Image/Background Resolution

Images referenced in VNS scripts are resolved by the renderer:

```vns
@background park assets/backgrounds/park.png
[bg park]
```

The renderer looks up the background ID from `@background` declarations, then loads the image file. The file path goes through the `AssetCatalog`:
1. Filesystem check (if `--assets` is active)
2. Classpath resource
3. Log warning if not found (render shows black/empty)

### Missing Character Layer Warnings

When a character's sprite (or one of its `@charlayer` layers) fails to resolve to an image, `VnRenderer` logs a `WARN` via `RenderDiagnostics.missingAsset` naming the character, expression, layer ID, and the path that failed:

```text
Missing asset 'assets/characters/aria/mouth_open.png' (aria:happy:mouth_open)
```

Each distinct `(path, context)` pair is logged only once per process — repeated renders of the same missing layer (e.g. every frame a character stays on screen) do not spam the log. The renderer looks for the file again twice per second, so it appears soon after you add it. This is always-on diagnostic logging; it doesn't require developer mode and doesn't block playback. When `-Djvn.fx.developerMode=true` is set, a labeled magenta placeholder box is also drawn over the missing layer so it's visible on screen, not just in logs (see `MissingAssetPlaceholder`).

---

## Script Resolution

VNS and JES scripts use locale-aware resolution:

```text
scripts/story/prologue.vns
```

With `--locale ja`, the loader tries:

1. `scripts/story/prologue.ja.vns`
2. `scripts/ja/story/prologue.vns`
3. `scripts/story/prologue.vns`

For `en`, it only uses the third one. See [Localization Workflow](../../project-setup/content/localization.md).

---

## Config File Resolution

Config files (`.layout`, `.style`, `.menu`, `.registry`) use multiple fallback paths. For example, `menu.registry`:

1. `config/menu/registry/menu.registry`
2. `config/menu/menu.registry`
3. `config/menu/registry.properties`
4. `menu.registry`

See [Menu Registry & File Discovery](../../scripting/ui/layout/structure/menu-registry.md) for complete details.

---

## Editor, Command Line And Packaged Games

| Start | Where files come from |
| --- | --- |
| **Run** in the editor | The editor passes `--assets <project>` |
| `./jvnw runtime` | You pass `--assets <project>` |
| A packaged game | The launcher passes `--assets` with the `game` folder of the package |

Files that the [package filters](../../project-setup/release/build-system.md#controlling-shipped-files) leave out are missing only in
the packaged game.

---

## AssetCatalog Logging

At startup, the runtime logs:

```text
Assets -> images=0, audio=0, scripts=0, fonts=0
```

The numbers count what is directly inside `game/images`, `game/audio`, `game/scripts` and `game/fonts`. Projects with the usual `assets/`
and `scripts/` folders show zeros although everything works.

---

## Case Sensitivity

- **Windows and most Macs** ignore upper and lower case. `Assets/BG/Park.PNG` works there.
- **Linux** doesn't. The path must match the file exactly.

Use lowercase paths everywhere. Otherwise a game can work for you and fail for players on Linux.

---

## Runtime Validation Checklist

- [ ] Background images load and display (not black screens)
- [ ] Character sprites appear when `[show]` is used
- [ ] Audio files play (BGM, SFX, voice)
- [ ] UI assets load (textbox, button images)
- [ ] Menu backgrounds display
- [ ] Save slot thumbnails appear
- [ ] No warnings about missing files in the log
- [ ] No story says "Unable to load script"

---

## Common Mistakes

**Nothing is found:**
`--assets` must name the folder that contains `jvn.project`, `assets/` and `scripts/`, not `assets/` itself.

**Works in the editor but not from the command line:**
`--assets <projectDir>` is missing. On macOS and Linux, check also that you didn't use `--args` with `./jvnw runtime`.

**Works on your computer but not on Linux or in a package:**
Upper and lower case differ, as in `assets/BG/Park.png` for `assets/bg/park.png`. The project scan in **Build & Publish** finds
this. Or a filter in `.jvnignore` or in the release profile leaves the file out.

---

## Related Docs

- [Runtime Guide](../core/runtime.md)
- [Audio System](audio-system.md)
- [Assets & Backgrounds (Layout)](../../scripting/ui/layout/styling/assets-backgrounds.md)
- [VNS Characters & Sprites](../../scripting/vns/presentation/vns-characters.md)
- [Performance](../../architecture/quality/performance.md)
