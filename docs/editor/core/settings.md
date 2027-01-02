# Editor And Launcher Settings

JVN has two application preference windows:

- **Editor Settings** controls the main authoring environment.
- **Launcher Settings** controls the standalone project launcher and how it hands projects to the editor/runtime.

These preferences are separate from in-game VN settings such as text speed, volumes, auto-play, and skip mode. VN settings are documented in [VN Settings Reference](../../runtime/systems/vn-settings.md).

## Where Settings Are Stored

Editor and launcher preferences are shared through:

```text
~/.jvn-editor/editor-preferences.properties
```

The same store is used by both entry points so a launcher choice, such as spawned editor theme, is available when the editor starts.

If the file can't be read, the editor starts with the defaults and keeps a copy as `editor-preferences.properties.corrupt`. If that copy can't be made, new preferences are not saved over the file.

In Safe Mode the editor starts with the default preferences. Changes to the theme, panel placement and layout then last until the editor closes and are not saved. **Editor Settings** still shows the saved preferences, and its **Save** writes them, with your changes, and applies them all to the open editor.

## Opening Settings

### Editor

Open **Editor Settings** from:

- `Cmd/Ctrl+,`
- **Edit → Document → Editor Settings**
- **Settings** in the Workspace tab

To open them in a window of their own, choose **Window → Open Tool Window → Editor Settings**.

### Launcher

Open **Launcher Settings** from:

- launcher **Settings**
- **Edit → Settings...**
- `Cmd/Ctrl+,`

## Finding A Setting

Type one or more words into **Filter settings...**. Each word must match the title, description or keywords of a section. In Editor
Settings, you can also choose a section from the list beside the field.

## Editor Settings

### Appearance

| Setting | What It Does | Default |
|---------|--------------|---------|
| Editor theme | Switches the editor between dark and light theme. | Dark |
| Code text size | Text size of the code editors, from 10 to 28. | 13 |

### VNS Authoring

| Setting | What It Does | Default |
|---------|--------------|---------|
| Wrap long VNS lines by default | Enables line wrapping in every open VNS tab and for VNS tabs opened later. | Off |
| Show the VNS script minimap | Shows the script overview and its diagnostic/timeline markers beside VNS source. | On |
| Large timeline block hint | Marks an inline `timeline { }` block with more keyframes and cues than this, and suggests folding it or opening it in Puppeteer. An action with a duration usually counts as 2 keyframes. From 10 to 400. | 40 |

Saving either preference applies it to open VNS tabs immediately. The VNS toolbar's line-wrap
button (`Cmd/Ctrl+Shift+W`) can still change wrapping temporarily for the current editor session.

### Runtime

| Setting | What It Does | Default |
|---------|--------------|---------|
| Maximum FPS | Limits how often previews are drawn, up to 240. `0` follows the display. | 0 |
| Graphics mode | **Automatic (recommended)**, **Prefer GPU acceleration** or **Software compatibility**. The last one doesn't use the graphics card. Applies after a restart. | Automatic |
| Show runtime performance HUD when launching projects | Adds runtime performance HUD output when launching VN projects from the editor. | On |
| Save dirty files before project runs | Saves modified editor tabs before running the project. | On |
| Confirm before running a project from the editor | Shows a confirmation dialog before editor project launch. | Off |
| Skip Gradle tests for default project runs | Uses `-x test` for Gradle run commands when `jvn.project` does not define explicit `args`. | On |

### Startup

| Setting | What It Does | Default |
|---------|--------------|---------|
| Show Workspace Hub tab on startup | Opens the Workspace tab when the editor starts. | On |
| Load sidebar extensions only when opened | Loads a panel when you open it, which saves memory. | On |

### Status Bar

Choose which fields the bar at the bottom shows, such as the Git branch, cursor line, save state, encoding or memory. **Show all** selects
every field and **Compact** only the essential ones. Some fields appear only when there is something to show.

### File Opening

| Setting | What It Does | Default |
|---------|--------------|---------|
| Default text editor | Opens text files from the Project Explorer in the JVN Editor, the system default app, or with a custom command. | JVN Editor |
| Custom command | The command for the last choice. | Empty |

Custom command templates support:

```text
{file}     absolute path to the selected file
{project}  absolute path to the current project
```

Example:

```text
code --reuse-window {file}
```

### Sidebar Panels

For each panel, choose:

- where it opens: left, right or hidden
- **Show in chooser**: whether the **+** tab of the sidebars offers it

**Project** stays pinned. **Layered Image Visualizer** opens in its own window, so its placement control is disabled. You can still show it in the chooser. The legacy **Script Editor** has no settings row. Choose **Save** to apply changes.

## Launcher Settings

### Appearance

| Setting | What It Does | Default |
|---------|--------------|---------|
| Launcher Theme | Switches the launcher between dark and light theme. | Dark |
| Editor Theme | Theme passed to editor processes launched from the launcher. | Dark |

### Startup Project

| Setting | What It Does | Default |
|---------|--------------|---------|
| Restore the last selected project on startup | Re-selects the last launcher project when the launcher opens. | On |
| Startup Project | Stored project path used by restore-on-startup. | Empty |

Use **Use Current** to stage the currently selected launcher project as the startup project. Use **Clear** to remove the stored path.

### Editor Handoff

| Setting | What It Does | Default |
|---------|--------------|---------|
| Default Text Editor | Chooses how file opens leave the launcher. | JVN Editor |
| Custom Command | Command template for external custom editor launch. | Empty |
| Keep launcher open after opening the editor | Leaves the launcher visible after spawning the editor. | Off |
| Confirm before opening a project in the editor | Shows a confirmation dialog before editor handoff. | Off |

### Run Behavior

| Setting | What It Does | Default |
|---------|--------------|---------|
| Confirm before running a project from the launcher | Shows a confirmation dialog before launcher project run. | Off |
| Show runtime performance HUD when launching projects | Adds runtime performance HUD output when launching VN projects from the launcher. | On |
| Skip Gradle tests for default project runs | Uses `-x test` for Gradle run commands when `jvn.project` does not define explicit `args`. | On |

## Gradle Run Args

For Gradle projects, `jvn.project` can define explicit `args`:

```properties
type=gradle
path=:runtime
task=run
args=-x test --info
```

When `args` exists, the manifest wins and the settings window does not override it.

When `args` is missing:

- **Skip Gradle tests for default project runs** on -> default args are `-x test`
- **Skip Gradle tests for default project runs** off -> default args are empty

## Buttons

Both settings windows use the same button pattern:

- **Reload** discards unsaved form edits and reloads the stored preferences.
- **Save** writes the current form values and applies them to the running app where possible.
- **Defaults** restores default values in the form. Use **Save** to persist them.

## Related Docs

- [Editor Guide](editor.md)
- [Welcome Center](welcome-center.md)
- [Run Console](run-console.md)
- [Sidebar Utilities Overview](../sidebars/overview/sidebar-utilities.md)
- [VN Settings Reference](../../runtime/systems/vn-settings.md)
