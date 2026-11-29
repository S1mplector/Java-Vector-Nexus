# Tutorial

Choose **New Project → Tutorial**, create the project, and press **Run**. Choose **Start tutorial** to meet Ginger. After her introduction, the pannable topic tree opens in the game window. Select a lesson to play. The 76 lessons can be taken in any order. **Back to topics** returns to the lesson group and records completion once. **Progress and motion** shows your total and the motion controls.

Drag on empty space to pan, scroll or pinch to zoom, and select a category heading to focus on its lessons. Use **Find a lesson** (Ctrl+F or Command+F) to search lesson, group and category names. Select a result to bring its card into view. Use **Fit map** or Home to see the whole course, **+** and **−** to zoom from the keyboard, and **Full screen** or F11 to toggle the game window between full screen and its previous size. Edit the map titles, groups and routes in `config/ui/tutorial-topics.properties`.

## Choose a route

The 76 lessons are grouped into 16 branches with 32 smaller groups of two or three lessons. Begin with **Writing and branching** for a first story, **Interactive worlds** for a tile-based scene, or **Shipping a desktop game** to package a project. **Engine reference** opens the searchable manual in your browser. The generated project includes the reference text and examples in `assets/tutorial/engine-reference.html`.

For Java interoperability, open **Java behind the dock → Read the dock painter → Call the dock from VNS**. The script asks the title menu for a real icon path. **Paint inside the pencil lines** shows the Java2D code that paints the watercolor under the original drawing. Edit `dockAccentColor` in `config/menu/theme/menu.theme` to change the dock highlight.

Each lesson opens with a question. Take a moment to predict the answer. Choose **Work it through with Ginger** for a worked explanation. You can read the question again or continue to the demonstration when you’re ready. **Leave this for later** takes you back to the same group and leaves the lesson open for another day. On a return visit, **Go to the demonstration** takes you straight to the example.

## Try a lesson with the source open

1. Open **Writing and branching → Dialogue and timing → Dialogue**. Compare Ginger’s rendered line with the speaker ID and formatting tags shown in the numbered code panel.
2. In the editor, open `scripts/tutorial/01_dialogue_basics.vns`. Move the emphasis tags to another word inside the example’s marked region and save.
3. Reopen the lesson. The excerpt shows the edited file with its original line numbers. Check that the emphasis in the dialogue moved to the same word.
4. Try the practice exercise. An incorrect answer gives you a hint and lets you try again. To work on something else, return to topics.

![A tutorial lesson showing source from the generated project](../assets/images/tutorial/code-panel.png)

The hub lives in `scripts/story/tutorial_hub.vns`. Each numbered lesson lives under `scripts/tutorial/`. Character and background declarations are in `scripts/definitions/characters.vns`. For your own teaching panel, follow [Show a source excerpt in dialogue](show-source-in-dialogue.md).

The [0.9.6 release](../project-setup/release/whats-new-0.9.6.md) includes an earlier playable tutorial download. Generate the 76-lesson course in **New Project → Tutorial** using the [0.10.0 editor](../project-setup/release/whats-new-0.10.0.md).

## Lesson references

