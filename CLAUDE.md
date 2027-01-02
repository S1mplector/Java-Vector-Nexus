# Java Vector Nexus (JVN)

A Java 21 / JavaFX engine and editor for visual novels and 2D scenes. Games are written in two languages:
**VNS** (story scripts) and **JES** (interactive scenes and timelines). **Puppeteer** is the editor's
animation timeline tool; its package is `actioneditor`.

[CONTRIBUTING.md](CONTRIBUTING.md) has the full engineering, testing and compatibility rules.
[docs/INDEX.md](docs/INDEX.md) finds documentation by task.

## Commands

On Windows use `.\gradlew.bat` and `.\jvnw.bat`; elsewhere `./gradlew` and `./jvnw`.

| Goal | Command |
| --- | --- |
| Compile every module | `./gradlew compileAll` |
| Run one test class | `./gradlew :editor:test --tests "com.jvn.editor.ui.SomeTest"` |
| Test one module | `./gradlew :fx:test` |
| Compile all, test the engine modules | `./gradlew quickCheck` |
| Full CI checks | `./gradlew ci` |
| Lint docs | `node scripts/doc-lint.mjs --strict` |
| Run the editor / hub | `./gradlew runEditor` / `./gradlew runHub` |

While working, run the narrowest test that covers the change. `quickCheck` tests `core`, `scripting`,
`fx`, `runtime` and `swing`, but not `editor` or `hub`; run `:editor:test` or `:hub:test` for those.

## Modules

Gradle project `:name` is in `modules/name`.

| Module | Contains |
| --- | --- |
| `core` | VNS parser and state, saves, assets, menus, 2D scene model. No JavaFX. |
| `scripting` | JES parser and runtime |
| `render-api` | Renderer contracts. No JavaFX. |
| `fx` | JavaFX rendering of stories, menus and scenes |
| `runtime` | The game player; connects VNS, JES, rendering, audio and plugins |
| `editor` | Editor, launcher and Puppeteer |
| `hub` | Engine Hub desktop app |
| `audio` | Audio integration, including the SiMP3 player in `audio/simp3` |
| `plugin-api`, `plugin-runtime` | Public plugin contracts and their host |
| `swing` | Swing backend |
| `testkit` | Shared test support and benchmarks |
| `android-runtime`, `ios-runtime`, `web-runtime` | Scaffolds, not supported player targets |

`core`, `render-api` and `plugin-api` must not depend on JavaFX or the editor.

`modules/artwork` and `modules/performance` are not Gradle modules. `editor` and `hub` each compile these source
folders as part of their own code.

## Where to look

**Story rendering** (`modules/fx/src/main/java/com/jvn/fx/vn`): `VnRenderer` coordinates a frame and
delegates to the classes below.

| Change | Start in |
| --- | --- |
| Characters, expression changes | `VnCharacterRenderer`, `VnLayerCrossfade`, `VnSpriteImages` |
| Timeline movement of characters and layers | `VnCharacterLayers`, `VnTimelineProxies` |
| Blur, brightness and colors from timelines | `VnTimelineLook`; `EntityColors` and `FxImageAdjustments` are shared with JES scenes |
| Eye focus | `VnEyeFocus` |
| Dialogue boxes, NVL, speech bubbles | `VnDialogueRenderer` |
| Text wrapping, inline styles, text effects | `VnStyledText` |
| Choices | `VnChoiceRenderer` |
| Fonts and colors from UI style and theme | `VnUiAppearance` |
| Transitions, screen flash | `VnTransitionRenderer` |
| Overlay screens and facets | `VnOverlayRenderer` |
| Stage lights | `VnStageLighting` and the other `VnStage*` classes |

**Puppeteer** (`modules/editor/src/main/java/com/jvn/editor/ui/actioneditor`):

