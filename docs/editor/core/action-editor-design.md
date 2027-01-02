# Puppeteer Design Notes

This page is for people who change Puppeteer's user interface. It explains which class is responsible for what, and which rules keep
the window working. Puppeteer is in `modules/editor/src/main/java/com/jvn/editor/ui/actioneditor/`.

Other pages cover the rest:

- [Puppeteer Editor Guide](../puppeteer/puppeteer-editor-guide.md): how to use it
- [Puppeteer Overview](../puppeteer/puppeteer.md): how a timeline gets from the script to the game, with a
  [file map](../puppeteer/puppeteer.md#file-map)
- [Puppeteer JES Timeline DSL Reference](../puppeteer/puppeteer-jes-dsl.md): the exported code

## Window

`PuppeteerWindow` creates all panels and connects them. It is very large, so put new features in classes of their own.

```text
PuppeteerWindow
├── menu bar and authoring bar
├── workspace (split panes with containers)
│   ├── Scene Inspector: Entities, Selection, Scene, Anchors
│   ├── Preview
│   ├── Expression Preview (hidden at first)
│   ├── Keyframes
│   ├── Timeline
│   └── Code (hidden at first)
├── layer over the workspace: floating toolbars and the edge bar
├── status bar
└── dialogs (ActionEditorDialogOverlay)
```

## Docking

`DockingWorkspace` is the only class that moves panels and toolbars. Everything that can be moved is a `DockItem` and is in exactly one
place:

| Place | Class | Holds |
|---|---|---|
| Container in a split pane | `DockSlots`, `DockSlot` | Panels. Several panels in one container get tabs |
| Floating | `FloatingDockers`, `FloatingDocker` | Toolbars |
| Edge bar | `DockEdgeBar` | Toolbars |
| Toolbar row | `DockToolbarRow` | Toolbars at the start. The row isn't part of the window, so they can't be seen |

`DockMenus` offers the same moves as menus. `FloatingDockerSnapping` calculates where a dragged toolbar snaps, and
`FloatingDockerSnapLinks` remembers which toolbars then move together. `BorrowedPanels` lends the preview and the timeline to the focused
preview layout and gives them back.

`WorkspacePresets` has the built-in arrangements. `SavedWorkspaces` stores the user's own ones in
`config/puppeteer/workspace.properties`, next to the current layout.

Ids of panels and toolbars are saved in that file. Changing one loses its place in existing projects.

## Timeline Panel

`TimelinePanel` handles the mouse and the menus. The rest is divided:

| Class | Responsibility |
|---|---|
| `TimelineRows` | Which rows are shown, and where |
| `TimelineScale` | Zoom, scrolling, and converting between time and pixels |
| `TimelinePainter` | Drawing |
| `TimelineHover` | The text for what is under the mouse |
| `KeyframeSelectionModel` | Which keyframes are selected |
| `KeyframeTimingMenu`, `KeyframeRetiming` | The **Timing** menu and its calculations |
| `KeyframeEdits` | Records an edit, such as a drag, as one undo step |

## Model

`AnimationProject` holds everything that is animated: an `EntityTrack` for each entity, `EntityGroup`s with a track of their own,
audio and event cues, anchors, constraints, the loop region, and snapshots of the scene for reopening. `PropertyType` lists the
built-in properties; other numeric properties are stored by their key.

`AnimationProject.StageContext` remembers the stage preset that was active in the script. It is shown in the **Scene** tab and
exported as a comment. The preset itself comes from [Scene Lighting Studio](../sidebars/right/sidebar-image-tint-tool.md).

## Rules

- Make every change through `PuppeteerCommand`, so that it can be undone.
- The game plays what `CodeExporter` writes and not the project itself. After a change to the export, the preview or the playback, run
  `PuppeteerTimelinePlaybackFxTest` and `PuppeteerStoryPictureFxTest`, which compare them.
- Changed export output makes existing code look edited by hand. Keep the old output as another `CodeExporter.Format`.
- A linked window must never write to a place it isn't sure about. `PuppeteerScriptLink` throws an exception with a message for the user
  instead.
- Write tests that go through the window before you move code out of it.

The tests are in `modules/editor/src/test/java/com/jvn/editor/ui/actioneditor/` and `modules/editor/src/test/java/com/jvn/editor/ui/`.

## Related Docs

- [Puppeteer Overview](../puppeteer/puppeteer.md)
- [Puppeteer Editor Guide](../puppeteer/puppeteer-editor-guide.md)
- [Puppeteer JES Timeline DSL Reference](../puppeteer/puppeteer-jes-dsl.md)
- [Puppeteer Launcher](../sidebars/right/sidebar-puppeteer-launcher.md)
- [Scene Lighting Studio](../sidebars/right/sidebar-image-tint-tool.md)
