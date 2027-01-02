# Tutorial

Choose **Tutorial** above **Recent Projects** in the launcher or below the file filter in the editor’s **Project** sidebar. The open book marks the bundled game. Its version and publication date stay visible even when your search matches no files.

<img src="../assets/images/tutorial/project-sidebar.png" width="340" alt="Project sidebar showing Tutorial v0.13.0, published 2 Jan 2027, and the green Run button on the project folder">

The first click creates an editable copy in `~/JVN Projects/Tutorial-0.13.0`. Later clicks reopen your copy with your changes intact. Use **New Project → Tutorial** for a separate copy.

Press **Run** on the project folder and choose **Start tutorial**. Juniper introduces the map. The current course has 100 lessons. The [0.11.0 preview](../project-setup/release/whats-new-0.11.0.md) includes the earlier 76 lessons.

![The lakeside cottage title screen with Start tutorial selected under JVN v0.13.0](../assets/images/tutorial/tutorial-title.webp)

## Choose something to make

| If you want to… | Start in the map | What you will do |
|---|---|---|
| Write your first exchange | Writing and branching → Dialogue and timing → Dialogue | Put a speaker on screen and move the emphasis between two words. |
| Build a JES scene from scratch | JES scene construction → A postcard from scratch → Paper and ink | Size a card, place its caption, then experiment with a stamp and draw order. |
| Animate an object | Animation workshop → Build a timed gesture → Position and timing | Slide a postcard to an arrival mark and compare two easing curves. |
| Animate a sprite sheet | JES scene construction → Animated entities → Cells and playback | Inspect four lantern drawings, resize the sprite and switch between a cycle and a held frame. |
| Make an interactive room | Interactive worlds → Build a walkable world | Walk a tile grid, turn on collision debugging and inspect an AI route. |
| Build and check a release | Shipping a desktop game → Pick a format | Choose who supplies Java, package the game and start the extracted launcher. |

![Juniper’s lesson map with Dialogue and timing selected and its two lessons on the left](../assets/images/tutorial/lesson-map.png)

There are 19 major branches and 38 groups. The three workshops add 12 named subtopics inside their groups. Branches, groups and lessons share a color: coral for writing, ochre for art and motion, teal for interfaces, green for gameplay and JES, violet for engine and Java programming, and blue for production and shipping. A checkmark beside the lesson title means you completed it.

**Find a lesson** searches all levels of the path. Try **cells playback** or **position timing**. Select a match to focus its card, then activate the card to enter. Drag empty space to pan. Scroll or pinch to zoom. **Fit map** (Home) shows the tree; **Full screen** (F11) gives the map more room.

## How a lesson works

Advance once after Juniper greets you. The panel shows the line she just spoke in `tutorial_hub.vns`. To try your first edit, change her greeting on line 16 in `scripts/story/tutorial_hub.vns`, save the file and restart the game.

![Juniper beside the lake with her greeting and its source line in the code panel](../assets/images/tutorial/jvn-tutorial.webp)

A walkthrough opens with a short explanation and the operation you are about to perform. A workshop opens with the relevant lines of an editable file. Read the example, choose **Start the exercise** to try one change, then open **Compare the result** to check what changed. Some story and debugging lessons ask for a prediction. In those lessons, choose **Work it through with Juniper** for a hint or **Go to the demonstration** to see what happens.

Juniper’s outlines move in three held drawings at six frames per second. Choose **Progress and motion → Use reduced motion** to hold the original painting still. Open **Sprite effects** to compare the two versions. The shared settings for her portraits and full-length poses are in `scripts/definitions/juniper_motion.vns`. Adjust `fps` for speed or `amplitude` for how far the ink moves.

**Leave this for later** returns you to the same part of the map with the lesson still open. **Finish and return to the map**, or **Back to topics** in an older lesson, records completion once. **Progress and motion** lets you inspect the total and enable reduced motion. Workshop scenes run when you explicitly choose to launch them. You can also read the comparison without playing the animation.

## Build a postcard in JES

Open **Draw the paper** and choose **Start the exercise**. The excerpt comes from `scripts/scenes/postcard.jes`. This entity draws the cream sheet under the caption:

```jes
entity "paper" {
  component Panel2D { x: 40 y: 70 w: 450 h: 240 fill: rgb(0.97,0.88,0.74,1) }
}
```

