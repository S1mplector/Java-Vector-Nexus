# JVN Tutorial artwork

These notes apply when painting or revising the Tutorial watercolors. The template root is `modules/editor/src/main/resources/com/jvn/editor/templates/new-project/`.

## Paint with Sudo Aquarelle

Use [Sudo Aquarelle](https://sudoaquarelle.com/) for the pigment and water passes. Start on blank paper. The approved examples in `assets/tutorial/` are `autumn-hill.png` for the title, `lakeside.png` for the opening and `juniper_*.png` for the guide.

1. **Compose at game size.** Make a small value study with the menu, dialogue box or code panel in place. Leave quiet space behind text. For a new pose, settle the balance, shoulders, line of sight and hand placement before drawing facial details.
2. **Separate the guide.** A reference or generated study can sit on a removable overlay. The landscapes used 23% opacity. Check the horizon and two foreground landmarks against the paper. Hide the overlay between passes and remove it before export. Only the painted marks and paper belong in the finished art.
3. **Test the palette.** Paint a row of swatches and let them dry. For the lake, start with Cerulean Blue, French Ultramarine, Indigo and Cobalt Teal. For the trees and shore, use Yellow Ochre, Pyrrol Orange, Burnt Sienna and Sepia. Juniper uses Quinacridone Rose in place of French Ultramarine. Compare one pale wash and one overlapping glaze before mixing a whole scene.
4. **Build the washes.** Reserve paper for light. Lay in sky, water and distant shapes while damp. Dry before adding nearer shadows. Use a loaded brush for broad shapes, then taper to a dry, broken edge. Keep sharp dark accents near the focal point. For Juniper, keep the cheeks soft, the eyes simple and the clothing plain. Make a change of expression readable in the shoulders and hands.
5. **Keep a replayable source.** Save the blank paper, washes, details and clean final sheet. Record canvas size, orientation, scale, palette order, stroke paths, seed, water and drying steps. When automating, test one stroke and export first. Give each painting pass its own seed so a change to one wash leaves later brush variation intact. Treat simulator internals as version-dependent. Write each replay to a fresh folder so an approved take survives.

## Check the result in JVN

- The backgrounds use a 1590 × 894 landscape crop. Check menu legibility and the greeting at 960 × 540 and 1280 × 720.
- Juniper has four poses, `welcome`, `happy`, `thoughtful` and `surprised`. The full figures are 795 × 1590. Paint the `_close` portraits at the larger framing of 1272 × 1590. Keep eye height consistent for portraits and align the feet across standing poses. Check the wave against the code panel.
- For transparent sprites, preserve pale areas with a silhouette mask and recover soft edge pigment by comparing the painted sheet to a matching blank sheet. Check for paper fringes on light and dark backgrounds. Compare all poses on one sheet before replacing any approved assets.
- Keep line boil in `guided-tutorial/scripts/definitions/juniper_motion.vns`. The normal loop uses three drawings at six frames per second. Verify the loop, rapid expression changes and the still version under **Progress and motion → Use reduced motion**. Keep the exported PNGs clean.
- Check the wizard portrait, topic map, opening dialogue and lessons 3, 8 and 18. Run `./gradlew :editor:test --tests '*GuidedTutorialIntegrationTest' :plugin-pikupiku:test` and use headless JavaFX when available. Set `JVN_TUTORIAL_QA_DIR` to a scratch directory to inspect rendered lesson frames.
