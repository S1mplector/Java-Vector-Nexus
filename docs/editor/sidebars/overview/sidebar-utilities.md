# Editor — Sidebar Utilities

Use **+** on either sidebar to open the panel chooser. Project starts on the left. Editor Settings lets you show additional tools in the chooser. Layered Image Visualizer opens in its own window.

Find **Help** at the right end of the panel heading in either editor theme. When the dock gets narrow, the title wraps and Help stays within reach. In Assets, Diagnostics, Story Map and Layout Launcher, the control beside the search field moves to the next row when both controls would crowd the field. Widen the dock to bring them back onto one line.

Press **Esc** in a sidebar filter to clear your search. In Diagnostics, Esc also resets the other filters.

---

## Who This Is For

Use this page when you know the editor has a sidebar tool for something, but you are not sure which one to open first.

## Fast Picks

If you only need a quick answer:

- Need to browse files or run the project: **Project**
- Need to package a game or reopen release tooling: **Project** -> root **Build** button, then **Build & Publish...**
- Need live VNS problems: **Diagnostics**
- Need to launch or reopen animation work: **Puppeteer Launcher**
- Need storyboard continuity while staging a shot: **Storyboard Overlay**
- Need layered character inspection: **Layered Image Visualizer**
- Need a new character expression: **Layered Image Visualizer**. The **Image Attributes Tool** is under maintenance.
- Need lighting, grading, and stage presets: **Scene Lighting Studio**
- Need menu/layout editing entrypoints: **Layout Launcher**
- Need menu navigation guidance: [Menu Actions And Navigation](../../../scripting/ui/layout/structure/menu-actions.md)
- Need documentation lookup: [Documentation Index](../../../INDEX.md)

## Shared Utility Icon Chart

![Windows 7-style sidebar utility icon contact sheet](../../../assets/images/sidebars/sidebar-utility-icons/sidebar_utility_icon_contact_sheet.png)

The shared chart covers all 44 production roles supplied by `SidebarToolIcon`, including the
New Panel memory and dock states. Twenty-six high-frequency commands use bespoke Windows 7 shell
objects with glass navigation orbs, chrome hardware, beveled storage and document forms, and
semantic enamel. Every role keeps a transparent button surface and the same hover-glow behavior
as Help, Refresh, Add Here, Pop Out, and the Version Control commands.

Regenerate the chart with:

```bash
JVN_SIDEBAR_ICON_CONTACT_SHEET="$PWD/docs/assets/images/sidebars/sidebar-utility-icons/sidebar_utility_icon_contact_sheet.png" \
  ./gradlew :editor:test --tests com.jvn.editor.ui.SidebarToolIconTest
```

## Read This Next

- New to the editor overall: [Editor Guide](../../core/editor.md)
- New to JVN overall: [Choose Your Path in JVN](../../../guides/choose-your-path.md)
- Need file-level orientation first: [Common JVN File Types](../../../guides/common-file-types.md)

---

## Sidebar contact sheets

[Dark theme](../../../assets/images/sidebars/sidebar-dark.png) · [Light theme](../../../assets/images/sidebars/sidebar-light.png)

Each sheet shows the same 16 views at 320 × 760 pixels with no project open. The final row includes the maintenance-only Image Attributes Tool and the legacy Script Editor for comparison. The previews show the underlying controls directly.

To regenerate both sheets and individual tool previews, run the layout test with a graphical JavaFX environment and copy the two sheets into the documentation.

```bash
JVN_SIDEBAR_PREVIEWS="$PWD/build/sidebar-previews" ./gradlew :editor:test --rerun-tasks --tests com.jvn.editor.ui.SidebarToolLayoutFxTest
cp build/sidebar-previews/sidebar-{dark,light}.png docs/assets/images/sidebars/
```

## Panel reference

