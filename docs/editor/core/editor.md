# Editor

The JVN Editor is where you write scripts, arrange layouts, prepare images and animations, and run and package your game. This page
explains the window, the editors for each kind of file, and the shortcuts.

- All preferences: [Editor And Launcher Settings](settings.md)
- All side panels: [Sidebar Utilities Overview](../sidebars/overview/sidebar-utilities.md)
- All pages about the editor: [JVN Editor Docs](../README.md)
- New to JVN: [Choose Your Path in JVN](../../guides/choose-your-path.md)

Launch command:

```bash
./jvnw editor
```

## Layout Overview

### Startup

The editor shows a loading screen while it checks the environment and builds its window. If a check fails, you can read the details and
choose **Retry**. If building the window fails, the screen explains how to start again. After an update, the release notes open once.

Then the **Workspace** tab opens, with buttons to create, open and run a project. Press `Cmd/Ctrl+Shift+H` to return to it.

### Top bar

The menus are `JVN`, `File`, `Edit`, `View`, `Navigate`, `Project`, `Text`, `VNS`, `Assets`, `Diagnostics`, `Run`, `Build`, `Tools`,
`Version Control`, `Window` and `Help`. Many commands are in several of them, so you can look where you expect them.

Below are the version and the [performance display](#performance-history). If the Engine Hub runs in Developer Mode, there is also a
**DevTools** menu, and a **Logs** panel below the top bar.

### Status bar

The bar at the bottom shows the project, the file and unsaved changes. Click a field for related commands. Choose what it shows in
[Editor Settings](settings.md).

### Left panel: Project Explorer

Shows the files of the project, with **Run** and **Build** at the top. Right-click a file or folder to open, create, rename or delete.
See [Project Explorer](../sidebars/left/sidebar-project-explorer.md).

### Center panel: Tabbed editors

Each kind of file opens in an editor of its own:

| File | Opens as |
|---|---|
| `.vns` | Script editor. The story preview opens in a separate window |
| `.jes` | Scene editor with a preview beside the code |
| `.java` | Java editor |
| `.timeline`, `.storymap` | [Story Map](../sidebars/left/sidebar-story-timeline.md) with a code view |
| `.menu`, `.style` and layouts in `config/menu/` or `config/ui/` | [Layout Studio](../sidebars/right/sidebar-layout-launcher.md), in its own window |
| `.theme` | Code editor for theme files |
| Other text files | Text editor |

### Side panels (+ chooser system)

The left side starts with the **Project** tab, and the right side is empty. Click the **+** tab on either side to add a panel. In this list
you can also open a panel in a window of its own.

See [Sidebar Utilities Overview](../sidebars/overview/sidebar-utilities.md) for all panels.

## Project Run Behavior

Project run from editor:

1. Reads `jvn.project` from project root.
2. For VN projects (`type=vn`), launches runtime with:
   - `--assets <projectRoot>`
   - normalized `--script <entryVns>` when manifest entry is defined
   - otherwise runtime-side entry resolution (`entryVns`/property/discovery)
3. Opens the [Run workspace](run-console.md) for output, filtering and runtime inspection. Source launches use the configured Gradle policy. **Fast Launch** reuses the daemon and caches. Choose **Compatibility** in Gradle Launch Options to use the project-local Gradle home.

## Game Build & Publish

Choose **Build → Build & Publish...** or the **Build** action at the project root. Use **Package** to select a format and target, **Checks** for dependency and test results, **Release** for the plan and release profile, and **Artifacts** for outputs and commands.

Follow the [Build workspace walkthrough](build-workspace.md) to produce a test build. For task names, target combinations and profile keys, see the [build system reference](../../project-setup/release/build-system.md).

## Tool Access Patterns

There are several ways to the same panel:

- the **+** tab of a sidebar, to keep a panel there
- **View → Panels** and **Navigate**, to go to a panel
- **Tools**, sorted by task
- **Window → Open Tool Window**, to open a panel in its own window

## Supported Editing Modes

### VNS editor

Type `[bgm_st` to narrow the command list to `[bgm_stop]`. Inside a command,
completion switches to its arguments. For example, `[show ginger expr=` offers
expressions declared for `ginger` in the current script or its `@include` files. After a choice arrow,
it offers local jump labels. Dialogue keeps ordinary words in the text color,
with separate highlighting for the speaker, formatting tags and substitutions.

![The VNS editor offering normal, thoughtful and confused after typing expr= for Ginger](../../assets/images/core/code-editor/vns-completion.png)

Suggestions open as you type. Press `Ctrl+Space` or `Cmd+Space` to open the
list manually in either script editor. Use the arrow keys to choose a row,
`Tab` or `Enter` to insert it and `Esc` to dismiss the list. You can complete
a word from the middle without duplicating its ending or a closing bracket.

The buttons above the script:

| Button | Shortcut | What it does |
|---|---|---|
| **Run from current label** | | Starts at the nearest `@label` at or above the cursor |
| **Run from cursor** | `F5` | Starts at the first command at or after the cursor |
| **Run from script entry** | `Shift+F5` | Starts the project from the beginning |
| **Go to symbol** | `Cmd/Ctrl+Shift+O` | Finds a `@label` |
| **Insert snippet** | `Cmd/Ctrl+J` | Inserts a command or declaration |
| **Find in script** | `Cmd/Ctrl+F` | Opens the search bar |
| **Command palette** | `Cmd/Ctrl+Shift+P` | Lists all commands of the script editor |
| **Word wrap** | `Cmd/Ctrl+Shift+W` | Wraps long lines |
| **Compare with saved** | `Cmd/Ctrl+Shift+D` | Shows what changed since the file was saved or loaded |
| **Open VNS diagnostics** | | Opens the [diagnostics panel](../sidebars/right/sidebar-vns-diagnostics.md) |
| **Open runtime preview** | | Opens the story preview in its own window |

To animate characters at the cursor, press `Cmd/Ctrl+Shift+A`. See the
[Puppeteer Editor Guide](../puppeteer/puppeteer-editor-guide.md#launching-puppeteer). The **VNS debugger** below the script stops at breakpoints
and shows variables. See [Preview debugger](../../scripting/vns/guides/vns-debugging.md#preview-debugger).

The editor checks the script with the parser of the game, so it reports the same errors:

- undefined labels
- missing images and backgrounds
- labels and blocks that are never reached

Right-click a problem for a quick fix, such as creating the missing label, choosing an existing label or file, or removing a block that is
never reached.

More that helps in long scripts:

- Word wrap and the minimap can be switched on for all scripts in **Editor Settings**.
- Point at the minimap to see which label, speaker or timeline is there.
- `timeline { ... }` blocks can be folded, and pasted ones are folded for you. They stay folded when you open the script again. This is
  stored in `config/editor/timeline-folds.properties`.

### JES editor

After `component`, completion lists component types. Inside a `Sprite2D` block,
`ori` offers `originX` and `originY`. Accept one and type its numeric value.
For an `image` value, type inside the quotes to find a project image by its
filename or its path under `assets/`. In a `timeline` block, type `cameram`
to complete `cameraMove`. Its property list changes to match that action.

![The JES editor completing originX and originY inside a Sprite2D component](../../assets/images/core/code-editor/jes-completion.png)

Type an opening brace to insert its partner. Press `Enter` between the two
braces to open an indented line. Selecting text before typing an opening
delimiter wraps the selection in that pair.

The buttons above the preview show only the preview, only the code, or both. The **Snap** menu moves the preview to another side or into its
own window. Press `Cmd/Ctrl+Enter` to apply the code to the preview.

### Timeline editor

Shows the arcs of a story as a graph, with the text beside it. See [Story Map](../sidebars/left/sidebar-story-timeline.md).

### Layout configuration authoring

Dialogue boxes, menus and their styles open in a separate **Layout Studio** window, with a visual design view and the source code. See
[Layout Launcher](../sidebars/right/sidebar-layout-launcher.md).

## New Project Wizard

Choose **File → Open → New Project...**. The wizard creates a project with folders, settings, menus, a first script and, if you like, a
Git repository. See [New Project Wizard](../../project-setup/onboarding/new-project-wizard.md).

## Save conflicts and recovery

Before saving a text file, the main editor and the separate script editor compare the current file with the text they last read. If another editor, a Git checkout or a sync service changed it, **Keep Editing** leaves the file untouched. In the main editor, use **Save As** with a new name to keep both versions side by side.

- **Replace and Keep Backup** puts the disk version in Recovery Drafts before replacing it. If the copy fails or the file changes again during confirmation, the save stops.
- **Recreate File** writes a missing file back to its old path. If you moved the file deliberately, check the new location first.
- **Reload and Keep Draft** in the main editor keeps a copy of your unsaved text before loading the disk version.

To recover text, choose **File → Save → Open Recovery Draft…**. Select the filename, folder and time, then use **Save As** to restore it to your project. The main editor checks for unsaved text every 15 seconds while running. Recovery copies live in `~/.jvn-editor/drafts` outside the project. A failed or cancelled Save As leaves the original tab open.

## Keyboard Shortcuts

### Files and window

| Key | Action |
|---|---|
| `Cmd/Ctrl+O` | Open a project |
| `Cmd/Ctrl+Shift+O` | Open a JES file. In a script: go to a label |
| `Cmd/Ctrl+Alt+O` | Open a VNS file |
| `Cmd/Ctrl+Shift+Alt+O` | Open a text file |
| `Cmd/Ctrl+S` | Save |
| `Cmd/Ctrl+Shift+S` | Save as |
| `Cmd/Ctrl+Alt+S` | Save all open tabs |
| `Cmd/Ctrl+W` | Close the tab |
| `Cmd/Ctrl+Shift+W` | Close all tabs. In a script: switch word wrap on or off |
| `Cmd/Ctrl+Z` / `Cmd/Ctrl+Shift+Z` | Undo / redo |
| `Cmd/Ctrl+,` | Editor Settings |
| `Cmd/Ctrl+Shift+H` | Go to the Workspace tab |
| `Cmd/Ctrl+Shift+G` | Go to Version Control |
| `Cmd/Ctrl+Shift+A` | Open Puppeteer |
| `F11` | Fill the editor window with the current tab |
| `Cmd/Ctrl+Q` | Exit |

### Running and previewing

| Key | Action |
|---|---|
| `F5` | Run the script from the cursor |
| `Shift+F5` | Run the project from the beginning |
| `Cmd/Ctrl+Enter` | Apply the code to the preview |
| `F9` | Set or remove a breakpoint on the current line of a script |

### Editing scripts

| Key | Action |
|---|---|
| `Cmd/Ctrl+Space` | Suggest completions |
| `Cmd/Ctrl+F` | Find |
| `Cmd/Ctrl+H` | Find and replace |
| `Cmd/Ctrl+G` | Go to a line |
| `Cmd/Ctrl+Shift+Down` / `Cmd/Ctrl+Shift+Up` | Go to the next / previous line of dialogue |
| `Cmd/Ctrl+Shift+P` | Command palette |
| `Cmd/Ctrl+J` | Insert a snippet |
| `Cmd/Ctrl+/` | Turn lines into comments or back |
| `Cmd/Ctrl+D` | Duplicate the line |
| `Cmd/Ctrl+Shift+K` | Delete the line |
| `Alt+Up` / `Alt+Down` | Move the line |
| `Tab` / `Shift+Tab` | Indent the selected lines more / less |
| `Cmd/Ctrl+F2` / `F2` | Set a bookmark / go to the next one |
| `Cmd/Ctrl+Shift+[` / `Cmd/Ctrl+Shift+]` | Fold the timeline at the cursor / unfold all |
| `Cmd/Ctrl+\` | Show the script twice, side by side |
| `Cmd/Ctrl+=` / `Cmd/Ctrl+-` | Larger / smaller text |
| `Cmd/Ctrl+Shift+D` | Compare with the saved version |

### In the story preview

| Key | Action |
|---|---|
| `Space` or `Enter` | Continue |
| `1` to `9` | Choose an option |
| `A` | Switch auto play on or off |
| `Ctrl` or `Cmd` | Switch skipping on or off |
| `H` | Hide or show the interface |
| `B` | Show the history |
| `F5` / `F9` | Save / load within the preview |
| `Shift+R` | Save the script and reload the preview |
| `Esc` | Close a menu |

## VNS Preview Virtual Viewport

The VNS preview renders at the **game's target resolution** (read from `jvn.project`), then scales to fit the editor canvas. This ensures that what you see in the editor preview matches exactly what the player sees at runtime.

### How it works

1. `ProjectViewportSpec` reads the render size from `jvn.project`. Without a valid pair it falls back to `width` and `height` (defaults to 1920×1080).
2. The preview computes a uniform scale factor: `min(canvasWidth / gameWidth, canvasHeight / gameHeight)`.
3. The scene is rendered at the virtual game resolution inside a `gc.scale()` transform.
4. Black letterbox bars fill any remaining canvas area when aspect ratios differ.
5. Mouse coordinates are inverse-transformed from canvas space → virtual space so clicks, hover detection, and overlays work correctly.

### Why this matters

- **Timelines** move characters by pixels of the game resolution, so they would go too far in a smaller preview.
- **Custom character positions** use screen fractions that resolve to game-resolution pixels. The preview must render at that resolution for correct placement.
- **Dialogue and UI layouts** are resolution-dependent. The preview now shows the correct textbox proportions and choice button positions.

### Configuration

The game resolution is set in `jvn.project`:

```properties
width=1920
height=1080
```

The wizard writes the selected resolution. If changing the window size does not change the preview, look for a separate render size. For each dimension the first positive value wins, in this order.

| Width | Height |
| --- | --- |
| `renderWidth` | `renderHeight` |
| `display.renderWidth` | `display.renderHeight` |
| `logicalWidth` | `logicalHeight` |
| `display.logicalWidth` | `display.logicalHeight` |

For example, a 1280×720 window with `renderWidth=1920` and `renderHeight=1080` still uses 1920×1080 for staging. See [Display settings](../../runtime/systems/display-settings-guide.md) for the runtime options.

Source: `modules/editor/src/main/java/com/jvn/editor/ui/VnPreviewView.java`, `modules/editor/src/main/java/com/jvn/editor/ui/ProjectViewportSpec.java`

---

## Performance history

Click the graph in the editor toolbar, Hub, or Run Console to expand it. Select **30 s**, **1 min** (default), or **5 min**. This changes the compact view too. Click a colored metric to isolate it and click it again to restore all traces. Hover to inspect a sample.

![Expanded game performance history with simulated readings](../../assets/images/editor/performance/game-history.png)

Hollow circles mark the highest recorded values in the selected interval. Purple ticks mark sample intervals in which the monitored JVM reported garbage collection. Hover over a tick to see the collection count. The graph shows the most recent five minutes of samples and leaves gaps during pauses.

Orange shows process CPU use. Blue shows heap usage relative to the JVM limit. Green shows the editor's frame rate relative to its target, the game's frame rate relative to 60 FPS, or whether the Hub is running a task. Values above the graph ceiling remain visible in the readout. Older games without collection counters show GC as unavailable and scale heap to the highest visible sample.