| Change | Start in |
| --- | --- |
| Animation data | `AnimationProject`, `EntityTrack`, `Keyframe` |
| JES export / import (must round-trip) | `CodeExporter` / `CodeImporter` |
| Overlapping movements in exported code / position together with pivot | `KeyframeFitter` / `PivotOffsets` |
| Hand edits to exported code (they win over its metadata comments) | `HandEditedTimeline` |
| Preview / timeline / keyframe panels | `AnimationPreview` / `TimelinePanel` / `KeyframeEditor` |
| Timeline: drawing / which rows are shown / zoom and scrolling / text at the mouse | `TimelinePainter` / `TimelineRows` / `TimelineScale` / `TimelineHover` |
| Pose keys, breakdowns, repeats and stepped animation | `MotionMenu`, `MotionTools`, `TimelinePanel` |
| Preview direction and loop timing | `PreviewTransport`, `AnimationProject.playheadAfter` |
| Changing when selected keyframes happen | `KeyframeRetiming`; menu in `KeyframeTimingMenu` |
| Link between a window and its place in a script, applying, going back | `PuppeteerSourceSession`, `PuppeteerScriptLink`; open windows in `PuppeteerSessions` |
| Finding that place after edits / where a new animation may go / start and end of a `timeline` block | `ScriptPositionTracker` / `ScriptInsertionPlace` / `TimelineBlockSyntax` |
| Noticing that the script shows another scene | `SnapshotContents` |
| Reusable clips | `AnimationClipLibrary`, `PuppeteerClipDialogs` |
| Audio cue / event cue dialogs | `PuppeteerAudioCueDialog` / `PuppeteerEventCueDialog` |
| Finding characters, expressions and their images | `PuppeteerExpressionLookup` |
| Expression keyframe dialog | `PuppeteerExpressionKeyframeDialog` |
| Recording to GIF or PNG | `PuppeteerRecordDialog` (dialog), `PuppeteerPreviewRecorder` (capture) |
| Verification findings, confirmation before registering or generating code | `PuppeteerExportReviewDialogs` (dialogs), `PuppeteerVerification` (checks) |
| Error messages | `PuppeteerErrorType`, `PuppeteerErrorDialog` |
| Moving, hiding, saving and restoring panels and toolbars | `DockingWorkspace`; the window's side is `DockingHost` in `PuppeteerWindow` |
| Containers with tabs / floating toolbars / edge bar / docking menus | `DockSlot`, `DockSlots` / `FloatingDocker`, `FloatingDockers` / `DockEdgeBar` / `DockMenus` |
| Workspace presets / saved layouts / compact toolbar sizes | `WorkspacePresets` / `SavedWorkspaces` / `ToolbarDensity` |
| Snapping of floating toolbars | `FloatingDockerSnapping` (geometry), `FloatingDockerSnapLinks` (which move together) |
| Drafts / rigs on disk | `PuppeteerDraftStore` / `PuppeteerRigStore` |
| Scene that opens for a story position | `PuppeteerSnapshotSceneBuilder`; entity names in `PuppeteerSnapshotEntities` |
| Effect of timelines before that position | `PuppeteerSnapshotReplay`, `PuppeteerTimelineBaselines` |
| Which timeline opens, and importing it | `PuppeteerTimelineImports`; `EditorApp.launchPuppeteerFromLauncher` connects them |
| Undo of drags in the preview | `TransformSnapshots`; the callbacks are set in the `PuppeteerWindow` constructor |
| Pivot changes that keep things in place | `GroupPivotEdits` |
| Reading, setting and restoring values of scene entities | `PuppeteerEntityValues` |
| Image paths and sizes in the preview | `PuppeteerAssetFiles` |
| Sidebar cards and fields / saved dock lists | `PuppeteerSidebarControls` / `DockLayoutFormat` |
| Window wiring and everything else | `PuppeteerWindow` |

**Scene Lighting Studio** (`modules/editor/src/main/java/com/jvn/editor/ui`):

| Change | Start in |
| --- | --- |
| Lights, tint zones, shadow casters | `SceneLight`, `TintZone`, `SceneOccluder` |
| Size of the lit character's picture, and when it is cached | `LightingRaster` |
| Pixels of the lit character, in the studio and the game | `VnStageLightingSupport` in `fx` |
| Saved state, `.tintsetup` and `.stagepreset` files | `LightingSetupFormat` (lists), `LightingValues` (single values) |
| Outlines drawn by hand | `ScenePolygons` |
| Light handles and beams in the viewport | `LightGuidePainter` |
| Finding charpresets, searching image tags | `LightingAssetTags` |
| Controls and everything else | `ImageTintToolView` |

**Layered Image Visualizer** (`modules/editor/src/main/java/com/jvn/editor/ui`):