| Lesson | Source | Reference |
|---|---|---|
| 01. Dialogue Basics | `01_dialogue_basics.vns` | [VNS Dialogue & Text](../scripting/vns/language/vns-dialogue.md) |
| 02. Narration And Pacing | `02_narration_and_pacing.vns` | [VNS Settings & Playback Modes](../scripting/vns/runtime/vns-settings-modes.md) |
| 03. Expressions And Characters | `03_expressions_and_characters.vns` | [Layered Character Presets Guide](../scripting/vns/presentation/vns-layered-charpresets.md) |
| 04. Images And Backgrounds | `04_images_and_backgrounds.vns` | [VNS Directives & Declarations](../scripting/vns/language/vns-directives.md) |
| 05. Transitions And Effects | `05_transitions_and_effects.vns` | [VNS Transitions & Screen Effects](../scripting/vns/presentation/vns-transitions.md) |
| 06. Audio And Music | `06_audio_and_music.vns` | [VNS Audio Commands](../scripting/vns/presentation/vns-audio.md) |
| 07. Variables And Conditions | `07_variables_and_conditions.vns` | [VNS Variables & Conditions](../scripting/vns/language/vns-variables.md) |
| 08. Character Movement | `08_character_movement.vns` | [VNS Characters & Sprites](../scripting/vns/presentation/vns-characters.md) |
| 09. Puppeteer Timeline | `09_puppeteer_timeline.vns` | [Puppeteer — Animation Timeline Editor](../editor/puppeteer/puppeteer.md) |
| 10. Choices And Menus | `10_choices_and_menus.vns` | [VNS Choices & Branching](../scripting/vns/language/vns-choices.md) |
| 11. Subroutines And Flow | `11_subroutines_and_flow.vns` | [VNS Subroutines & Flow Control](../scripting/vns/flow/vns-flow-control.md) |
| 12. Best Practices | `12_best_practices.vns` | [VNS Best Practices & Common Pitfalls](../scripting/vns/guides/vns-best-practices.md) |
| 13. Camera And Staging | `13_camera_and_staging.vns` | [JES Camera System](../scripting/jes/systems/jes-camera.md) |
| 14. Localization And Textkeys | `14_localization_and_textkeys.vns` | [Localization Workflow](../project-setup/content/localization.md) |
| 15. UI Layout And Theme | `15_ui_layout_and_theme.vns` | [UI By Example](../guides/ui-by-example.md) |
| 16. Testing And Release | `16_testing_and_release.vns` | [Deployment & Packaging](../project-setup/release/deployment.md) |
| 17. VNS / JES Integration | `17_vns_jes_integration.vns` | [VNS ↔ JES Architecture & Coordination](../scripting/vns/integration/vns-jes-architecture.md) |
| 18. Plugins and Pikupiku | `18_plugins_and_line_boil.vns` | [Image Effects and Pikupiku](../plugins/image-effects.md) |
| 19. Saves, Rollback and Persistence | `19_saves_rollback_persistence.vns` | [VNS Save System](../scripting/vns/runtime/vns-save-system.md) |
| 20. Dialogue Presentation | `20_dialogue_presentation.vns` | [VNS Interop & Integration](../scripting/vns/integration/vns-interop.md) |
| 21. Reactive UI and Facets | `21_reactive_ui_and_facets.vns` | [VNS By Example — Reactive UI with Facets](../guides/vns-by-example/11-reactive-ui-and-facets.md) |
| 22. Phone Storytelling | `22_phone_storytelling.vns` | [VNS By Example — Phone Storytelling](../guides/vns-by-example/12-phone-storytelling.md) |
| 23. Particles and Audio Visualizers | `23_particles_and_visualizers.vns` | [VNS Commands Reference](../scripting/vns/language/vns-commands.md) |
| 24. Layers, Display Slots and Lighting | `24_layer_groups_and_lighting.vns` | [Movable Character Layer Groups](../scripting/vns/presentation/vns-movable-layer-groups.md) |
| 25. JES Entities, Input and Widgets | `25_jes_entities_input_widgets.vns` | [JES By Example](../guides/jes-by-example.md) |
| 26. JES Worlds, Physics, RPG and AI | `26_jes_worlds_physics_rpg.vns` | [JES By Example — Tilemap World](../guides/jes-by-example/07-tilemap-world.md) |
| 27. Editor Workflows | `27_editor_workflows.vns` | [Editor](../editor/core/editor.md) |
| 28. Assets and Performance | `28_assets_and_performance.vns` | [Asset Management & Path Resolution](../runtime/systems/asset-management.md) |
| 29. Accessibility, Settings and Controls | `29_accessibility_and_controls.vns` | [VNS Settings & Playback Modes](../scripting/vns/runtime/vns-settings-modes.md) |
| 30. Extensions and Capstone | `30_java_extensions_and_capstone.vns` | [Java + JES + VNS Cross Development](../scripting/vns/integration/java-jes-cross-development.md) |
| 31. Gated choices | `31_gated_choices.vns` | [Reference](../scripting/vns/language/vns-choices.md) |
| 32. Display slots | `32_display_slots.vns` | [Reference](../scripting/vns/presentation/vns-display-slots.md) |
| 33. Text styles | `33_text_styles.vns` | [Reference](../scripting/vns/language/vns-text-formatting.md) |
| 34. Persistent profiles | `34_profile_state.vns` | [Reference](../scripting/vns/language/vns-variables.md) |
| 35. Shared declarations | `35_shared_declarations.vns` | [Reference](../scripting/vns/language/vns-directives.md) |
| 36. Audio channels | `36_audio_channels.vns` | [Reference](../scripting/vns/presentation/vns-audio.md) |
| 37. Modal results | `37_facet_return_values.vns` | [Reference](../scripting/ui/facets.md) |
| 38. Topic map | `38_topic_map.vns` | [Reference](../scripting/vns/language/vns-choices.md) |
| 39. JES widgets | `39_jes_widgets.vns` | [Reference](../scripting/jes/gameplay/jes-ui-widgets.md) |
| 40. JES cameras | `40_jes_camera.vns` | [Reference](../scripting/jes/systems/jes-camera.md) |
| 41. History contrast | `41_history_contrast.vns` | [Reference](../scripting/vns/runtime/vns-rollback-history.md) |
| 42. Release smoke tests | `42_release_smoke_check.vns` | [Reference](../project-setup/release/deployment.md) |
| 43. Tilemaps and collision | `43_tilemap_world.vns` | [Reference](../guides/jes-by-example/07-tilemap-world.md) |
| 44. Physics and restitution | `44_physics_lab.vns` | [Reference](../guides/jes-by-example/09-physics-bodies.md) |
| 45. AI steering and pathfinding | `45_ai_lab.vns` | [Reference](../scripting/jes/gameplay/jes-ai.md) |
| 46. RPG items and stats | `46_inventory_lab.vns` | [Reference](../scripting/jes/gameplay/jes-rpg.md) |
| 47. Plural and number formatting | `47_plural_format.vns` | [Reference](../scripting/vns/language/vns-text-formatting.md) |
| 48. Layer groups and pivot points | `48_group_pivots.vns` | [Reference](../scripting/vns/presentation/vns-movable-layer-groups.md) |
| 49. JES keyboard actions | `49_jes_input.vns` | [JES Input Bindings](../scripting/jes/systems/jes-input.md) |
| 50. JES results in VNS | `50_jes_return.vns` | [JES VN Bridge & Java Hooks](../scripting/jes/integration/jes-bridge.md) |
| 51. Tile triggers | `51_tile_triggers.vns` | [JES Tilemaps](../scripting/jes/systems/jes-tilemaps.md) |
| 52. Parallel JES timelines | `52_parallel_timeline.vns` | [JES Timeline](../scripting/jes/timeline/jes-timeline.md#parallel) |
| 53. Call the dock from VNS | `53_dock_lookup.vns` | [Guide](../scripting/vns/integration/vns-interop.md) |
| 54. Paint inside the pencil lines | `54_brush_edge.vns` | [Guide](../guides/jvn-tutorial.md) |
| 55. Return a value to the story | `55_java_state.vns` | [Guide](../scripting/vns/language/vns-commands.md) |
| 56. Follow a menu action | `56_keyboard_focus.vns` | [Guide](../scripting/ui/menus/menu-screens.md) |
| 57. Find the first scene | `57_entry_point.vns` | [Guide](../project-setup/onboarding/project-structure.md) |
| 58. Connect two scripts | `58_story_arcs.vns` | [Guide](../scripting/timeline/story/timeline-story-arcs.md) |
| 59. Trace a missing asset | `59_dependency_scan.vns` | [Guide](../runtime/systems/asset-management.md) |
| 60. Share a playable change | `60_version_control.vns` | [Guide](../project-setup/collaboration/version-control.md) |
| 61. Rename a button safely | `61_menu_actions.vns` | [Guide](../project-setup/content/title-screen.md) |
| 62. Balance art and text | `62_menu_theme.vns` | [Guide](../guides/ui-by-example.md) |
| 63. Teach from a live excerpt | `63_source_panel.vns` | [Guide](../guides/show-source-in-dialogue.md) |
| 64. Offer a still alternative | `64_preferences.vns` | [Guide](../runtime/systems/vn-settings.md) |
| 65. Read a plugin manifest | `65_plugin_identity.vns` | [Guide](../plugins/manifest.md) |
| 66. Share the host API | `66_plugin_api.vns` | [Guide](../plugins/authoring.md) |
| 67. Declare a tool's capability | `67_plugin_capabilities.vns` | [Guide](../plugins/extension-points.md) |
| 68. Check a compatible version | `68_plugin_versions.vns` | [Guide](../plugins/compatibility-security.md) |
| 69. Pause and resume a scene | `69_scene_stack.vns` | [Guide](../architecture/core/engine-lifecycle.md) |
| 70. Time a change in milliseconds | `70_frame_clock.vns` | [Guide](../architecture/core/engine-lifecycle.md) |
| 71. Read the performance HUD | `71_performance_hud.vns` | [Guide](../architecture/quality/performance.md) |
| 72. Choose a runtime | `72_platform_scope.vns` | [Guide](../runtime/platforms/README.md) |
| 73. Decide who supplies Java | `73_portable_bundle.vns` | [Guide](../project-setup/release/build-system.md) |
| 74. Pick an installer and host | `74_native_targets.vns` | [Guide](../project-setup/release/build-system.md) |
| 75. Prepare a CI build | `75_release_receipt.vns` | [Guide](../project-setup/release/license-acceptance.md) |
| 76. Test what players receive | `76_check_payload.vns` | [Guide](../project-setup/release/build-system.md) |