1. Choose **Run the scene**. Find the stamp near the upper-right corner and the caption inside the left margin. Press Esc to return.
2. In the editor, change the paper width from 450 to 300 and save. Replay the scene. Its left edge stays at 40, so the right edge moves from 490 to 340. The stamp at x = 425 now sits outside the paper. Each entity owns its coordinates.
3. Open **Place the caption**. Set its x coordinate to 40, then to 70. Compare the flush-left version with the 30-pixel inset. Restore the paper width before the next lesson.

![The Draw the paper exercise asks you to change the Panel2D width from 450 to 300 in postcard.jes](../assets/images/tutorial/postcard-workshop.png)

Build on this scene with the [JES examples](jes-by-example.md), then use the [component reference](../scripting/jes/scene/components.md) to look up an individual field.

## Give the postcard a gesture

Open **Animation workshop → Build a timed gesture → Position and timing → Compare easing curves**. The example in `scripts/scenes/motion_plate.jes` starts the card at x = 90:

```jes
move "card" { x: 440 dur: 1200 easing: ease_out_quad }
wait 450
rotate "card" { deg: 18 dur: 400 }
```

Run it once. Change only `easing` to `linear`, save and replay. Both slides cover 350 units in 1.2 seconds. The ease-out slide covers more ground early and slows near the mark. For a second experiment, double the wait. The card now holds still longer before it tilts. Leave the rotation duration alone so the timing difference is easy to see.

Continue to **Holds and settling** to squash and restore the card. **Direct a shot** covers scrubbing simultaneous tracks in Puppeteer, placing a text cue after a gesture, reusing a fade as a motif, and pinning a plane to the camera. [Puppeteer guide](../editor/puppeteer/puppeteer-editor-guide.md) · [Timeline actions](../scripting/jes/timeline/jes-timeline.md) · [Motifs](../editor/puppeteer/puppeteer-motifs.md)

## Follow a Java call from the story

Open **Java behind the dock → Read the dock painter → Call the dock from VNS**. Follow a title-menu action ID into Java and locate the icon path it returns. **Paint inside the pencil lines** opens the Java2D painter so you can see why the outline remains visible over the watercolor. Edit `dockAccentColor` in `config/menu/theme/menu.theme` to change the highlight.

## Try a lesson with the source open

1. Open **Writing and branching → Dialogue and timing → Dialogue** and choose **Write a line of dialogue**. Compare Juniper’s rendered line with the speaker ID and formatting tags shown in the numbered code panel.
2. In the editor, open `scripts/tutorial/01_dialogue_basics.vns`. Move the emphasis tags to another word inside the example’s marked region and save.
3. Reopen the lesson. The excerpt shows the edited file with its original line numbers. Check that the emphasis in the dialogue moved to the same word.
4. Try the practice exercise. An incorrect answer gives you a hint and lets you try again. To work on something else, return to topics.

![Juniper emphasizes Apply on line 26. On line 27 the bold tags move to value.](../assets/images/tutorial/code-panel.png)

The hub lives in `scripts/story/tutorial_hub.vns`. Each numbered lesson lives under `scripts/tutorial/`. Character and background declarations are in `scripts/definitions/characters.vns`. For your own teaching panel, follow [Show a source excerpt in dialogue](show-source-in-dialogue.md).

## Find the rest of the engine

The map's **Engine reference** opens `assets/tutorial/engine-reference.html`. The generated project includes the current Markdown manual and code examples for offline reading. Search there for an API or file format while keeping your place in the game. Illustrations and external links may need a network connection.

| Area | Where to continue |
|---|---|
| VNS story language | [VNS by example](vns-by-example.md) covers dialogue, choices, conditions, subroutines and presentation. The [language contract](../scripting/spec/README.md) records the supported syntax. |
| JES gameplay and scene systems | [JES by example](jes-by-example.md) covers input handlers, widgets, physics, tilemaps, AI, RPG state, particles and the VNS bridge. |
| Animation and staging | [Timeline scripting](../scripting/timeline/overview/timeline-scripting.md), [layered character presets](../scripting/vns/presentation/vns-layered-charpresets.md) and [Scene Lighting Studio](../editor/sidebars/right/sidebar-image-tint-tool.md) cover motion, compositing and reusable lighting. |
| Menus and UI | [UI by example](ui-by-example.md) covers title screens, settings, save slots, responsive layout, reactive overlays and Facets. |
| Editor and assets | The [editor guide](../editor/README.md) and [sidebar guide](../editor/sidebars/overview/sidebar-utilities.md) cover tools, asset inspection and project navigation. |
| Runtime and extensions | The [runtime guide](../runtime/README.md), [architecture guide](../architecture/README.md) and [plugin guide](../plugins/README.md) cover engine internals, platform support, interop and extension points. |
| Delivery and teamwork | [Version control](../project-setup/collaboration/version-control.md), [release tooling](../project-setup/release/README.md) and [attribution](../project-setup/release/licensing.md) cover the path from an editable project to a player's download. |