| Change | Start in |
| --- | --- |
| Finding image sets, guessing groups and labels from file names | `LayeredImageCatalog` (`LayeredSet`, `LayerOption`) |
| What is selected at first | `LayeredSetDefaults` |
| Generated `@charpreset` and `[show]` lines | `LayeredSnippets` |
| Combo boxes with a search field | `SearchableComboPopup` |
| Controls and everything else | `LayeredImageVisualizerView` |

**Shared by the image tools** (Image Attributes, Layered Image Visualizer, Scene Lighting Studio; same folder):

| Change | Start in |
| --- | --- |
| Export folder, its dialogs, writing PNG and text files | `ImageExportFolder` |
| Next/previous image, typed attributes, group filter | `LayerChoices` |
| Shortforms | `ShortformPicker` |
| Saved state, state keys, image file types | `ImageToolSupport` |

Image Attributes guesses groups from file names with its own rules and aliases, which differ from `LayeredImageCatalog`.
`ImageToolsFxTest` uses the controls of all three tools.

**Editor startup** (`modules/editor/src/main/java/com/jvn/editor`): checks behind the splash screen are in
`StartupHealthCheckTask`, panels that are switched off in `MaintenancePanels`, the rest in `EditorApp`.

**Engine Hub** (`modules/hub/src/main/java/com/jvn/hub`):

| Change | Start in |
| --- | --- |
| Git work of an engine update: checks, cleanup, recovery | `EngineCheckout`, `UpdatePreflight` |
| Text about an update's result or failure | `EngineUpdateReport` |
| Explaining why a launched process failed | `ProcessFailureText` |
| Running command line programs | `HubCommands` |
| Colors / scale, fonts and icon sizes | `HubTheme` / `HubUiScale` |
| Buttons / menus and tooltips / combo boxes, spinners, scroll bars | `HubButtons` / `HubMenus` / `HubInputs` |
| Progress panel and step list | `HubActivityWidgets` |
| Boxes with values below the performance graph | `HubMetricChip` |
| Dialogs, actions and everything else | `JvnHub` |

**Game menus** (`modules/core/src/main/java/com/jvn/core/menu`): what all menus share, such as quitting, starting a
story and opening another menu, is in `MenuNavigation`. Each `*MenuScene` and `SettingsScene` keeps only its own rules.

**VNS parsing**: `VnScriptParser` in `core`. The game opens included scripts with `VnScenarioLoader`; the editor and
project checks use `ProjectScripts`, which must find the same files. **VNS commands at runtime**: `DefaultVnInterop` in `core`,
`RuntimeVnInterop` in `runtime`.

## Very large files

Don't read these whole. Search for the method or field, then read around it, and search for its other
uses before changing shared state.

- `PuppeteerWindow` (about 8,000 lines)
- `EditorApp`, `ImageTintToolView`, `JvnHub` (about 6,000 to 7,000 each)
- `LayeredImageVisualizerView`, `AnimationPreview` (about 4,000 each)
- the root `build.gradle.kts` (over 3,000)

Put new self-contained features in their own class rather than in these files. When splitting one, move a
whole responsibility; don't create pieces that all still depend on the window's fields. Keep moves and
behavior changes in separate commits.

## Keep improving this file

When you learn something that would help a future session work faster or avoid a mistake here, add it to this
file without being asked. Good candidates are behavior that is easy to misread, a file that was hard to find,
and a check or command that saves time.

- Add only what you have confirmed, and what isn't obvious from the code or already in the docs.
- Keep it short and put it in the section where a session would look. Correct or remove entries that are out
  of date.
- Commit it with the related change, or on a `docs/...` branch, and mention it to the user.

## Rules for new code

- **Javadoc:** every new class needs thorough Javadoc on the class and on its methods. This includes classes made by splitting
  an existing one. The class description of `JvnHub` and its `guardedRun` show the style, and `com.jvn.fx.vn` is documented
  this way throughout.
  - On a class, say what it is responsible for, how it works with its neighbors, how to use it, and its limits, such as threads,
    caches and lifetime.
  - On a method, say what happens in each case, including fallbacks, `null`, units, ranges and side effects, and why where that
    isn't obvious. Add `@param`, `@return` and `@throws` where they say more than the name does.
  - One-liners that repeat the name, such as "Returns the volume of music", are not enough unless there is nothing more to say.
    When you change a class that only has those, improve them. Check every statement against the code.
  - Don't write it for code that still has to be split or cleaned up, such as the files under "Very large files" and methods
    that do several things. Document the pieces once they are split.
