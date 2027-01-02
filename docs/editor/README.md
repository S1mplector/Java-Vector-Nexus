# JVN Editor Docs

Find instructions for opening projects, editing scripts, running previews and sharing a playable build.

## Start Here

- [JVN Engine Hub](core/engine-hub.md) - desktop control panel, Build Shortcuts, installed launcher paths, and logs
- [Editor Guide](core/editor.md) - main layout, project run behavior, build/publish flow, editing modes
- [Save conflicts and recovery](core/editor.md#save-conflicts-and-recovery) - keep both versions of a script or reopen a draft
- [Test story routes](../scripting/vns/guides/vns-debugging.md#test-story-routes) - check branching choices, replay a route and follow the Story Map
- [VNS preview debugger](../scripting/vns/guides/vns-debugging.md#preview-debugger) - pause at a command, inspect variables and step through a branch
- [Build workspace](core/build-workspace.md) - check a project, package a game and export a verified copy
- [Asset label review](tools/asset-label-review.md) - identify roles and character owners
- [Editor And Launcher Settings](core/settings.md) - preferences, startup behavior, run defaults, sidebar defaults
- [VS Code Extension](core/vscode-extension.md) - external-editor syntax highlighting and snippets for JVN DSLs
- [Sidebar Utilities Overview](sidebars/overview/sidebar-utilities.md) - map of the editor's auxiliary tools
- [Puppeteer tour](puppeteer/puppeteer-tour.md) - annotated walkthrough of the editor
- [Puppeteer Editor Guide](puppeteer/puppeteer-editor-guide.md) - visual animation authoring and timeline registration
- [Scene Lighting Studio](sidebars/right/sidebar-image-tint-tool.md) - lighting, grading, setup export, and stage-preset handoff
- [Documentation Index](../INDEX.md) - complete repository documentation map

## Common Routes

### I need to open, run, and package a project

1. Open an existing game from [JVN Engine Hub](core/engine-hub.md) or use the [New Project Wizard](../project-setup/onboarding/new-project-wizard.md).
2. [Run the project](core/editor.md#project-run-behavior) and [inspect project health](core/build-workspace.md#inspect-project-health).
3. [Package a test build](core/build-workspace.md#package-a-test-build) for the target operating system.
4. [Export one verified package](core/build-workspace.md#export-a-verified-package) and review the [distribution checklist](../project-setup/release/deployment.md#distribution-checklist).

### Troubleshooting

| What happened | What to do |
| --- | --- |
| The editor closed before I saved. | In the main editor, choose **File → Save → Open Recovery Draft…**. Check the folder and time, then use **Save As** to [restore a copy](core/editor.md#save-conflicts-and-recovery). |
| Another program changed or moved my file. | Choose **Keep Editing**. In the main editor, use **Save As** with a new filename before comparing the two versions. |
| My preview still runs the earlier script. | Choose **Restart preview** to run the current text from the start. See [editing a running preview](../scripting/vns/guides/vns-debugging.md#editing-a-running-preview) for hot reload. |
| A player’s save is damaged. | In the desktop **Load** menu, select a slot marked **damaged, backup available**. Confirm **Restore backup**, then select the slot again. See [game save recovery](../runtime/systems/save-system.md#previous-generation-and-recovery). |
| Export is disabled or reports a mismatch. | [Check the package and checksum](core/build-workspace.md#export-a-verified-package) before sharing the build. |

### I need script authoring and diagnostics

1. [Editor Guide](core/editor.md#supported-editing-modes)
2. [VNS Diagnostics](sidebars/right/sidebar-vns-diagnostics.md)
3. [Label Flow Map](sidebars/right/sidebar-label-flow-map.md)
4. [Find and copy a timeline block](sidebars/overview/sidebar-utilities.md#find-a-timeline-in-a-long-script)

### I need visual staging or animation tools

1. [Puppeteer Launcher](sidebars/right/sidebar-puppeteer-launcher.md)
2. [Author a first pose](puppeteer/puppeteer-editor-guide.md#author-a-first-pose) or [animate the camera](puppeteer/puppeteer-editor-guide.md#camera-animation)
3. [Scene Lighting Studio](sidebars/right/sidebar-image-tint-tool.md)
4. [Storyboard Overlay](sidebars/right/sidebar-storyboard-overlay.md)
5. [Story Map](sidebars/left/sidebar-story-timeline.md)

### I need layout, menu, or image tools

1. [Layout Launcher](sidebars/right/sidebar-layout-launcher.md)
2. [Menu Actions And Navigation](../scripting/ui/layout/structure/menu-actions.md)
3. [Layered Image Visualizer](sidebars/right/sidebar-layered-image-visualizer.md)
4. [Image Attributes Tool](sidebars/right/sidebar-image-attributes-tool.md)
5. [Scene Lighting Studio](sidebars/right/sidebar-image-tint-tool.md)

## Main Areas

### Core

- [JVN Engine Hub](core/engine-hub.md)
- [Editor Guide](core/editor.md)
- [Welcome Center](core/welcome-center.md)
- [Run Console](core/run-console.md)
- [Scene Graph View](core/scene-graph.md)
- [Tilemap Editor](core/tilemap-editor.md)
- [Puppeteer Design Notes](core/action-editor-design.md)
- [Documentation Index](../INDEX.md)
- [VS Code Extension](core/vscode-extension.md)

### Sidebars

- [Sidebar Utilities Overview](sidebars/overview/sidebar-utilities.md)
- [Asset Browser and Auto-label Dashboard](sidebars/right/sidebar-asset-browser.md#auto-label-dashboard) - review asset and character labels and generate VNS declarations
- [Project Explorer](sidebars/left/sidebar-project-explorer.md)
- [Storyboard Overlay](sidebars/right/sidebar-storyboard-overlay.md)
- [Version Control](sidebars/right/sidebar-version-control.md)

### Puppeteer

- [Puppeteer tour (Workspace and scene)](puppeteer/puppeteer-tour.md)
- [Puppeteer tour (Motion and timing)](puppeteer/puppeteer-tour-motion.md)
- [Puppeteer tour (Clips, cues and export)](puppeteer/puppeteer-tour-tools.md)
- [Animate a sidestep in Puppeteer](puppeteer/puppeteer-sidestep.md) - illustrated walkthrough of poses, breakdowns and Ping-Pong
- [Puppeteer Overview](puppeteer/puppeteer.md)
- [Puppeteer Editor Guide](puppeteer/puppeteer-editor-guide.md)
- [Puppeteer JES DSL Reference](puppeteer/puppeteer-jes-dsl.md)
- [Puppeteer Motifs](puppeteer/puppeteer-motifs.md)
- [Puppeteer Launcher](sidebars/right/sidebar-puppeteer-launcher.md)

### Image And Staging Tools

- [Scene Lighting Studio](sidebars/right/sidebar-image-tint-tool.md)
- [Layered Image Visualizer](sidebars/right/sidebar-layered-image-visualizer.md)
- [Image Attributes Tool](sidebars/right/sidebar-image-attributes-tool.md)

## Related Hubs

- [Documentation Index](../INDEX.md)
- [Build & Release Hub](../project-setup/release/README.md)
