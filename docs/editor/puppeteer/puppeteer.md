# Puppeteer — Animation Timeline Editor

Puppeteer is JVN's visual keyframe animation editor. You place keyframes on a timeline, watch the result on the stage, and
write it back into the story script or into a reusable JES file. It saves you from writing timeline code by hand.

This page explains how Puppeteer is built and how its timelines reach the game. Start with the
[annotated Puppeteer tour](puppeteer-tour.md) or look up a command in the
[Puppeteer Editor Guide](puppeteer-editor-guide.md).

```mermaid
flowchart LR
  accTitle: Puppeteer authoring round trip
  accDescr: Import scene context, edit tracks and keyframes, preview the result, apply it to the script or register a file, and play it in VNS or JES.
  Scene["Scene and stage context"] --> Import["Launch / import"]
  Import --> Edit["Tracks, keyframes, easing"]
  Edit --> Preview["Preview and scrub"]
  Preview --> Edit
  Preview --> Export["Apply or register"]
  Export --> Runtime["Play in VNS or JES"]
  Runtime --> Edit
```

## Which Page To Read

| You want to | Read |
|---|---|
| Animate something, or look up a button, panel or shortcut | [Puppeteer Editor Guide](puppeteer-editor-guide.md) |
| Read or write the timeline code | [Puppeteer JES DSL Reference](puppeteer-jes-dsl.md) |
| Reuse parameterized pieces of timeline code | [Puppeteer Motifs](puppeteer-motifs.md) |
| Write timelines without Puppeteer | [Hand-Coding Timelines](../../scripting/timeline/animation/timeline-hand-coding.md) |
| Play a timeline from a story | [VNS Interop](../../scripting/vns/integration/vns-interop.md) |
| Change Puppeteer's code | This page, then [Puppeteer UI Implementation Notes](../core/action-editor-design.md) |

---

## JES and VNS — The Two Scripting Layers

**VNS** tells the story: who speaks, who is on stage, which background is shown and which choices the player has. It places
characters at named positions such as `left` and `center`.

**JES** describes a 2D scene: entities, their properties, input, physics and timelines.

The two players share action names but interpret timing and coordinates differently. In a story, the timeline moves characters and their layers. Camera keys require a JES scene. This example starts a registered entrance and immediately advances to the next story line.

```vns
[show hero left neutral]
[call jes_timeline hero_entrance]
```

In a JES scene the animation belongs to the scene. Write `timeline {` without a name. Here the sprite slides in and fades up together.

```jes
scene "BattleIntro" {
  entity "hero" {
    component Sprite2D { image: "sprites/hero.png" x: -200 y: 400 w: 128 h: 256 alpha: 0 }
  }

  timeline {
    parallel {
      move "hero" { x: 200 dur: 500 easing: ease_out_cubic }
      fade "hero" { alpha: 1 dur: 500 }
    }
  }
}
```

Three differences matter when you move code between them:

| | VNS story | JES scene |
|---|---|---|
| Position in `move` | Offset from where the story placed the character | Position in the scene |
| Actions without `wait` between them | Start together | Run one after another, unless they are in a `parallel` block |
| Player | `TimelineRunner` in `core` | `JesScene2D` in `scripting` |

---

## How a Timeline Gets From the Script to the Game

1. **Resolve the scene.** `PuppeteerLauncherPanel.resolveProjectSnapshot` reads the script and its includes up to a line. The
   result, a `SceneSnapshot`, holds the background, the characters with their position and expression, the stage preset,
   and the timelines that come before.
2. **Build it.** `PuppeteerSnapshotSceneBuilder` turns the snapshot into a `JesScene2D`. Sizes and places come from the
   project's UI style or the runtime's defaults. Every layer of a character becomes its own sprite.
3. **Replay what came before.** `PuppeteerSnapshotReplay` applies the last frame of each earlier timeline, so that
   characters stand where the story left them.
4. **Import.** To edit an existing animation, `PuppeteerTimelineImports` loads it and `CodeImporter` turns the code into an
   `AnimationProject`. `PuppeteerTimelineBaselines` converts story offsets to positions in the scene.
5. **Edit.** `PuppeteerWindow` connects the panels that change the project.
6. **Export.** `CodeExporter` writes JES timeline code. Comments in it keep what the timeline itself can't express.
7. **Write it back.** `PuppeteerSourceSession` puts the code into the script, or the window saves it as
   `scripts/timelines/<name>.jes`.
