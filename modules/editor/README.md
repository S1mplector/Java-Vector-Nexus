# editor

JavaFX-based visual tooling for authoring and launching JVN visual novel projects.

- Main editor entry point: `EditorApp`
- Standalone launcher entry point: `JvnLauncherApp`

## Features

- **Puppeteer** - animation timeline editor with keyframe interpolation, easing picker, audio cues, camera control, onion skinning, and JES/VNS code export
- **Code Editor** - syntax-highlighted JES/VNS script editing with live preview
- **Sidebar Panels** - Project Explorer, Story Map, Inspector, Asset Browser, Label Flow Map, VNS Diagnostics, Layered Image Visualizer, Image Attributes/Tint Tools, Layout Launcher, Puppeteer Launcher, and Version Control (Git)
- **Layout Studio** - visual editors for dialogue layouts, menu styles, menu screens, and button bounds (Bounds Studio)
- **Settings** - shared editor/launcher preferences for theme, runtime launch behavior, Gradle defaults, external editors, and sidebar defaults
- **New Project Wizard** - scaffolding with inline validation, resolution-aware templates, locale stubs

## Key Packages

| Package | Purpose |
|---------|---------|
| `commands/` | Undo/redo command infrastructure |
| `ui/` | All sidebar views, layout editors, wizard, dialogs |
| `ui/actioneditor/` | Puppeteer window, timeline panel, animation preview, keyframe editor, code exporter |
| `vcs/` | Git version control service |

## Dependencies

- `:core`, `:fx`, `:audio`, `:scripting`
- `richtextfx` - syntax-highlighted code editing

## Build & Run

```bash
./jvnw editor
```

Standalone launcher:

```bash
./jvnw launcher
```

Optional direct Gradle tasks:

```bash
./gradlew :editor:run
./gradlew :editor:runLauncher
```

## Gradle Tasks

| Task | Purpose |
|------|---------|
| `runLauncher` | Run the standalone Ren'Py-style project launcher |
| `generateDocsScreenshots` | Capture annotated screenshots for all editor profiles |
| `generateCoreDocsScreenshots` | Capture screenshots for Welcome Center and Run Console docs |
| `generatePuppeteerDocsScreenshots` | Puppeteer-specific screenshots |
| `generateSidebarDocsScreenshots` | All sidebar panel screenshots |

## Documentation

- [Editor Guide](../../docs/editor/core/editor.md)
- [Editor And Launcher Settings](../../docs/editor/core/settings.md)
- [Puppeteer Overview](../../docs/editor/puppeteer/puppeteer.md)
- [Puppeteer Editor Guide](../../docs/editor/puppeteer/puppeteer-editor-guide.md)
- [Sidebar Utilities](../../docs/editor/sidebars/overview/sidebar-utilities.md)
