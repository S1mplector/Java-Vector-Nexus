# Project Structure Conventions

Complete guide to JVN project directory layout — where every file type lives, naming conventions, asset organization, team patterns, and how the engine discovers content.

---

## Overview

A JVN project is a self-contained directory with a predictable structure. The engine, editor, and runtime all expect specific subdirectories and file extensions. Following these conventions ensures that auto-discovery, the editor's visual tools, and the runtime's asset resolution all work correctly.

---

## Canonical Directory Layout

```text
MyProject/
├── jvn.project                     # Project manifest (required)
├── README.md                       # Optional project readme
│
├── scripts/                        # VNS and JES scripts
│   ├── story/                      # Main narrative scripts
│   │   ├── prologue.vns
│   │   ├── chapter1.vns
│   │   └── chapter2.vns
│   ├── definitions/                # Wizard-generated character declarations
│   │   └── characters.vns
│   ├── common/                     # Optional shared includes
│   │   ├── backgrounds.vns
│   │   └── variables.vns
│   └── system/                     # System scripts (menus, credits)
│       └── credits.vns
│
├── config/                         # Configuration files
│   ├── ui/                         # Dialogue UI
│   │   └── dialogue.layout
│   ├── menu/                       # Menu system
│   │   ├── registry/
│   │   │   └── menu.registry
│   │   ├── menus/
│   │   │   ├── main.menu
│   │   │   ├── load.menu
│   │   │   ├── save.menu
│   │   │   └── settings.menu
│   │   ├── layouts/
│   │   │   ├── default.layout
│   │   │   └── submenu.layout
│   │   ├── styles/
│   │   │   ├── default.style
│   │   │   └── submenu.style
│   │   └── theme/
│   │       └── menu.theme
│   ├── facets/                     # Composable reactive .facet UI
│   │   └── status.facet
│   ├── locales/                    # UTF-8 translation catalogs
│   │   └── en.properties
│   ├── settings/
│   │   └── vn.settings
│   └── story/
│       └── story.storymap
│
├── assets/                         # All media assets
│   ├── backgrounds/                # Scene backgrounds
│   ├── characters/                 # Character sprites (by character)
│   ├── portraits/                  # Character portraits/thumbnails
│   ├── cg/                         # Full-screen CG images
│   ├── ui/                         # UI elements
│   │   ├── textbox.png
│   │   ├── namebox.png
│   │   ├── choice/
│   │   └── menu/
│   ├── fonts/                      # Custom font files
│   └── audio/
│       ├── bgm/                    # Background music
│       ├── sfx/                    # Sound effects
│       └── voices/                 # Voice clips (by character)
│
├── .gitignore                      # Git ignore rules
└── .gitattributes                  # Line ending rules
```

---

## Project Manifest

The `jvn.project` file in the project root is a properties file that tells the editor and runtime how to launch the project:

```properties
name=My Visual Novel
author=Studio Name
id=studio-name-my-visual-novel
type=vn

entryVns=scripts/story/prologue.vns
entryLabel=start
storyMap=config/story/story.storymap

settingsFile=config/settings/vn.settings
dialogueLayout=config/ui/dialogue.layout

width=1920
height=1080

runtime.ui=fx
runtime.audio=auto
runtime.locale=en
version=1.0.0

# Wizard selections
feature.menuProfiles=true
feature.saveSystem=true
feature.settingsMenu=true
feature.settingsCredit=true
feature.historyBacklog=true

# VCS toggles
vcs.git.enabled=true
```

### Required Fields

Give your game a display `name` and choose the startup file explicitly.