The [complete documentation index](../INDEX.md) lists the individual topics in each area.

## Lesson references

Find a lesson under the same branch name you see in the game. The number is the prefix of its editable script in `scripts/tutorial/`.

### Writing and branching

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Dialogue and timing | 01. Dialogue | `01_dialogue_basics.vns` | [VNS Dialogue & Text](../scripting/vns/language/vns-dialogue.md) |
| Dialogue and timing | 02. Pauses and timing | `02_narration_and_pacing.vns` | [VNS Settings & Playback Modes](../scripting/vns/runtime/vns-settings-modes.md) |
| Decisions and control flow | 07. Variables and conditions | `07_variables_and_conditions.vns` | [VNS Variables & Conditions](../scripting/vns/language/vns-variables.md) |
| Decisions and control flow | 10. Choices and labels | `10_choices_and_menus.vns` | [VNS Choices & Branching](../scripting/vns/language/vns-choices.md) |
| Decisions and control flow | 11. Subroutines | `11_subroutines_and_flow.vns` | [VNS Subroutines & Flow Control](../scripting/vns/flow/vns-flow-control.md) |

### Characters and backgrounds

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Cast and scenery | 03. Expressions | `03_expressions_and_characters.vns` | [Layered Character Presets Guide](../scripting/vns/presentation/vns-layered-charpresets.md) |
| Cast and scenery | 04. Backgrounds | `04_images_and_backgrounds.vns` | [VNS Directives & Declarations](../scripting/vns/language/vns-directives.md) |
| Staging a shot | 05. Transitions | `05_transitions_and_effects.vns` | [VNS Transitions & Screen Effects](../scripting/vns/presentation/vns-transitions.md) |
| Staging a shot | 08. Character movement | `08_character_movement.vns` | [VNS Characters & Sprites](../scripting/vns/presentation/vns-characters.md) |
| Staging a shot | 13. Camera movement | `13_camera_and_staging.vns` | [JES Camera System](../scripting/jes/systems/jes-camera.md) |

### Animation, audio and lighting

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Sound and timing | 06. Sound effects | `06_audio_and_music.vns` | [VNS Audio Commands](../scripting/vns/presentation/vns-audio.md) |
| Sound and timing | 09. Puppeteer timelines | `09_puppeteer_timeline.vns` | [Puppeteer Animation Timeline Editor](../editor/puppeteer/puppeteer.md) |
| Surface and atmosphere | 18. Sprite effects | `18_plugins_and_line_boil.vns` | [Image Effects and Pikupiku](../plugins/image-effects.md) |
| Surface and atmosphere | 23. Particles | `23_particles_and_visualizers.vns` | [VNS Commands Reference](../scripting/vns/language/vns-commands.md) |
| Surface and atmosphere | 24. Stage lighting | `24_layer_groups_and_lighting.vns` | [Movable Character Layer Groups](../scripting/vns/presentation/vns-movable-layer-groups.md) |

### Text and interfaces

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Words and layout | 14. Localization | `14_localization_and_textkeys.vns` | [Localization Workflow](../project-setup/content/localization.md) |
| Words and layout | 15. Dialogue layout | `15_ui_layout_and_theme.vns` | [UI By Example](../guides/ui-by-example.md) |
| Words and layout | 20. Dialogue and narration | `20_dialogue_presentation.vns` | [VNS Interop & Integration](../scripting/vns/integration/vns-interop.md) |
| Interactive screens | 21. Reactive UI | `21_reactive_ui_and_facets.vns` | [VNS By Example (Reactive UI with Facets)](../guides/vns-by-example/11-reactive-ui-and-facets.md) |
| Interactive screens | 22. Phone messages | `22_phone_storytelling.vns` | [VNS By Example (Phone Storytelling)](../guides/vns-by-example/12-phone-storytelling.md) |

