# JVN Documentation Index

Every page of the JVN documentation, with what you get from it. Start with a question or a workflow,
or go straight to the [full list of pages](#all-pages).

The same pages are on [javavectornexus.com](https://javavectornexus.com), where you can search them. The website is
built from these Markdown files.

## Start Here

| I want to… | Go to |
|------|------------|
| build JVN and open the editor | [Getting Started](guides/getting-started.md) |
| install JVN without building it | [Install a preview build](guides/getting-started.md#install-a-preview-build) |
| learn by playing with finished examples | [Tutorial](guides/jvn-tutorial.md) |
| decide between VNS, JES and menus | [Choose Your Path in JVN](guides/choose-your-path.md) |
| know what a file in my project does | [Common JVN File Types](guides/common-file-types.md) |
| write a story | [VNS By Example](guides/vns-by-example.md) |
| look up a story command | [VNS Commands Reference](scripting/vns/language/vns-commands.md) |
| build a minigame or an interactive scene | [JES By Example](guides/jes-by-example.md) |
| animate characters and cameras | [Puppeteer Editor Guide](editor/puppeteer/puppeteer-editor-guide.md) |
| light a scene | [Scene Lighting Studio](editor/sidebars/right/sidebar-image-tint-tool.md) |
| design the textbox, menus and overlays | [UI By Example](guides/ui-by-example.md) |
| translate my game | [Localization Workflow](project-setup/content/localization.md) |
| package my game for players | [Build and release](project-setup/release/README.md) |
| send one build to a tester | [Export a verified package](editor/core/build-workspace.md#export-a-verified-package) |
| extend JVN with a plugin | [Plugins](plugins/README.md) |

### Something went wrong

| Problem | Go to |
|------|------------|
| A script does something unexpected | [VNS preview debugger](scripting/vns/guides/vns-debugging.md#preview-debugger) |
| The game can't find an image, sound or script | [Asset Management & Path Resolution](runtime/systems/asset-management.md) |
| I lost unsaved edits, or another program changed my script | [Save conflicts and recovery drafts](editor/core/editor.md#save-conflicts-and-recovery) |
| A player's save slot is damaged | [Restore a previous save](runtime/systems/save-system.md#previous-generation-and-recovery) |
| Saves must still work after I change the script | [Saves after a script change](runtime/systems/save-system.md#saves-after-a-script-change) |
| The build, the editor or the game doesn't start | [Debugging & Profiling](architecture/quality/debugging.md) |

## Browse By Section

- [Guides](guides/README.md) for learning
- [Editor](editor/README.md) for the tools
- [Scripting](scripting/README.md) for VNS, JES, timelines and menu files
- [Runtime](runtime/README.md) for what happens while a game runs
- [Project Setup And Delivery](project-setup/README.md) for creating, translating and releasing a game
- [Plugins](plugins/README.md) for extending JVN
- [Architecture](architecture/README.md) for work on the engine itself

## Common Workflows

### Make A Visual Novel

1. [Getting Started](guides/getting-started.md)
2. [VNS By Example](guides/vns-by-example.md)
3. [VNS Directives & Declarations](scripting/vns/language/vns-directives.md)
4. [VNS Commands Reference](scripting/vns/language/vns-commands.md)
5. [VNS Best Practices & Common Pitfalls](scripting/vns/guides/vns-best-practices.md)

### Animate A VN Shot

1. [Puppeteer Launcher](editor/sidebars/right/sidebar-puppeteer-launcher.md) opens the current story position
2. [Take the annotated Puppeteer tour](editor/puppeteer/puppeteer-tour.md) or [animate a sidestep](editor/puppeteer/puppeteer-sidestep.md)
3. [Puppeteer Motifs](editor/puppeteer/puppeteer-motifs.md) for movements that you use again
4. [Puppeteer Animation Timelines](scripting/timeline/animation/timeline-animation.md) for playing the result in a story
5. [Hand-Coding Puppeteer Timelines](scripting/timeline/animation/timeline-hand-coding.md), if you prefer text

### Carry Scene Lighting Into Animation

1. [Scene Lighting Studio](editor/sidebars/right/sidebar-image-tint-tool.md) exports a stage preset
2. [VNS Directives & Declarations](scripting/vns/language/vns-directives.md) explains `@stagepreset`
3. [VNS Commands Reference](scripting/vns/language/vns-commands.md) explains `[stage]`
4. [Puppeteer Launcher](editor/sidebars/right/sidebar-puppeteer-launcher.md)

### Build Menus And UI

1. [UI By Example](guides/ui-by-example.md)
2. [Menu Profiles](scripting/ui/menus/menu-profiles.md)
3. [Text-First Layout Workflow](scripting/ui/layout/workflow/text-first-layout-workflow.md)
4. [JVN Facets](scripting/ui/facets.md) for overlays that show story variables
5. [Production UI Review Checklist](scripting/ui/layout/reference/production-review-checklist.md)

### Create Gameplay Or Interactive Scenes

1. [JES By Example](guides/jes-by-example.md)
2. [JES Scenes & Entities](scripting/jes/scene/jes-scenes-entities.md)
3. [JES Component Reference](scripting/jes/scene/components.md)
4. [JES Timeline & Actions](scripting/jes/timeline/jes-timeline.md)
5. [JES ↔ VNS Integration Cookbook](guides/integration-cookbook.md)

### Package And Ship

1. [Choose a package format](project-setup/release/README.md#pick-the-output-first) for the player's platform and Java installation.
2. [Inspect project health](editor/core/build-workspace.md#inspect-project-health) and fix missing files.
3. [Package a test build](editor/core/build-workspace.md#package-a-test-build) in the editor, or use the [build commands](project-setup/release/build-system.md).
4. [Export a verified package](editor/core/build-workspace.md#export-a-verified-package) and try it on the target machine.
5. Go through the [distribution checklist](project-setup/release/deployment.md#distribution-checklist) and the [license notes](project-setup/release/licensing.md) before you publish.

## All Pages

From here on, each page is listed once.

## Guides

- [JVN Guides](guides/README.md) - which guide to read first
- [Getting Started](guides/getting-started.md) - build or install JVN, create a project and run it
- [Tutorial](guides/jvn-tutorial.md) - the built-in course, played inside JVN
- [Choose Your Path in JVN](guides/choose-your-path.md) - which part of the engine fits your idea
- [Common JVN File Types](guides/common-file-types.md) - what each file in a project is for
- [Cookbook & Recipes](guides/cookbook.md) - ready-made solutions for common story tasks
- [JES ↔ VNS Integration Cookbook](guides/integration-cookbook.md) - complete examples that connect stories, scenes and Java
- [Reusable Authoring With Facets And Motifs](guides/facets-and-motifs.md) - reuse overlays and animations across a project
- [Show a source excerpt in dialogue](guides/show-source-in-dialogue.md) - code panels for lessons
- [Reading the JVN Docs](guides/reading-the-docs.md) - how to read the diagrams, notes and examples

### VNS By Example

- [VNS By Example](guides/vns-by-example.md) - overview and order of the chapters
- [01 - Hello World](guides/vns-by-example/01-hello-world.md) - the smallest script that runs
- [02 - Characters and Backgrounds](guides/vns-by-example/02-characters-and-backgrounds.md) - show sprites and change expressions
- [03 - Choices and Branching](guides/vns-by-example/03-choices-and-branching.md) - let the player decide
- [04 - Variables and Conditions](guides/vns-by-example/04-variables-and-conditions.md) - remember and check what happened
- [05 - Audio and Transitions](guides/vns-by-example/05-audio-and-transitions.md) - music, sounds, voices and scene changes
- [06 - Screen Effects and Timing](guides/vns-by-example/06-effects-and-timing.md) - particles, shake, flash and pauses
- [07 - Character Motion](guides/vns-by-example/07-character-motion.md) - slides, easing and custom positions
- [08 - Script Structure](guides/vns-by-example/08-script-structure.md) - subroutines, includes and several files
- [09 - Advanced Variables](guides/vns-by-example/09-advanced-variables.md) - arithmetic and values shared by all saves
- [10 - JES and Java Integration](guides/vns-by-example/10-jes-and-java-integration.md) - start minigames and call Java
- [11 - Reactive UI with Facets](guides/vns-by-example/11-reactive-ui-and-facets.md) - a card that follows story variables
- [12 - Phone Storytelling](guides/vns-by-example/12-phone-storytelling.md) - messages, contacts and calls

### JES By Example

- [JES By Example](guides/jes-by-example.md) - overview and order of the chapters
- [01 - Hello World](guides/jes-by-example/01-hello-world.md) - one label on the screen
- [02 - Shapes and Layout](guides/jes-by-example/02-shapes-and-layout.md) - panels and text
- [03 - Sprites and Animation](guides/jes-by-example/03-sprites-and-animation.md) - images that move, fade and scale
- [04 - Input Bindings and Call Handlers](guides/jes-by-example/04-input-and-call-handlers.md) - react to keys and run Java
- [05 - Parallel Animation and Camera](guides/jes-by-example/05-parallel-and-camera.md) - several movements at once
- [06 - Animated Characters](guides/jes-by-example/06-animated-characters.md) - spritesheets and walking
- [07 - Tilemap World](guides/jes-by-example/07-tilemap-world.md) - maps with walls, triggers and warps
- [08 - RPG Systems](guides/jes-by-example/08-rpg-systems.md) - stats, items and opponents
- [09 - Physics Bodies](guides/jes-by-example/09-physics-bodies.md) - collisions and sensors
- [10 - VNS Bridge Integration](guides/jes-by-example/10-vns-bridge.md) - pass values between story and scene
- [11 - Particle Effects](guides/jes-by-example/11-particle-effects.md) - bursts and continuous snow
- [12 - Interactive UI](guides/jes-by-example/12-interactive-ui.md) - buttons and sliders in a scene

### UI By Example

- [UI By Example](guides/ui-by-example.md) - overview and order of the chapters
- [01 - Choose the Right UI System](guides/ui-by-example/01-choose-the-right-ui-system.md) - which system owns which kind of interface
- [02 - Dialogue, Name Boxes, and Character Framing](guides/ui-by-example/02-dialogue-and-character-framing.md) - a complete textbox
- [03 - Choices, Dialogue Modes, and Quick Controls](guides/ui-by-example/03-choices-modes-and-controls.md) - choices, NVL pages, bubbles and textbox buttons
- [04 - Themes, Typography, and Assets](guides/ui-by-example/04-themes-typography-and-assets.md) - one look for dialogue and menus
- [05 - A Complete Menu Profile](guides/ui-by-example/05-complete-menu-profile.md) - the four files of a main menu
- [06 - Navigation, Scripts, and Custom Actions](guides/ui-by-example/06-navigation-and-actions.md) - nested menus and your own actions
- [07 - Layouts, Inheritance, and Bespoke Buttons](guides/ui-by-example/07-layouts-inheritance-and-buttons.md) - menu variants and freely placed buttons
- [08 - Settings, Save/Load, and Help](guides/ui-by-example/08-settings-save-load-and-help.md) - the standard screens
- [09 - Reactive Overlay Screens](guides/ui-by-example/09-reactive-overlay-screens.md) - a shop prompt that follows variables
- [10 - Facet Fundamentals](guides/ui-by-example/10-facet-fundamentals.md) - groups, text, pictures and meters
- [11 - Advanced Facets and Reusable Presentation](guides/ui-by-example/11-advanced-facets.md) - conditions, translation and timing
- [12 - JES HUDs and Interactive Widgets](guides/ui-by-example/12-jes-huds-and-widgets.md) - a HUD for gameplay
- [13 - Phone, Gallery, and Music Room Surfaces](guides/ui-by-example/13-specialized-surfaces.md) - set up the built-in special screens
- [14 - Localization, Accessibility, and Responsive Layout](guides/ui-by-example/14-localization-accessibility-and-responsive-ui.md) - other languages, large text and other window sizes
- [15 - Tooling, Diagnostics, and Shipping](guides/ui-by-example/15-tooling-validation-and-shipping.md) - check an interface before release

## Editor

- [JVN Editor Docs](editor/README.md) - common tasks in the editor and where they are explained
- [JVN Engine Hub](editor/core/engine-hub.md) - launch, update and install JVN without a terminal; logs and troubleshooting
- [Editor](editor/core/editor.md) - main window, editing modes, shortcuts, running a game, save conflicts
- [Welcome Center](editor/core/welcome-center.md) - recent projects and environment checks at startup
- [Editor And Launcher Settings](editor/core/settings.md) - preferences and what they change
- [Run workspace](editor/core/run-console.md) - output and render statistics of a running game
- [Build workspace](editor/core/build-workspace.md) - check, package and export a game
- [Scene Graph View](editor/core/scene-graph.md) - find, rename and delete the entities of a JES scene
- [Tilemap Editor](editor/core/tilemap-editor.md) - paint tile layers
- [VS Code Extension](editor/core/vscode-extension.md) - highlighting and snippets in VS Code

### Puppeteer

- [Puppeteer tour (Workspace and scene)](editor/puppeteer/puppeteer-tour.md)
- [Puppeteer tour (Motion and timing)](editor/puppeteer/puppeteer-tour-motion.md)
- [Puppeteer tour (Clips, cues and export)](editor/puppeteer/puppeteer-tour-tools.md)
- [Animate a sidestep in Puppeteer](editor/puppeteer/puppeteer-sidestep.md) - an illustrated first animation with breakdowns and Ping-Pong
- [Puppeteer Editor Guide](editor/puppeteer/puppeteer-editor-guide.md) - using the animation editor, from the first keyframe to export
- [Puppeteer JES Timeline DSL Reference](editor/puppeteer/puppeteer-jes-dsl.md) - the code that Puppeteer exports
- [Puppeteer Motifs](editor/puppeteer/puppeteer-motifs.md) - reusable animations with parameters
- [Puppeteer - Animation Timeline Editor](editor/puppeteer/puppeteer.md) - how Puppeteer works with projects, scripts and the runtime
- [Puppeteer Design Notes](editor/core/action-editor-design.md) - its structure, for contributors

### Sidebar Tools

- [Sidebar Utilities Overview](editor/sidebars/overview/sidebar-utilities.md) - which panel does what
- [Project Explorer](editor/sidebars/left/sidebar-project-explorer.md) - project files, run and build
- [Story Map](editor/sidebars/left/sidebar-story-timeline.md) - arcs of the story and links between them
- [Inspector](editor/sidebars/right/sidebar-inspector.md) - properties of the selected JES entity
- [Puppeteer Launcher](editor/sidebars/right/sidebar-puppeteer-launcher.md) - open or create the animation at the cursor
- [VNS Diagnostics](editor/sidebars/right/sidebar-vns-diagnostics.md) - problems in the open script
- [Label Flow Map](editor/sidebars/right/sidebar-label-flow-map.md) - how the labels of a script lead to each other
- [Asset Browser](editor/sidebars/right/sidebar-asset-browser.md) - find, preview and declare images and sounds
- [Review asset labels](editor/tools/asset-label-review.md) - correct what the editor recognized in your files
- [Layout Launcher](editor/sidebars/right/sidebar-layout-launcher.md) - open menus, layouts and styles
- [Storyboard Overlay](editor/sidebars/right/sidebar-storyboard-overlay.md) - lay storyboard frames over the preview
- [Layered Image Visualizer](editor/sidebars/right/sidebar-layered-image-visualizer.md) - combine sprite layers and export them
- [.layersetup Files](editor/tools/layersetup-files.md) - format of the visualizer's saved selections
- [Image Attributes Tool](editor/sidebars/right/sidebar-image-attributes-tool.md) - choose character images by attribute
- [Scene Lighting Studio](editor/sidebars/right/sidebar-image-tint-tool.md) - lights, tint and shadows, and the stage preset for the game
- [Version Control](editor/sidebars/right/sidebar-version-control.md) - snapshots, branches and GitHub from the editor

### Generated Screenshots

Pictures of the tools, created from the current editor.

- [Welcome Center](editor/core/generated-welcome-center-screenshots.md)
- [Run Console](editor/core/generated-run-console-screenshots.md)
- [Puppeteer](editor/puppeteer/generated-puppeteer-screenshots.md)
- [Project Explorer](editor/sidebars/left/generated-project-explorer-screenshots.md)
- [Story Map](editor/sidebars/left/generated-story-timeline-screenshots.md)
- [Asset Browser](editor/sidebars/right/generated-asset-browser-screenshots.md)
- [Image Attributes](editor/sidebars/right/generated-image-attributes-screenshots.md)
- [Scene Lighting Studio](editor/sidebars/right/generated-image-tint-screenshots.md)
- [Inspector](editor/sidebars/right/generated-inspector-screenshots.md)
- [Label Flow Map](editor/sidebars/right/generated-label-flow-map-screenshots.md)
- [Layered Image Visualizer](editor/sidebars/right/generated-layered-image-visualizer-screenshots.md)
- [Layout Launcher](editor/sidebars/right/generated-layout-launcher-screenshots.md)
- [Puppeteer Launcher](editor/sidebars/right/generated-puppeteer-launcher-screenshots.md)
- [Version Control](editor/sidebars/right/generated-version-control-screenshots.md)
- [VNS Diagnostics](editor/sidebars/right/generated-vns-diagnostics-screenshots.md)

## Scripting

- [JVN Scripting](scripting/README.md) - the languages and when to use which

### VNS

- [VNS Scripting](scripting/vns/overview/vns-scripting.md) - overview of the story language
- [VNS Directives & Declarations](scripting/vns/language/vns-directives.md) - everything that starts with `@`: characters, backgrounds, macros, presets
- [VNS Commands Reference](scripting/vns/language/vns-commands.md) - all `[commands]`
- [VNS Dialogue & Text](scripting/vns/language/vns-dialogue.md) - dialogue lines and inline markup
- [VNS Choices & Branching](scripting/vns/language/vns-choices.md) - forms of choices, and choices with conditions
- [VNS Variables & Conditions](scripting/vns/language/vns-variables.md) - variables and expressions
- [VNS Text Formatting & ICU](scripting/vns/language/vns-text-formatting.md) - variables, plurals and numbers in text
- [VNS Characters & Sprites](scripting/vns/presentation/vns-characters.md) - declare, place and move characters
- [Layered Character Presets Guide](scripting/vns/presentation/vns-layered-charpresets.md) - build expressions from sprite layers
- [Character Display Slots](scripting/vns/presentation/vns-display-slots.md) - several sprites at one position
- [Movable Character Layer Groups](scripting/vns/presentation/vns-movable-layer-groups.md) - move a head or an arm on its own
- [VNS Audio Commands](scripting/vns/presentation/vns-audio.md) - music, sounds and voices
- [VNS Transitions & Screen Effects](scripting/vns/presentation/vns-transitions.md) - fades, wipes, shake and flash
- [VNS Subroutines & Flow Control](scripting/vns/flow/vns-flow-control.md) - labels, jumps, calls and other scripts
- [VNS Tutorial: Building a Complete Visual Novel](scripting/vns/guides/vns-tutorial.md) - a small game, step by step
- [VNS Best Practices & Common Pitfalls](scripting/vns/guides/vns-best-practices.md) - habits that avoid trouble
- [VNS Debugging & Troubleshooting](scripting/vns/guides/vns-debugging.md) - the preview debugger and common errors
- [VNS Project Organization & Scaling](scripting/vns/guides/vns-project-organization.md) - structure for long stories
- [VNS Interop & Integration](scripting/vns/integration/vns-interop.md) - use scenes, Java, menus and the phone from a story
- [Java + JES + VNS Cross Development](scripting/vns/integration/java-jes-cross-development.md) - projects that combine all three
- [VNS ↔ JES Architecture & Coordination](scripting/vns/integration/vns-jes-architecture.md) - what happens between a story and a scene
- [VNS Scene Lifecycle & State](scripting/vns/runtime/vns-scene-lifecycle.md) - how a story is run
- [VNS Save System](scripting/vns/runtime/vns-save-system.md) - slots, quick saves, autosaves and thumbnails
- [VNS Rollback & History](scripting/vns/runtime/vns-rollback-history.md) - going back, and the dialogue log
- [VNS Settings & Playback Modes](scripting/vns/runtime/vns-settings-modes.md) - skip, auto-play and player settings
- [VNS Localization](scripting/vns/runtime/vns-localization.md) - how translated scripts and texts are found
- [VNS Parsing Internals](scripting/vns/internals/vns-parsing.md) - the parser, for contributors

### JES

- [JES Scripting](scripting/jes/overview/jes-scripting.md) - overview of the scene language
- [JES Scenes & Entities](scripting/jes/scene/jes-scenes-entities.md) - structure of a scene file
- [JES Component Reference](scripting/jes/scene/components.md) - every component with its properties and defaults
- [JES Timeline & Actions](scripting/jes/timeline/jes-timeline.md) - movement, camera, audio and events over time
- [JES Input Bindings](scripting/jes/systems/jes-input.md) - keys and what they do
- [JES Camera System](scripting/jes/systems/jes-camera.md) - move, zoom, shake and follow
- [JES Physics & Collision](scripting/jes/systems/jes-physics.md) - bodies, sensors and collisions
- [JES Tilemaps & Maps](scripting/jes/systems/jes-tilemaps.md) - tilesets, layers and triggers
- [JES AI System](scripting/jes/gameplay/jes-ai.md) - chasing, patrolling and attacking
- [JES RPG Stats, Combat & Inventory](scripting/jes/gameplay/jes-rpg.md) - health, damage, items and equipment
- [JES UI Widgets](scripting/jes/gameplay/jes-ui-widgets.md) - buttons, sliders and labels
- [JES VN Bridge & Java Hooks](scripting/jes/integration/jes-bridge.md) - start stories from a scene and call Java
- [JES Parsing Internals](scripting/jes/internals/jes-parsing.md) - the parser, for contributors

### Timelines

- [Story Map And Timeline Scripting](scripting/timeline/overview/timeline-scripting.md) - the difference between story maps and animation timelines
- [Story Map - Arcs & Links DSL](scripting/timeline/story/timeline-story-arcs.md) - the `.storymap` file format
- [Puppeteer Animation Timelines](scripting/timeline/animation/timeline-animation.md) - register and play animations
- [Hand-Coding Puppeteer Timelines](scripting/timeline/animation/timeline-hand-coding.md) - write animations as text
- [Core Animation API](scripting/timeline/animation/core-animation-api.md) - easing and timelines in Java

### Menus And Overlays

- [Menu Profiles](scripting/ui/menus/menu-profiles.md) - how menus are put together from files
- [Menu Screens](scripting/ui/menus/menu-screens.md) - the `.menu` format
- [Menu Styles](scripting/ui/menus/menu-styles.md) - the `.style` format
- [Reactive Overlay Screens](scripting/ui/menus/reactive-screens.md) - the `.screen` format for small overlays
- [JVN Facets](scripting/ui/facets.md) - the `.facet` format for nested overlays

### Dialogue And Menu Layout

- [In-Game UI and Menu Authoring](scripting/ui/layout/README.md) - which layout page to read
- [Layout Authoring Model](scripting/ui/layout/workflow/authoring-model.md) - which file decides what
- [Text-First Layout Workflow](scripting/ui/layout/workflow/text-first-layout-workflow.md) - edit, check and run
- [Build a Complete Menu System](scripting/ui/layout/workflow/complete-menu-tutorial.md) - a menu from empty files to a finished one
- [Migrating from Older Visual Layout Editors](scripting/ui/layout/workflow/migrating-from-visual-editors.md) - open existing projects in Layout Studio
- [Dialogue Layout & Style](scripting/ui/layout/components/dialogue-layout.md) - every key of `dialogue.layout`
- [Character Framing & Sprites](scripting/ui/layout/components/character-framing.md) - size and height of characters on stage
- [Choice Buttons](scripting/ui/layout/components/choice-buttons.md) - place and style choices
- [Textbox Action Buttons](scripting/ui/layout/components/textbox-action-buttons.md) - Auto, Skip, Log, Save and your own
- [Menu Layouts](scripting/ui/layout/structure/menu-layouts.md) - the `.layout` format
- [Menu Button Layouts](scripting/ui/layout/structure/menu-button-layouts.md) - the `.buttonlayout` format
- [Menu Registry & File Discovery](scripting/ui/layout/structure/menu-registry.md) - how menu files are found
- [Menu Actions & Navigation](scripting/ui/layout/structure/menu-actions.md) - what menu items can do
- [Menu Inheritance & Composition](scripting/ui/layout/structure/menu-inheritance.md) - share settings with `extends`
- [Save & Load Screen Configuration](scripting/ui/layout/screens/save-load-screens.md) - slots and previews
- [Settings Screen Configuration](scripting/ui/layout/screens/settings-screen.md) - settings items, sliders and toggles
- [Help Screen Configuration](scripting/ui/layout/screens/help-screen.md) - controls and help text
- [Colors & Theming](scripting/ui/layout/styling/colors-theming.md) - color formats and a consistent palette
- [Fonts & Typography](scripting/ui/layout/styling/fonts-typography.md) - fonts, weights and sizes
- [Assets & Backgrounds](scripting/ui/layout/styling/assets-backgrounds.md) - pictures in menus and layouts
- [Layout Authoring Tools](scripting/ui/layout/tooling/layout-editor-tools.md) - using Layout Studio
- [Validation & Diagnostics](scripting/ui/layout/tooling/validation-diagnostics.md) - messages and how to fix them
- [Custom Layout Scenarios](scripting/ui/layout/tooling/custom-scenarios.md) - unusual layouts
- [Common Layout Recipes](scripting/ui/layout/reference/common-recipes.md) - short pieces to copy
- [Layout DSL Cookbook](scripting/ui/layout/reference/layout-dsl-cookbook.md) - longer examples, checked in the running game
- [Scala DSL Reference](scripting/ui/layout/reference/scala-dsl.md) - create menu files from Scala
- [Production UI Review Checklist](scripting/ui/layout/reference/production-review-checklist.md) - what to check before release

### Language Contract

The binding rules for VNS and JES. Use them when you write tools or need to know what stays compatible.

- [JVN Scripting Language Contract](scripting/spec/README.md) - what the contract covers
- [Language Contract 1](scripting/spec/v1/README.md) - the current version and its status
- [VNS 1 Specification](scripting/spec/v1/vns.md)
- [JES 1 Specification](scripting/spec/v1/jes.md)
- [Language Contract 1 Changelog](scripting/spec/v1/changelog.md)
- [Scripting Compatibility And Deprecation Policy](scripting/spec/compatibility-policy.md) - how the languages may change
- [Scripting Diagnostic Contract](scripting/spec/diagnostics.md) - what error messages must contain

## Runtime

- [JVN Runtime](runtime/README.md) - which runtime page to read
- [Runtime](runtime/core/runtime.md) - start a game, all command line options, and how the first script is found
- [Interop Guide](runtime/core/interop.md) - every command provider that connects stories, scenes, menus and Java
- [Asset Management & Path Resolution](runtime/systems/asset-management.md) - where files are searched
- [Audio System](runtime/systems/audio-system.md) - channels, formats and audio backends
- [Display & Resolution Settings](runtime/systems/display-settings-guide.md) - window size, canvas size and scaling
- [Save System](runtime/systems/save-system.md) - save files, recovery, changed scripts and migration
- [VN Settings Reference](runtime/systems/vn-settings.md) - player settings with defaults and ranges

### Platforms

- [Platform Runtime Status](runtime/platforms/README.md) - where JVN games run today
- [Swing Runtime](runtime/platforms/swing-runtime.md) - a second desktop renderer that only shows JES scenes
- [Web Runtime](runtime/platforms/web-runtime.md) - experiment in the browser; can't run games yet
- [Android Runtime](runtime/platforms/android-runtime.md) - scaffold; can't run games
- [iOS Runtime](runtime/platforms/ios-runtime.md) - scaffold; can't run games

## Project Setup And Release

- [Project Setup And Delivery](project-setup/README.md) - from a new project to a release
- [New Project Wizard](project-setup/onboarding/new-project-wizard.md) - templates and options for a new game
- [Project Structure Conventions](project-setup/onboarding/project-structure.md) - folders, and the keys of `jvn.project`
- [Title Screen and Menu Presentation](project-setup/content/title-screen.md) - `menu.theme`, title music and menu files
- [Text Effects](project-setup/content/text-effects.md) - shake, wave, color and pauses in dialogue
- [Localization Workflow](project-setup/content/localization.md) - translate a game
- [Version Control](project-setup/collaboration/version-control.md) - work on a game with Git

### Build And Release

- [Build And Release Docs](project-setup/release/README.md) - choose a package format
- [Deployment & Packaging](project-setup/release/deployment.md) - release a game step by step, with a checklist
- [Build System](project-setup/release/build-system.md) - every packaging command, property and release profile key
- [Distributing JVN and games](project-setup/release/licensing.md) - what the MPL asks of you, and the optional credit
- [License Acceptance and Receipts](project-setup/release/license-acceptance.md) - optional local records
- [Desktop release checks](project-setup/release/desktop-checks.md) - sign and check the Engine Hub installers, for maintainers

### Release Notes

- [JVN 0.13.0](project-setup/release/whats-new-0.13.0.md) - playtesting, replay and Story Map tracking
- [JVN 0.12.0](project-setup/release/whats-new-0.12.0.md) - recovery, live editing and game distribution
- [JVN 0.11.0](project-setup/release/whats-new-0.11.0.md) - offline editing, recovery drafts and safer save migration
- [JVN 0.10.1](project-setup/release/whats-new-0.10.1.md) - consistent sidebar tools
- [JVN 0.10.0](project-setup/release/whats-new-0.10.0.md) - self-paced tutorial and desktop game packaging
- [JVN 0.9.6](project-setup/release/whats-new-0.9.6.md) - watercolor tutorial menus and continuous music
- [JVN 0.9.5](project-setup/release/whats-new-0.9.5.md) - tutorial title screen and live script examples
- [JVN 0.9.4](project-setup/release/whats-new-0.9.4.md) - visual layouts, script editing and the tutorial
- [JVN 0.9.3](project-setup/release/whats-new-0.9.3.md) - Ginger, choice routing and in-game menus
- [JVN 0.9.2](project-setup/release/whats-new-0.9.2.md) - tutorial selection and graphite workspace colors
- [JVN 0.9.1](project-setup/release/whats-new-0.9.1.md) - Build workspace and launch cache
- [JVN 0.9.0](project-setup/release/whats-new-0.9.0.md) - desktop installers, Run workspace and scene lighting
- [JVN 0.8.0](project-setup/release/whats-new-0.8.0.md) - authoring, asset loading, saves and live reload
- [JVN 0.7.0](project-setup/release/whats-new-0.7.0.md) - licensing, Settings credit and release verification

## Plugins

- [Plugins](plugins/README.md) - what plugins can add, and where they are installed
- [Authoring your first plugin](plugins/authoring.md) - a working plugin with a story command and an editor tool
- [Plugin manifest reference](plugins/manifest.md) - fields, version ranges and capabilities of `jvn-plugin.json`
- [Extension-point reference](plugins/extension-points.md) - commands, tools, importers, listeners, curves and effects
- [Animation Easing Extensions](plugins/animation-extensions.md) - add curves for timelines and Puppeteer
- [Image Effects and Pikupiku](plugins/image-effects.md) - add effects for character images, or use the built-in one
- [Plugin API reference](plugins/api-reference.md) - rules for contexts, threads, nulls and errors
- [Plugin host and lifecycle](plugins/host-reference.md) - how plugins are found, started and stopped
- [Packaging and distribution](plugins/distribution.md) - prepare a plugin for others
- [Compatibility and security](plugins/compatibility-security.md) - what stays stable, and why plugins must be trusted

## Architecture

For people who work on the engine or embed it.

- [JVN Architecture](architecture/README.md) - reading order
- [Overview](architecture/core/overview.md) - the parts of JVN on one page
- [System Architecture](architecture/core/system-architecture.md) - modules, startup, scene stack and data flow
- [Engine lifecycle and frame timing](architecture/core/engine-lifecycle.md) - what happens in each frame
- [2D Engine](architecture/core/2d-engine.md) - entities, camera, rendering and physics
- [Render-API: Graphics Abstraction Layer](architecture/core/render-api.md) - renderers and how to add one
- [Core Physics API](architecture/internals/core-physics-api.md) - use the physics world from Java
- [Performance and Build Footprint](architecture/quality/performance.md) - frame pacing, caches and measuring
- [Debugging & Profiling](architecture/quality/debugging.md) - read the log and narrow down a problem
- [Ren'Py UI Parity Roadmap](architecture/core/ui-parity-roadmap.md) - plans, not current behavior

## Documentation Maintenance

- [Documentation Home](README.md) - the short entry page
- [Documentation Maintenance Guide](MAINTENANCE.md) - how to change these pages
- [May 2026 Documentation Audit](plans/docs-audit-2026-05.md) - historical
- [Editor Icon Inventory, July 2026](plans/editor-icon-inventory-2026-07.md) - historical