| Project | Manifest values | Packaging behavior |
|---|---|---|
| Visual novel | `type=vn`, `entryVns=scripts/story/prologue.vns` | Defaults to VN. Omitting `entryVns` triggers discovery and a warning. A missing configured file blocks the build. |
| JES scene | `type=jes`, `entry=scripts/main.jes` | Defaults to `scripts/main.jes`. For a manual runtime launch, [pass the scene with `--jes`](../../runtime/core/runtime.md#cli-options). |

The engine checkout's `type=gradle` is for workspace tasks. Select the separate
game directory when packaging.

New projects also include **`id`**, a stable filesystem-safe identity used for
per-game saves, settings, and persistent variables. Keep it unchanged after a
release. Older projects without `id` remain supported; the runtime derives one
from `author` and `name`.

### Optional Fields

- **`entryLabel`** — label recorded by the wizard. To start the player directly at a label from the command line, use `--play-from=start`.
- **`author`** — creator or studio name
- **`width`**, **`height`** — initial window dimensions. Set [`renderWidth` and `renderHeight`](../../runtime/systems/display-settings-guide.md) together for a separate logical canvas.
- **`version`** — game release version
- **`runtime.locale`** — [language of the game](../content/localization.md), default `en`
- **`storyMap`**, **`settingsFile`**, **`dialogueLayout`** — config references
- **`feature.settingsCredit`** — show the optional JVN Settings credit (default `true`). Set to `false` to hide it.
- **`feature.*`** — records which content the wizard generated. Changing these flags later does not regenerate project files.

---

## Scripts Directory

### Organization by Purpose

```text
scripts/
├── story/          # Narrative content (one file per chapter/scene)
├── common/         # Shared definitions (@character, @background, @var)
└── system/         # Non-narrative scripts (credits, tutorials)
```

### Naming Conventions

- Use **snake_case** for filenames: `chapter_1.vns`, `side_quest_a.vns`
- VNS files use `.vns` extension
- JES files use `.jes` extension
- Use one `@scenario` per story including all of its shared files. Leave the directive out of includes.

### Common Includes

The wizard writes `scripts/definitions/characters.vns`. To make a separate shared file of your own, use a folder such as `scripts/common/` and include it from the scripts root.

```vns
# scripts/common/characters.vns
@character narrator "Narrator"
@character hero "Aria"
@character villain "Shade"

@charimg hero neutral assets/characters/aria/neutral.png
@charimg hero happy assets/characters/aria/happy.png
```

Include them in story scripts:

```vns
@include /common/characters.vns
```

---

## Config Directory

### `config/ui/` (Dialogue Layout)

Single file controlling the VN textbox, name box, choices, and character framing:

```text
config/ui/dialogue.layout
```

### `config/menu/` (Menu System)

The menu configuration tree:

```text
config/menu/
├── registry/menu.registry    # Which menus/layouts/styles to load
├── menus/*.menu              # Screen definitions
├── layouts/*.layout          # List geometry
├── styles/*.style            # Visual styling
└── theme/menu.theme          # Legacy theme (optional)
```

**Naming rule:** The filename (minus extension) is the ID. `main.menu` has ID `main`. `default.layout` has ID `default`.

### `config/facets/` (Composable Reactive UI)

Facet files define nested freeform overlays backed by live VNS variables:

```text
config/facets/
├── companion_card.facet
├── quest_summary.facet
└── status.facet
```

The filename is the screen ID. `status.facet` is shown with `[screen show status]` or called with `[screen call status]`. A Facet can contain ordered `group`, `text`, `image`, and `bar` nodes plus the standard reactive-overlay buttons and lifecycle fields.

See [JVN Facets](../../scripting/ui/facets.md) for the complete file format, discovery precedence, geometry rules, reactive evaluation, and limitations.

### `config/settings/` (VN Settings)

```text
config/settings/vn.settings
```

The project file supplies cursor settings to the player. Although the wizard
also writes playback preferences here, the runtime loads text speed, volume
and other player preferences from [the per-game settings store](../../runtime/systems/vn-settings.md#settings-store-location).

### `config/story/` (Story Map)

```text
config/story/story.storymap
```

The narrative arc graph.

---

## Assets Directory

### Backgrounds

```text
assets/backgrounds/
├── classroom.png
├── forest_day.png
├── forest_night.png
└── title_screen.jpg
```

Referenced in VNS:

```vns
@background classroom assets/backgrounds/classroom.png
```

### Characters

Organize by character, with subdirectories for expressions:

```text
assets/characters/
├── aria/
│   ├── neutral.png
│   ├── happy.png
│   ├── angry.png
│   └── sad.png
└── shade/
    ├── neutral.png
    └── menacing.png
```

For layered sprites:

```text
assets/characters/
└── aria/
    ├── base/
    │   └── body.png
    ├── eyes/
    │   ├── open.png
    │   ├── closed.png
    │   └── surprised.png
    └── mouth/
        ├── smile.png
        ├── frown.png
        └── neutral.png
```

### Audio

```text
assets/audio/
├── bgm/
│   ├── title_theme.ogg
│   ├── calm_day.ogg
│   └── battle.mp3
├── sfx/
│   ├── click.ogg
│   ├── door_open.wav
│   └── explosion.ogg
└── voices/
    ├── aria/
    │   ├── prologue_001.ogg
    │   └── prologue_002.ogg
    └── narrator/
        └── intro.ogg
```

### UI Elements

```text
assets/ui/
├── textbox.png
├── namebox.png
├── choice/
│   ├── normal.png
│   ├── hover.png
│   ├── selected.png
│   └── disabled.png
├── menu/
│   ├── btn_normal.png
│   ├── btn_selected.png
│   └── bg_main.jpg
└── icons/
    ├── save.png
    └── load.png
```

---

## File Extension Reference

| Extension | Type | Opens In |
|-----------|------|----------|
| `.vns` | VNS script | VNS code editor + preview |
| `.jes` | JES script | JES code editor + viewport |
| `.storymap` | Story map | Story Map graph editor |
| `.timeline` | Legacy story map | Story Map graph editor |
| `.layout` | Menu/dialogue layout | Layout Studio source editor |
| `.style` | Menu style | Layout Studio source editor |
| `.menu` | Menu screen | Layout Studio source editor |
| `.registry` | Menu registry | Text editor (or inline editor) |
| `.theme` | Menu theme | Text editor |
| `.properties` | Config | Text editor |
| `.project` | Manifest | Text editor |

---

## Naming Conventions Summary

| Item | Convention | Example |
|------|-----------|---------|
| Project directory | PascalCase or kebab-case | `MyVisualNovel` |
| Script files | snake_case | `chapter_1.vns` |
| Asset files | snake_case | `forest_night.png` |
| Character directories | lowercase | `assets/characters/aria/` |
| Config IDs | snake_case | `main.menu`, `default.layout` |
| Menu item IDs | snake_case | `new_game`, `save_slot` |
| Labels in VNS | snake_case | `@label chapter_start` |

---

## What Goes Where (Quick Decision Guide)

| Content | Location |
|---------|----------|
| Story dialogue and branching | `scripts/story/` |
| Shared character/variable defs | `scripts/common/` |
| Textbox appearance | `config/ui/dialogue.layout` |
| Menu screens and navigation | `config/menu/menus/` |
| Menu visual styling | `config/menu/styles/` |
| Menu list geometry | `config/menu/layouts/` |
| Background images | `assets/backgrounds/` |
| Character sprites | `assets/characters/<name>/` |
| BGM tracks | `assets/audio/bgm/` |
| Sound effects | `assets/audio/sfx/` |
| Voice clips | `assets/audio/voices/<name>/` |
| Button/UI art | `assets/ui/` |
| Save files | `~/.jvn/games/<game-id>/saves/` (outside project) |
| User settings | `~/.jvn/games/<game-id>/settings.properties` (outside project) |

---

## Team Workflow Tips

1. **Keep `jvn.project` committed** — it defines how the project launches
2. **Do not commit runtime data** — per-game saves and settings live outside the project
3. **Gitignore `.jvn-gradle-user-home/`** — editor's isolated Gradle cache
4. **Keep binary assets reasonably sized** — compress images and audio before committing
5. **Keep scripts and configs in normal Git** — they're plain text, diff-friendly
6. **Use feature branches** — one branch per chapter, side quest, or UI pass
7. **Separate script changes from layout changes** — makes code review easier
8. **Don't nest projects** — each project should be its own directory

---

## Related Docs

- [New Project Wizard](new-project-wizard.md)
- [Getting Started](../../guides/getting-started.md)
- [Asset Management](../../runtime/systems/asset-management.md)
- [Version Control](../collaboration/version-control.md)
- [Menu Registry & File Discovery](../../scripting/ui/layout/structure/menu-registry.md)