- **SOLID:** all new code must follow the SOLID principles. Give a class one responsibility, pass in what it depends
  on, keep interfaces small, and extend behavior without editing unrelated code.
- **Design patterns:** use one when it fits the problem and makes the code simpler to change. Don't add one for its
  own sake.

## Refactoring priorities

1. **First, make the code easier for AI sessions to work with.** A session should be able to find the right
   file by its name or the tables above, understand it without reading the rest of a large class, and check
   a change with a narrow test. Prefer focused classes, specific names that are easy to search for, explicit
   inputs instead of shared window fields, and tests for each piece that is moved.
2. **Second, make it easier for people to read.** When the two conflict, the first priority wins.

Neither is a reason to change behavior.

## Shared helpers

Check these before writing a private helper:

- `com.jvn.core.text.TextValues`: blank fallbacks, trimming, parsing booleans and numbers, escapes in quoted text
- `com.jvn.core.text.TextCharacters`: cutting a text without splitting an emoji or another character of several `char`s
- `com.jvn.core.math.Scalars`: clamping, interpolation, remapping. `clamp` swaps reversed bounds;
  `clampPreferMin` returns the minimum instead.
- `com.jvn.core.config.ConfigDiagnostics`: wording of config file problems
- `com.jvn.core.io.PropertiesFiles`: `keepUnreadableCopy` before a file that couldn't be read is replaced. If it returns
  false, don't save over the file.
- `com.jvn.core.vn.LayerTargetNaming`: layer and group names shared by the renderer and editor
- `com.jvn.fx.vn.VnColors`: parsing colors and font weights. Menu colors use `com.jvn.fx.menu.MenuColors`, which reads 8 digits as
  `#AARRGGBB` instead of `#RRGGBBAA`.
- `com.jvn.fx.ui.CanvasClips`: clipping on a canvas. Plain `gc.clip()` can make what is drawn inside it almost
  invisible after something faint was drawn.
- `com.jvn.fx.image.RecentMisses`: not searching for a missing image again on every frame
- `com.jvn.editor.ui.EditorFiles`: saving text and properties files so that an interrupted save keeps the old contents
- `com.jvn.editor.ui.MouseReadout`: text that follows the mouse over a graph. An installed `Tooltip` stays where it first
  appeared. Handle `MOUSE_DRAGGED` too, because `MOUSE_MOVED` isn't sent while a button is held.
- `com.jvn.editor.ui.ByteSizes`: file sizes and memory as text, exact or rounded
- `com.jvn.editor.GradleProperties`: values from a workspace's `gradle.properties`. The Hub has its own reader, because it
  can't depend on the editor or `core`.
- `com.jvn.editor.ui.actioneditor.NumberFields`: parsing numbers typed into Puppeteer fields
- In code editors: `EditorSearchPanel` (find bar and its shortcuts), `CodeEditorStatusBar`, `StyledRange` (highlighting),
  `ScriptLine` (lines and their offsets)
- For the editor and the launcher: `StartupSupport`, `RuntimeLaunchArguments` (options for starting a game)
- Elsewhere in the editor: `ImageToolSupport`, `LayeredAssetNames`, `IconShapes`, `IconButtonGlow`, `PuppeteerControls`

Some similar-looking private helpers remain. Compare null, blank, NaN and diagnostic behavior before
replacing one.

## Lessons from earlier sessions

- **Step indexes of a script change with every edit.** A save may only store one if `VnSaveManager.applyToState` passes it
  through `ScriptRelocation`. The values of `ScriptOutline` are part of the save format.
- **To find who is on stage at many lines of a script,** use `PuppeteerLauncherPanel.VisibleCharacterScan`.
  Each `resolveSnapshot` call reads the script from the top, and a command can use a declaration that comes
  after it, so its results can't simply be continued from line to line.
- **Aids for developers in the game window must check `PackagedGame.isRunning()`.** Portable and bundled packages start
  `JvnApp` with scripts from `build.gradle.kts`; only native ones go through `GamePackageLauncher`. Both must set it.