| # | Panel | Sub-Document | Availability | Purpose |
|---|-------|-------------|-------------|---------|
| 1 | Project | **[sidebar-project-explorer.md](../left/sidebar-project-explorer.md)** | Pinned left | File tree, create/rename/delete files, run project |
| 2 | Story Map | **[sidebar-story-timeline.md](../left/sidebar-story-timeline.md)** | Chooser | Multi-arc story graph with arc/link management |
| 3 | Inspector | **[sidebar-inspector.md](../right/sidebar-inspector.md)** | Optional | Entity property editing for JES scenes |
| 4 | Puppeteer Launcher | **[sidebar-puppeteer-launcher.md](../right/sidebar-puppeteer-launcher.md)** | Chooser | VNS scene snapshot, stage-context handoff, and Puppeteer launch |
| 5 | Diagnostics | **[sidebar-vns-diagnostics.md](../right/sidebar-vns-diagnostics.md)** | Chooser | Problems in VNS, JES, Story Maps and UI files |
| 6 | Label Flow | **[sidebar-label-flow-map.md](../right/sidebar-label-flow-map.md)** | Optional | Visual label-to-label flow graph for VNS |
| 7 | Assets | **[sidebar-asset-browser.md](../right/sidebar-asset-browser.md)** | Optional | Project asset discovery, preview, copy path |
| 8 | Layout Launcher | **[sidebar-layout-launcher.md](../right/sidebar-layout-launcher.md)** | Chooser | Quick-launch layout/style/screen editors |
| 9 | Storyboard Overlay | **[sidebar-storyboard-overlay.md](../right/sidebar-storyboard-overlay.md)** | Chooser | Transparent board-frame overlays for JES and VNS staging previews |
| 10 | Layered Image Visualizer | **[sidebar-layered-image-visualizer.md](../right/sidebar-layered-image-visualizer.md)** | Window | Layered sprite exploration and snippet export |
| 11 | Image Attributes Tool | **[sidebar-image-attributes-tool.md](../right/sidebar-image-attributes-tool.md)** | Maintenance | Attribute-based character image assembly |
| 12 | Scene Lighting Studio | **[sidebar-image-tint-tool.md](../right/sidebar-image-tint-tool.md)** | Chooser | Scene lighting, grading, occlusion, and `.stagepreset` export for VNS/Puppeteer |
| 13 | Version Control | **[sidebar-version-control.md](../right/sidebar-version-control.md)** | Chooser | Git operations: commit, push, pull, branch, stash |
| 14 | Timeline Outline | — | Chooser | Find, open and copy timeline blocks |
| 15 | Editor Settings | — | Chooser | Configure appearance, panels and editor preferences |
| 16 | Script Editor | — | Legacy, hidden | Search project files, includes and references |

### Adding Panels

1. Click the **+** tab on the left or right sidebar
2. A **New Panel** chooser tab opens listing all available panels
3. Use the row actions:
   `+` to add or move the panel into that sidebar
   pop-out to open it in a separate window
   minus to remove it from the sidebars
4. Close regular sidebar tabs with the tab **×** button (`Project` stays pinned)

Most panels are also reachable from the menu bar:

- **View -> Panels**
- **Navigate**
- **Tools**
- **Window -> Open Tool Window**

If a tool is missing from **+**, open **Editor Settings** with **Ctrl/Cmd+,**, find **Sidebar Panels**, tick **Show in chooser** beside its name and choose **Save**. Placement controls which side opens on startup. A hidden panel can still appear in the chooser.

### Find a timeline in a long script

Open a VNS file, then choose **Window → Open Tool Window → Timeline Outline**. Each row shows the line range and estimated duration of one inline timeline. Search for a character ID, an action such as `cameraZoom`, or a line number. Double-click a row or press **Enter** to jump to the start. **Copy block** or **Ctrl/Cmd+C** copies the whole block.

To edit the motion visually, put the cursor inside that block and press **Ctrl/Cmd+Shift+A**. To find a registered file, use the [Puppeteer Launcher](../right/sidebar-puppeteer-launcher.md).

## Shared Interaction Baseline

The sidebar-tool audit uses the following baseline across all maintained panels:

- A persistent title and contextual help entry point
- A useful no-project, no-selection, empty-result, or error state
- Destructive or committing actions disabled until their prerequisites exist
- Browsing separated from explicit insertion or mutation
- Visible feedback for scans, copies, opens, saves, and failures
- Keyboard access for primary list and form workflows
- Accessible names for icon-only controls and ambiguous inputs
- Undo-safe edits that skip unchanged values

The specialized image tools already satisfy most of this baseline through shared fullscreen, persistence, tooltips, status, and export patterns. The Project, Assets, Inspector, Label Flow, and Layered Image Visualizer have additionally been aligned around keyboard navigation, explicit actions, field validation, graph navigation/reachability, and contextual onboarding.

---

## Fullscreen Mode (Image Tools)

The three image tools (Layered Image Visualizer, Image Attributes Tool, Scene Lighting Studio) share a **fullscreen toggle** that expands the panel to fill the entire editor window. Only one image tool can be fullscreen at a time. All three implement the `ImageToolPanel` interface:

```java
public interface ImageToolPanel {
    void setProjectRoot(File projectRoot);
    void refreshCatalog();
    void setOnToggleFullscreen(Runnable handler);
    void setFullscreenActive(boolean active);
}
```

---

## State Persistence

Check the file location before sharing a project. Story Map edits belong to the story files, while image tools keep their working state in `.jvn/`.

| Utility | State File |
|---------|-----------|
| Layered Image Visualizer | `.jvn/layered-image-visualizer.properties` |
| Image Attributes Tool | `.jvn/image-attributes-tool.properties` |
| Scene Lighting Studio | `.jvn/image-tint-tool.properties` |
| Storyboard Overlay | `.jvn/storyboard-overlay.properties` |
| Story Map | `config/story/story.storymap` (shared project file) |
| Version Control | Git state (`.git/`) |

---

## Related Docs

- [Editor Guide](../../core/editor.md) — main editor layout, editing modes, keyboard shortcuts
- [Documentation Index](../../../INDEX.md) — complete documentation map
- [Puppeteer Editor Guide](../../puppeteer/puppeteer-editor-guide.md) — comprehensive Puppeteer usage
- [Puppeteer JES DSL Reference](../../puppeteer/puppeteer-jes-dsl.md) — exported timeline code syntax