### Game systems

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Story and state | 17. Opening a JES scene | `17_vns_jes_integration.vns` | [VNS ↔ JES Architecture & Coordination](../scripting/vns/integration/vns-jes-architecture.md) |
| Story and state | 19. Saving and rollback | `19_saves_rollback_persistence.vns` | [VNS Save System](../scripting/vns/runtime/vns-save-system.md) |
| Playable systems | 25. Editing JES entities | `25_jes_entities_input_widgets.vns` | [JES By Example](../guides/jes-by-example.md) |
| Playable systems | 26. Collision shapes | `26_jes_worlds_physics_rpg.vns` | [JES By Example (Tilemap World)](../guides/jes-by-example/07-tilemap-world.md) |
| Playable systems | 30. Combining systems | `30_java_extensions_and_capstone.vns` | [Java + JES + VNS Cross Development](../scripting/vns/integration/java-jes-cross-development.md) |

### Testing and editor tools

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Reproduce and test | 12. Debugging a scene | `12_best_practices.vns` | [VNS Best Practices & Common Pitfalls](../scripting/vns/guides/vns-best-practices.md) |
| Reproduce and test | 16. Testing a build | `16_testing_and_release.vns` | [Deployment & Packaging](../project-setup/release/deployment.md) |
| Inspect the player experience | 27. Previewing an edit | `27_editor_workflows.vns` | [Editor](../editor/core/editor.md) |
| Inspect the player experience | 28. Rendering performance | `28_assets_and_performance.vns` | [Asset Management & Path Resolution](../runtime/systems/asset-management.md) |
| Inspect the player experience | 29. Reduced motion | `29_accessibility_and_controls.vns` | [VNS Settings & Playback Modes](../scripting/vns/runtime/vns-settings-modes.md) |

### Authoring workshop

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| State and shared rules | 31. Conditional choices | `31_gated_choices.vns` | [Reference](../scripting/vns/language/vns-choices.md) |
| State and shared rules | 34. Persistent profile state | `34_profile_state.vns` | [Reference](../scripting/vns/language/vns-variables.md) |
| State and shared rules | 35. Shared script declarations | `35_shared_declarations.vns` | [Reference](../scripting/vns/language/vns-directives.md) |
| Style a scene | 32. Named display slots | `32_display_slots.vns` | [Reference](../scripting/vns/presentation/vns-display-slots.md) |
| Style a scene | 33. Inline text styles | `33_text_styles.vns` | [Reference](../scripting/vns/language/vns-text-formatting.md) |
| Style a scene | 36. Audio channels and mixing | `36_audio_channels.vns` | [Reference](../scripting/vns/presentation/vns-audio.md) |

### UI, gameplay and release labs

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Controls and navigation | 37. Modal panels and results | `37_facet_return_values.vns` | [Reference](../scripting/ui/facets.md) |
| Controls and navigation | 38. Choice maps and navigation | `38_topic_map.vns` | [Reference](../scripting/vns/language/vns-choices.md) |
| Controls and navigation | 39. JES buttons and sliders | `39_jes_widgets.vns` | [Reference](../scripting/jes/gameplay/jes-ui-widgets.md) |
| Check the player view | 40. JES cameras and parallax | `40_jes_camera.vns` | [Reference](../scripting/jes/systems/jes-camera.md) |
| Check the player view | 41. History and UI contrast | `41_history_contrast.vns` | [Reference](../scripting/vns/runtime/vns-rollback-history.md) |
| Check the player view | 42. Package and smoke test | `42_release_smoke_check.vns` | [Reference](../project-setup/release/deployment.md) |

### Interactive worlds

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Build a walkable world | 43. Tilemaps and collision | `43_tilemap_world.vns` | [Reference](../guides/jes-by-example/07-tilemap-world.md) |
| Build a walkable world | 44. Physics and restitution | `44_physics_lab.vns` | [Reference](../guides/jes-by-example/09-physics-bodies.md) |
| Build a walkable world | 45. AI steering and pathfinding | `45_ai_lab.vns` | [Reference](../scripting/jes/gameplay/jes-ai.md) |
| React to movement | 49. JES keyboard actions | `49_jes_input.vns` | [JES Input Bindings](../scripting/jes/systems/jes-input.md) |
| React to movement | 51. Tile triggers | `51_tile_triggers.vns` | [JES Tilemaps](../scripting/jes/systems/jes-tilemaps.md) |