- **A new `Localization.t` key needs an English text** in `modules/runtime/src/main/resources/game/strings/en.properties`.
  `EngineTextsTest` checks this.
- **Event cues play differently in stories and JES scenes.** A VNS story uses the names of expressions and
  backgrounds and ignores a cue's `path` and `layers`. A JES scene puts `path` on the sprite named by
  `target`. The game's side is `RuntimeVnInterop.onEventCue`; the preview must match it.
- **After changing how a timeline is exported, previewed or played,** run `PuppeteerTimelinePlaybackFxTest` (values, every easing)
  and `PuppeteerStoryPictureFxTest` (pixels of a story). They compare the game with Puppeteer. Tests named `...Still...` hold the
  known differences and fail once one is fixed.
- **What a timeline does to a whole character is drawn from `VnState`** (`VnTimelineEffects`, `TimelineTransform`), because the
  game gives characters other timeline entities than the editor does. Single layers and groups are drawn from the entities in
  `VnCharacterSceneAccessor`.
- **The studio and the game light characters with the same code,** `VnStageLightingSupport.shadeCharacter`. A new setting of a light
  or zone must also be saved by `LightingSetupFormat` and read by `VnStagePresetLoader`. Add it to `StageLightingComparisonFxTest`,
  which compares the studio with the saved and loaded settings.
- **In the timeline code read by `TimelineDataParser`, only `wait` moves the time on.** Actions without a `wait`
  between them start together. In a JES scene, `JesScene2D` runs them one after another.
- **JES timeline steps share the time of a frame.** `JesScene2D.processAction` returns the time a step leaves for the next one,
  or `RUNNING`. A new kind of step must do the same, or timelines run late. `JesTimelineTimingTest` checks this.
- **To jump to a label from a story command,** use `VnScene.moveToLabel` and advance if it returns false. A command that
  returns `stay` after a failed jump runs again and again.
- **To start or stop music in a story,** use `VnScene.playMusic` and `stopMusic`, not the `AudioFacade`. They
  remember the track, so that a save can bring it back, and end a running fade-out.
- **`JesScene2D.setActionHandler` replaces registered calls for key bindings.** Give a scene a more specific handler,
  such as `setAudioHandler`, instead of setting it in the game.
- **After changing how animations are exported or imported,** run `TimelineRoundTripPropertyTest` once with `SEEDS` at 1500
  (about 3 minutes). It plays, exports and imports random animations. Add each bug's smallest case to
  `TimelineExportFidelityTest`.
- **Changing what `CodeExporter` writes makes older code look hand-edited.** `HandEditedTimeline` compares code with a fresh
  export of its metadata, and a difference replaces keyframes. Keep the old output as another `CodeExporter.Format`, which it
  also compares with.
- **After changing how an animation is linked to a script,** run `PuppeteerScriptLinkPropertyTest`, once with `CASES` at
  200000 (about 100 seconds). If a place isn't certain, the link must refuse instead of guessing.
- **Test docking through `DockingTestWindow`.** Its `changes()` lists what differs from the default layout. Only explicitly docked
  tools appear in the toolbar row. Check its visibility and contents as well as the saved order.
- **When changing how the timeline is drawn,** compare pictures of its canvas from before and after. Clicking a lane changes
  which lanes are shown, so set the selection again before each simulated click.
- **Before moving code out of `PuppeteerWindow`,** write tests that go through the window and pass them on the
  old code. `PuppeteerCueDialogsFxTest` shows how to drive its dialogs through `overlayDialog`.
- **Tests that edit a project in a `PuppeteerWindow` must close it with `PuppeteerWindows.closeWithoutSaving`.** After an
  edit, a plain `close()` leaves the draft thread running, which keeps the window in memory.
- **Listeners on static JavaFX properties must be weak.** The property outlives every window, so a plain listener keeps its
  closed window in memory. Use `WeakChangeListener` with the listener in a field, as in `CompositionGuideOverlay`.
- **Menu scene getters run on every frame,** because `MenuRenderer` calls them while drawing. Read files in `refresh()`, not in
  a getter.
- **Test save and load menus with the built-in profile and with the guided tutorial's.** The tutorial's `save.menu` and
  `load.menu` show a picture in every row, while the built-in menus show only the selected save's picture.
