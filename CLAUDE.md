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

## Where to look

**Story rendering** (`modules/fx/src/main/java/com/jvn/fx/vn`): `VnRenderer` coordinates a frame and
delegates to the classes below.

| Change | Start in |
| --- | --- |
| Characters, expression changes | `VnCharacterRenderer`, `VnLayerCrossfade`, `VnSpriteImages` |
| Timeline movement of characters and layers | `VnCharacterLayers`, `VnTimelineProxies` |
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
| Preview / timeline / keyframe panels | `AnimationPreview` / `TimelinePanel` / `KeyframeEditor` |
| Reusable clips | `AnimationClipLibrary`, `PuppeteerClipDialogs` |
| Error messages | `PuppeteerErrorType`, `PuppeteerErrorDialog` |
| Drafts / rigs on disk | `PuppeteerDraftStore` / `PuppeteerRigStore` |
| Window wiring and everything else | `PuppeteerWindow` |

**VNS parsing**: `VnScriptParser` in `core`. **VNS commands at runtime**: `DefaultVnInterop` in `core`,
`RuntimeVnInterop` in `runtime`.

## Very large files

Don't read these whole. Search for the method or field, then read around it, and search for its other
uses before changing shared state.

- `PuppeteerWindow` (about 13,000 lines)
- `EditorApp`, `ImageTintToolView`, `JvnHub` (over 8,000 each)
- `LayeredImageVisualizerView`, `AnimationPreview` (over 4,000 each)
- the root `build.gradle.kts` (over 3,000)

Put new self-contained features in their own class rather than in these files. When splitting one, move a
whole responsibility; don't create pieces that all still depend on the window's fields. Keep moves and
behavior changes in separate commits.

## Shared helpers

Check these before writing a private helper:

- `com.jvn.core.text.TextValues`: blank fallbacks, trimming, parsing booleans and numbers
- `com.jvn.core.math.Scalars`: clamping, interpolation, remapping. `clamp` swaps reversed bounds;
  `clampPreferMin` returns the minimum instead.
- `com.jvn.core.config.ConfigDiagnostics`: wording of config file problems
- `com.jvn.core.vn.LayerTargetNaming`: layer and group names shared by the renderer and editor
- `com.jvn.fx.vn.VnColors`: parsing colors and font weights
- In the editor: `ImageToolSupport`, `LayeredAssetNames`, `IconShapes`, `PuppeteerControls`

Some similar-looking private helpers remain. Compare null, blank, NaN and diagnostic behavior before
replacing one.

## Rules that are easy to miss

- **Languages:** a VNS or JES syntax change also needs valid and malformed tests, editor diagnostics and
  highlighting, VS Code fixtures where relevant, and updates to `docs/scripting/spec`.
- **Saved data:** bump the schema version and migrate old data when a format changes. Tests must never
  use the real user home directory.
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