8. **Play.** `DefaultVnInterop` reads the code with `TimelineDataParser` and plays it with a `TimelineRunner`.

### VNS Snapshot Resolution

The launcher doesn't run the story. It reads the script from the top, in order, and recognizes declarations
(`@background`, `@character`, `@charimg`, `@charlayer`, `@chargroup`, `@charpreset`, `@displaypreset`, `@position`,
`@stagepreset`, `@group`), includes, labels, and the commands that change the stage (`[bg]`, `[show]`, `[hide]`, `[stage]`,
character commands and timelines). It also uses unsaved text from open tabs.

Choices, conditions and jumps can lead to another scene in the game. The launcher then shows a warning. To animate the
scene of a certain route, see [From a VNS File](puppeteer-editor-guide.md#from-a-vns-file-recommended).

### Keeping the Place in the Script

A Puppeteer window stays linked to one place in one script, although the script can change in the meantime:

- `PuppeteerScriptLink` holds the place. With the first apply it writes a `# @jvn-puppeteer-id` comment above the animation
  and follows that comment from then on.
- `ScriptPositionTracker` finds the place before there is such a comment. It compares the old and the new script, and gives no
  answer if the text leaves any doubt. Applying is then refused, so that no other animation is overwritten.
- `ScriptInsertionPlace` chooses the line for a new animation. It never splits lines that belong together and never goes
  above `@scenario`.
- `PuppeteerSessions` knows all linked windows. Opening the same animation again brings its window to the front.
- `SnapshotContents` reduces a scene to what can be seen. When it differs from what the window shows, **Scene changed ·
  Refresh** appears.

### Stage Context Preservation

If a `[stage ...]` preset is active, Puppeteer stores its ID, file and tags and the number of lights, occluders and response zones.
The export keeps them in a comment:

```jes
// @jvn-puppeteer-stage id=sunset_park source=config%2Fstage%2Fsunset_park.stagepreset bg=park_day subject=hero lights=3 occluders=1 zones=4
```

---

## Registration and Playback

**Save & Register** checks the timeline, writes `scripts/timelines/<name>.jes` and puts the result into the `TimelineRegistry`, so
that the editor's story preview can play it at once. It registers what the game will read from the exported code, not the editor's
own model.

The game doesn't need this registration. `[call jes_timeline <name>]` looks in the `TimelineRegistry` first and then loads the
file from the project's scripts.

| Command | Waits for the end |
|---|---|
| `[call jes_timeline name]` or `@external jes_timeline name` | No, unless you add `wait` |
| `timeline { ... }` in the script | Yes, unless you write `async` or `nowait` before the opening brace |

Both can play further timelines afterwards with `then name`. See
[VNS Interop](../../scripting/vns/integration/vns-interop.md) for all options.

### Match an animation to the dialogue

Register the entrance and exit as separate files if several scripts reuse them. Here the player sees the entrance finish before the first line. The hero begins leaning closer as the second line appears.

```vns
[show hero left neutral]
[call jes_timeline hero_entrance wait]
hero: I found the key.
timeline async {
  scale "hero" { sx: 1.15 sy: 1.15 dur: 600 easing: ease_out_quad }
}
hero: Look at the engraving.
[call jes_timeline hero_exit wait]
[hide hero]
```

A fast click can advance past that second line while the hero is still moving. For a shot that must finish first, remove `async` and put the line after the block. A `[wait 600]` after a blocking animation adds a second pause.

### TimelineRunner Execution Model

On each frame, `VnState.updateTimelineRunners(deltaMs)` updates all running timelines. A `TimelineRunner`:

1. moves its time on, and starts over at the end if the timeline loops,
2. sends the audio and event cues that were passed,
3. sets each animated property to its value at the new time.

Several timelines can run at once. If two of them animate the same property of the same entity, the last one to write wins.

#### Property Preservation

Only properties with keyframes are changed. A timeline that moves a character along X leaves Y as it is. After the end,
everything stays at its last value.

#### Alpha, Pivot and Visibility

- Alpha works on sprites, characters, labels and panels. Other entities ignore it.
- Pivots are limited to 0 through 1.
- An entity is visible from a visibility of 0.5.

#### Camera Track

Camera keyframes belong to a track called `__camera__`, which Puppeteer shows as **Runtime Camera / Frame**. Depth of field is on the
same track, but exported as `property` actions.

#### Audio Cue Timing

A cue is sent when the time passes it, and a cue at 0 ms with the first update. A looping timeline sends its cues again in every
round. Event cues follow the same rules.

---

## Entity Name Resolution

A timeline finds what it moves by name. A name that doesn't match anything has no effect or is reported as an error.

### VNS Launch

When Puppeteer is launched from a VNS file, entity names come from the VNS character IDs:

| VNS Declaration | Puppeteer Entity Name |
|-----------------|----------------------|
| `@character hero "Hero"` + `[show hero center]` | `"hero"` |
| `@background park assets/bg/park.png` + `[bg park]` | `"bg_park"`, also available as `"bg_current"` |
| `@chargroup hero head ...` + `[show hero center neutral]` | `"hero_head"` group target |
| `@charlayer hero eyes_neutral ...` + `[show hero center neutral]` | `"hero_eyes_neutral"` layer target |

Layered character launches also create expression-specific aliases:

| Alias | Meaning |
|-------|---------|
| `hero_head` | Stable group alias, good for animation that should survive expression swaps. |
| `hero_neutral_head` | Expression-specific group alias. |
| `hero_eyes_neutral` | Stable layer alias. |
| `hero_neutral_eyes_neutral` | Expression-specific layer alias. |

Group transforms are applied before individual layer transforms. This lets authors animate broad motion on `hero_head` while keeping small corrections on `hero_eyes_neutral` or `hero_mouth_smile`.

Puppeteer uses the stable `hero_<layer>` name as the canonical exported track. The expression-specific form remains an alias for importing older timelines. A stable layer target follows that exact layer when it is reused by another expression and transfers to a uniquely inferred same-lane replacement. Use an `@chargroup` when several variants should share one explicit semantic target or naming is ambiguous.

### JES Launch

Puppeteer uses the names of the scene's entities as they are:

```jes
entity "player_sprite" { ... }
```

This one is called `player_sprite` in Puppeteer.

### Inline VNS Timelines

Use the character IDs from `[show]`:

```vns
[show hero center happy]
[show villain right angry]

timeline {
  move "hero" { x: 500 dur: 400 }
  move "villain" { x: 800 dur: 400 }
}
```

For declared layered characters, a timeline may intentionally target a layer or group absent from the current `[show]` composition. The engine pre-arms that proxy and the editor reports a warning so the delayed effect is explicit. When a later expression substitutes a conventionally named variant such as `body_default` → `body_no_limbs` or `arm_front_default` → `arm_front_holding_wrist`, the renderer infers the shared anatomical lane and carries the transform without requiring an `@chargroup`. An explicit group remains available when naming is ambiguous or a project wants to override the inferred lane.

Large rigs can keep that override concise. `@chargroup john body_orientation $body_* | $neck_* | $arm_front_* | $arm_behind_*` expands all matching declared layers, and Puppeteer exports the expression-independent `john_body_orientation` target as the canonical group track. Expression-qualified group names remain import aliases for older timelines.

### Contextual timeline diagnostics

The main VNS diagnostics pass and VN runtime share the same composition-aware timeline validator. The editor annotates the quoted target before preview; runtime turns blocking findings into the full-screen **Puppeteer Timeline Diagnostics** overlay and does not create a timeline runner or proxy.

| Diagnostic | Result | Suggested correction |
|------------|--------|----------------------|
| Character is not currently shown | Playback blocked | Move the timeline after the relevant `[show]` |
| Declared layer is absent from the active composition | Warning; transform is pre-armed | Keep it when intentional, or move the timeline after `[show]` to preview it immediately |
| Declared group has no visible member | Warning; transform is pre-armed | Keep it when intentional, or show a member first |
| Expression-qualified alias belongs to another composition | Compatibility warning | Prefer the stable `character_layer` or `character_group` name |
| Character-prefixed target matches no declared layer/group | Playback blocked | Correct the spelling or declare the intended group |
| Expression-specific target is valid now | Warning | Prefer the stable target if the animation should survive expression changes |
| Exact layer has replacement variants | Advisory | The renderer infers a unique anatomical lane; use `@chargroup` only to resolve ambiguity or override it |
| Layer disappears in another expression | Warning | Its state persists and follows a uniquely inferred replacement; reset it when that persistence is unwanted |
| Non-zero animation ends within one 60 Hz frame | Warning | Use more than `17ms` for visible interpolation, or `0ms` for an intentional cut |

Blocking validation also applies between chained timelines. If a later chain member becomes invalid after an event or expression change, the chain stops safely and releases a waiting VNS call instead of creating dormant state or deadlocking playback.

---

## Export and Code Generation

`CodeExporter` collects the actions of all tracks and cues, sorts them by time, and writes a `wait` between different times. Actions
that start together go into a `parallel` block. X and Y share one action if they change in the same way, and so do both axes of scale
and pivot.

Groups, constraints and orbit anchors don't exist in the game. Their movement is calculated into the entities they affect. Where one
easing can't describe the combined movement, `KeyframeFitter` divides it into short linear actions. `PivotOffsets` converts positions
of tracks that have keyframes for both position and pivot.

`CodeImporter` reverses this with the help of the comments. If someone edited the code itself, `HandEditedTimeline` finds the
edited properties by comparing the code with a fresh export, and takes their keyframes from the code.

See the [JES DSL Reference](puppeteer-jes-dsl.md#export-modes) for the export modes and the exact output.

---

## Troubleshooting

### Animation doesn't play

| Symptom | Cause | Fix |
|---------|-------|-----|
| Message `jes_timeline: not found` | No `scripts/timelines/<name>.jes`, or another name | Register the timeline in Puppeteer, or correct the name |
| Registration is blocked | A check found an error | Read the report and fix the error. See [Timeline Diagnostics](puppeteer-editor-guide.md#timeline-diagnostics) |
| **Puppeteer Timeline Diagnostics** covers the game | The timeline names a character that isn't shown, or a layer that doesn't exist | Move the timeline after the `[show]`, or correct the name |
| Nothing moves | The names don't match | Compare them with [Entity Name Resolution](#entity-name-resolution) |
| Message `inline timeline: empty block` | The block has no content | Add an action or remove the block |

### Animation looks wrong

| Symptom | Cause | Fix |
|---------|-------|-----|
| An entity jumps to its start | The timeline has no starting value | Add an action without `dur` at the beginning |
| Jitter | Two timelines animate the same property | Don't let them overlap |
| The animation jumps to its end | It is shorter than one frame | Durations are in milliseconds. Use more than `17` |
| The story waits too long | `[wait]` after an inline timeline | Remove it. Inline timelines already wait |
| Alpha has no effect | The entity isn't a sprite, character, label or panel | Use `visible`, or animate another entity |

### Puppeteer editor issues

| Symptom | Cause | Fix |
|---------|-------|-----|
| Images are missing | The path isn't in the project | Correct the declaration. The launcher links to it |
| Characters are in the wrong place | The script changed | Choose **Refresh Scene** |
| `K` does nothing | Nothing is selected | Click an entity on the stage or in **Entities** |
| A reopened timeline has no characters | It was opened without a scene | Open it from a line of the script |

### Show characters before you animate them

```vns
# Wrong: hero isn't on stage yet
[call jes_timeline hero_entrance]
[show hero center]

# Right
[show hero center]
[call jes_timeline hero_entrance]
```

---

## Performance Notes

- Puppeteer shares character-group rest bounds across all layer tracks within each preview frame. The cache ends with that frame, so edits to keyframes, membership, and sprite bounds are reflected on the next evaluation.
- Scene import reads image dimensions from metadata, without decoding full PNG/JPEG pixel buffers. A bounded cache checks file size and modification time before reusing dimensions. Formats without an ImageIO reader retain the JavaFX fallback.
- `PuppeteerGroupFrameBench` compares the same nested-rig transform evaluator with and without frame caching. On the development Mac, 32 layers measured approximately 54 → 6 microseconds; 128 layers measured 2.18 → 0.037 milliseconds. These are CPU transform timings, not total rendering time or FPS guarantees.
- GPU effects, image sizes, onion skins, and interpolation ghosts still contribute to total preview cost. Evaluate performance on the target machine with the intended scene and preview options.

---

## File Map

Class names without a folder are in `modules/editor/src/main/java/com/jvn/editor/ui/actioneditor`. Each class describes itself in its
Javadoc.

| Task | Classes |
|---|---|
| Window and wiring | `PuppeteerWindow`, `PuppeteerControls`, `PuppeteerSidebarControls` |
| Animation data | `AnimationProject`, `EntityTrack`, `EntityGroup`, `Keyframe`, `PropertyType`, `AudioCue`, `EditorEventCue`, `Constraint`, `Anchor` |
| Undo | `PuppeteerCommand`, `KeyframeEdits` |
| Stage | `AnimationPreview`, `EntitySelector`, `AnchorEditor`, `GroupPivotEdits`, `PoseDraft` |
| Timeline panel: input | `TimelinePanel`, `KeyframeSelectionModel`, `GraphEditorPanel` |
| Timeline panel: drawing | `TimelinePainter`, `TimelineRows`, `TimelineRow`, `TimelineScale`, `TimelineHover` |
| Changing when keyframes happen | `KeyframeTimingMenu`, `KeyframeRetiming`, `ReversedCurves` |
| Easing | `KeyframeEditor`, `EasingCurveEditor`, `EasingPickerModel`, `PuppeteerEasingCatalog`, `PuppeteerEasingPresetStore` |
| Panels and floating toolbars | `DockingWorkspace` (moves everything), `DockSlots` and `DockSlot` (containers for panels), `FloatingDockers` and `FloatingDocker` (floating toolbars), `DockEdgeBar`, `DockMenus` |
| Saved layouts | `WorkspacePresets`, `SavedWorkspaces`, `PuppeteerWorkspacePrefs`, `DockLayoutFormat` |
| Scene of a story position | `PuppeteerLauncherPanel` in `editor/ui`, `PuppeteerSnapshotSceneBuilder`, `PuppeteerSnapshotReplay`, `PuppeteerSnapshotEntities` |
| Link to the script | `PuppeteerSourceSession`, `PuppeteerSessions`, `PuppeteerScriptLink`, `ScriptPositionTracker`, `ScriptInsertionPlace`, `SnapshotContents` |
| Export and import | `CodeExporter`, `KeyframeFitter`, `PivotOffsets`, `CodeImporter`, `HandEditedTimeline`, `PuppeteerTimelineImports`, `PuppeteerTimelineBaselines` |
| Checks | `TimelineDiagnostic`, `PuppeteerVerification`, `PuppeteerExportReviewDialogs` |
| Files in the project | `PuppeteerDraftStore`, `PuppeteerRigStore`, `PuppeteerAnchorStore`, `AnimationClipLibrary` |
| Assets | `AssetPickerPanel`, `PuppeteerAssetPlacement`, `PuppeteerAssetFiles` |
| Dialogs | `PuppeteerAudioCueDialog`, `PuppeteerEventCueDialog`, `PuppeteerExpressionKeyframeDialog`, `PuppeteerClipDialogs`, `PuppeteerRecordDialog` |

Timelines are played by classes in `modules/core/src/main/java/com/jvn/core/animation`: `TimelineData`, `TimelineDataParser`,
`TimelineRunner`, `TimelineRegistry`, `SceneAccessor`, `Easing` and `EasingSpec`.

### Files Puppeteer writes into a project

| File | Contents |
|---|---|
| `scripts/timelines/<name>.jes` | Registered timelines. The previous version is kept in `scripts/timelines/.backups/` |
| `config/puppeteer/clips/` | Reusable clips |
| `config/puppeteer/easing-presets.properties` | Named easing curves |
| `config/puppeteer/eye-focus.properties` | Eye focus rigs, which the game reads too |
| `config/puppeteer/rig.properties` | Groups with their members, locks, layer order and constraints. Keyframes stay in the timeline |
| `config/puppeteer/anchors.properties` | Named anchors |
| `config/puppeteer/workspace.properties` | Window layout, view and recent timelines |
| `config/puppeteer/.draft/` | Recovery copies |
| `assets/puppeteer/imported/` | Images brought in with **Import…** |
| `assets/audio/puppeteer/` | Audio brought in with **Import...** in the audio cue dialog |

---

## Known Limitations

The limits that authors notice are listed in the
[Editor Guide](puppeteer-editor-guide.md#known-limitations). For the code:

- Movement of groups is exported as movement of their members. Long curved movements produce more code.
- Modifiers such as `then exit` after a playback command are kept but can only be edited in the script.
- Constraints are evaluated, exported and imported, but the panel for editing them (`ConstraintEditor`) isn't shown in the window.

---

## Related Docs

- [Puppeteer Animation Timelines](../../scripting/timeline/animation/timeline-animation.md) — `TimelineData`, `TimelineRunner`, cues and `SceneAccessor`
- [Timeline Overview](../../scripting/timeline/overview/timeline-scripting.md) — story maps and animation timelines
- [JES Timeline & Actions](../../scripting/jes/timeline/jes-timeline.md) — timelines in JES scenes
- [Puppeteer Launcher Panel](../sidebars/right/sidebar-puppeteer-launcher.md) — the sidebar panel that opens Puppeteer
- [VNS Characters](../../scripting/vns/presentation/vns-characters.md) — positions, layers and expressions