- **`Font.font` returns a new object on each call.** Don't use fonts as identity keys. Compare them with `equals` and limit the
  size of the cache, as `FxTextMetrics` does.
- **To find the scene position under the mouse,** use `(screen + camera) / zoom`, because `Scene2DBase.render` moves by the
  camera before it zooms. `Camera2D.screenToWorldX` computes `screen / zoom + camera`, which differs when zoomed.
- **The Hub keeps its own copy of the plugin API version and capabilities** in
  `HubPluginManagerDialog.HubPluginBundleVerifier`, because it can't depend on the plugin modules. Update it with them;
  `HubPluginManagerDialogTest` compares them.
- **JGit can keep a file of a local folder remote open** after the repository is closed, and Windows then refuses to delete it.
  Call `closePackFiles()` in a `finally` block of each new `GitVcsService` operation that contacts a remote.
- **In safe mode the editor runs with default preferences.** Save changes made outside Editor Settings with
  `EditorPreferencesSession.saveAutomatically`, not with the store, or the defaults replace what the user saved.
- **A `ComboBox` reports a selection made in code only once it has a skin.** In an FX test, put it in a scene and call
  `applyCss()` before relying on its `onAction`.
- **On Windows, `start some.bat` leaves a terminal window open,** because it runs batch files with `cmd /K`. Start them with
  `cmd /c`, or hidden as `scripts/start-app.ps1` does. In PowerShell 5.1 with `$ErrorActionPreference = "Stop"`, redirecting
  a program's `2>&1` turns its first warning into an exception.
- **Failing tests for a class that no longer exists** come from stale compiled files. Run
  `./gradlew :editor:cleanCompileTestJava`.

## Rules that are easy to miss

- **Languages:** a VNS or JES syntax change also needs valid and malformed tests, editor diagnostics and
  highlighting, VS Code fixtures where relevant, and updates to `docs/scripting/spec`.
- **Saved data:** bump the schema version and migrate old data when a format changes. Tests must never
  use the real user home directory. Gradle gives each test run an empty `user.home`, but not its own credential
  store, clipboard or Java `Preferences`: pass a test name or a stand-in for those.
- **Keywords:** compare with `toLowerCase(Locale.ROOT)`. Without it, words containing "i" break on Turkish computers.
- **Numbers in files:** write and parse them independently of the computer's locale, always with a decimal
  point.
- **Errors:** don't swallow failures, especially ones that can lose work. Log with SLF4J.
- **JavaFX tests:** use `@ExtendWith(FxToolkitExtension.class)` and run UI code in `FxToolkit.runFx`. Both
  are in the `fx` test fixtures. Name these classes `*FxTest`.
- **Bug fixes** need a regression test.
- **Docs:** update them in the same change when behavior, commands or public names change. Don't edit
  `generated-*.md` by hand.

## Git

- `stable` is the integration branch and the usual pull request target, not `main`.
- Use topic branches such as `fix/...`, `feat/...`, `refactor/...` or `docs/...`.
- Commit subjects look like `fix: keep timeline movement during expression fades`.
- The working tree may hold unrelated work in progress. Don't revert it or include it in your commit.
- Stage files by name. Never use `git add .` or `git add -A`.

## Working in parallel

Several Claude sessions may work on this repository at once.

1. **Use your own worktree.** Make changes in a separate worktree, on a topic branch created from `stable`:
   `git worktree add .claude/worktrees/<name> -b <branch> stable`. Never switch branches, stash, reset or
   clean in a folder that another session uses.
2. **Leave the main project folder to the user.** It stays on `stable` and is used only for merges, and only
   when it is clean.
3. **One session per area.** Before starting, run `git worktree list` and compare the other branches with
   `stable`. If you need a file that another branch is changing, message that session first, or ask the
   user if you can't. Only one session at a time works in a very large file.
4. **Merge only with the user's approval,** one branch at a time. First bring the latest `stable` into your
   branch and run the affected modules' tests there.
5. **Clean up only what is yours.** Don't remove worktrees or branches that another session created.
6. **Keep this file correct.** If your change makes it wrong, such as by splitting a class listed here,
   update it in the same branch. If another session is already editing it, send that session the change
   instead.