### Reusable systems

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Represent game state | 46. RPG items and stats | `46_inventory_lab.vns` | [Reference](../scripting/jes/gameplay/jes-rpg.md) |
| Represent game state | 47. Plural and number formatting | `47_plural_format.vns` | [Reference](../scripting/vns/language/vns-text-formatting.md) |
| Coordinate events | 48. Layer groups and pivot points | `48_group_pivots.vns` | [Reference](../scripting/vns/presentation/vns-movable-layer-groups.md) |
| Coordinate events | 50. JES results in VNS | `50_jes_return.vns` | [JES VN Bridge & Java Hooks](../scripting/jes/integration/jes-bridge.md) |
| Coordinate events | 52. Parallel JES timelines | `52_parallel_timeline.vns` | [JES Timeline](../scripting/jes/timeline/jes-timeline.md#parallel) |

### Java behind the dock

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Read the dock painter | 53. Call the dock from VNS | `53_dock_lookup.vns` | [Guide](../scripting/vns/integration/vns-interop.md) |
| Read the dock painter | 54. Paint inside the pencil lines | `54_brush_edge.vns` | [Guide](../guides/jvn-tutorial.md) |
| Bridge input and state | 55. Return a value to the story | `55_java_state.vns` | [Guide](../scripting/vns/language/vns-commands.md) |
| Bridge input and state | 56. Follow a menu action | `56_keyboard_focus.vns` | [Guide](../scripting/ui/menus/menu-screens.md) |

### Project files and collaboration

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Find the starting scene | 57. Find the first scene | `57_entry_point.vns` | [Guide](../project-setup/onboarding/project-structure.md) |
| Find the starting scene | 58. Connect two scripts | `58_story_arcs.vns` | [Guide](../scripting/timeline/story/timeline-story-arcs.md) |
| Share a complete project | 59. Trace a missing asset | `59_dependency_scan.vns` | [Guide](../runtime/systems/asset-management.md) |
| Share a complete project | 60. Share a playable change | `60_version_control.vns` | [Guide](../project-setup/collaboration/version-control.md) |

### Menus and player settings

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Style the title | 61. Rename a button safely | `61_menu_actions.vns` | [Guide](../project-setup/content/title-screen.md) |
| Style the title | 62. Balance art and text | `62_menu_theme.vns` | [Guide](../guides/ui-by-example.md) |
| Help the reader | 63. Teach from a live excerpt | `63_source_panel.vns` | [Guide](../guides/show-source-in-dialogue.md) |
| Help the reader | 64. Offer a still alternative | `64_preferences.vns` | [Guide](../runtime/systems/vn-settings.md) |

### Writing engine plugins

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Describe a plugin | 65. Read a plugin manifest | `65_plugin_identity.vns` | [Guide](../plugins/manifest.md) |
| Describe a plugin | 66. Share the host API | `66_plugin_api.vns` | [Guide](../plugins/authoring.md) |
| Check the host contract | 67. Declare a tool's capability | `67_plugin_capabilities.vns` | [Guide](../plugins/extension-points.md) |
| Check the host contract | 68. Check a compatible version | `68_plugin_versions.vns` | [Guide](../plugins/compatibility-security.md) |

### Inside the engine

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Follow a frame | 69. Pause and resume a scene | `69_scene_stack.vns` | [Guide](../architecture/core/engine-lifecycle.md) |
| Follow a frame | 70. Time a change in milliseconds | `70_frame_clock.vns` | [Guide](../architecture/core/engine-lifecycle.md) |
| Measure and deploy | 71. Read the performance HUD | `71_performance_hud.vns` | [Guide](../architecture/quality/performance.md) |
| Measure and deploy | 72. Choose a runtime | `72_platform_scope.vns` | [Guide](../runtime/platforms/README.md) |

### Shipping a desktop game

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Pick a format | 73. Decide who supplies Java | `73_portable_bundle.vns` | [Guide](../project-setup/release/build-system.md) |
| Pick a format | 74. Pick an installer and host | `74_native_targets.vns` | [Guide](../project-setup/release/build-system.md) |
| Verify a release | 75. Prepare a CI build | `75_release_receipt.vns` | [Guide](../project-setup/release/build-system.md) |
| Verify a release | 76. Test what players receive | `76_check_payload.vns` | [Guide](../project-setup/release/build-system.md) |

### JES scene construction

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| A postcard from scratch → Paper and ink | 77. Draw the paper | `77_paper.vns` | [Reference](../guides/jes-by-example/02-shapes-and-layout.md) |
| A postcard from scratch → Paper and ink | 78. Place the caption | `78_caption.vns` | [Reference](../guides/jes-by-example/01-hello-world.md) |
| A postcard from scratch → Images and draw order | 79. Size a sprite | `79_stamp.vns` | [Reference](../guides/jes-by-example/03-sprites-and-animation.md) |
| A postcard from scratch → Images and draw order | 80. Inspect overlapping entities | `80_overlap.vns` | [Reference](../scripting/jes/scene/jes-scenes-entities.md) |
| Animated entities → Cells and playback | 81. Cut a four-frame sheet | `81_cells.vns` | [Reference](../guides/jes-by-example/06-animated-characters.md) |
| Animated entities → Cells and playback | 82. Play a named cycle | `82_cycle.vns` | [Reference](../guides/jes-by-example/06-animated-characters.md) |
| Animated entities → Emitters and particles | 83. Shape a particle trail | `83_life.vns` | [Reference](../guides/jes-by-example/11-particle-effects.md) |
| Animated entities → Emitters and particles | 84. Cue a single burst | `84_burst.vns` | [Reference](../guides/jes-by-example/11-particle-effects.md) |

### Animation workshop

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Build a timed gesture → Position and timing | 85. Set an arrival mark | `85_destination.vns` | [Reference](../scripting/jes/timeline/jes-timeline.md) |
| Build a timed gesture → Position and timing | 86. Compare easing curves | `86_ease.vns` | [Reference](../scripting/timeline/animation/timeline-hand-coding.md) |
| Build a timed gesture → Holds and settling | 87. Leave a beat between poses | `87_hold.vns` | [Reference](../scripting/jes/timeline/jes-timeline.md) |
| Build a timed gesture → Holds and settling | 88. Squash and recover | `88_settle.vns` | [Reference](../guides/jes-by-example/03-sprites-and-animation.md) |
| Direct a shot → Tracks and cues | 89. Read two tracks in Puppeteer | `89_scrub.vns` | [Reference](../editor/puppeteer/puppeteer-editor-guide.md) |
| Direct a shot → Tracks and cues | 90. Put a cue after the motion | `90_event_cue.vns` | [Reference](../editor/puppeteer/puppeteer-jes-dsl.md) |
| Direct a shot → Reuse and camera | 91. Reuse a fade with a motif | `91_motif.vns` | [Reference](../editor/puppeteer/puppeteer-motifs.md) |
| Direct a shot → Reuse and camera | 92. Pin a plane to the camera | `92_camera_plane.vns` | [Reference](../scripting/jes/systems/jes-camera.md) |

### Production workshops

| Topic | Lesson | Source | Reference |
|---|---|---|---|
| Prepare art and interfaces → Layers and light | 93. Adjust a layered prop pivot | `93_layer_anchor.vns` | [Reference](../scripting/vns/presentation/vns-movable-layer-groups.md) |
| Prepare art and interfaces → Layers and light | 94. Separate exposure from tint | `94_light_pass.vns` | [Reference](../editor/sidebars/right/sidebar-image-tint-tool.md) |
| Prepare art and interfaces → Input and accessible text | 95. Test a Facet button threshold | `95_gate_button.vns` | [Reference](../scripting/ui/facets.md) |
| Prepare art and interfaces → Input and accessible text | 96. Edit a translation in place | `96_local_copy.vns` | [Reference](../scripting/vns/runtime/vns-localization.md) |
| Rehearse a release → Runtime checks | 97. Listen for pause and resume | `97_audio_take.vns` | [Reference](../runtime/systems/audio-system.md) |
| Rehearse a release → Runtime checks | 98. Check a saved branch value | `98_save_probe.vns` | [Reference](../scripting/vns/runtime/vns-save-system.md) |
| Rehearse a release → Packaging and attribution | 99. Compare two distribution layouts | `99_artifact_diff.vns` | [Reference](../project-setup/release/build-system.md) |
| Rehearse a release → Packaging and attribution | 100. Proof a custom Settings mark | `100_credit_proof.vns` | [Reference](../project-setup/release/licensing.md) |
