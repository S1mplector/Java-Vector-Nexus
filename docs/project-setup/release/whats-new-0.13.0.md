# JVN 0.13.0 — Playtesting branching stories

## Reach a scene with the right state

Open **VNS debugger**, place the caret on a line and choose **Run to cursor**. Pick a path at each menu. At the breakpoint, use **Edit variable** to try another value before a condition runs.

## Repeat a route after editing

Choose **Record route**, play through the choices and press **Stop**. **Replay** matches the same decisions in the edited script and stops if a choice has changed or become unavailable.

## Check other endings

**Test routes** explores available choices in the loaded script with fresh state for each path. Review missed endings, possible loops and broken jumps. Custom commands, script changes and exploration limits can leave paths untested.

[Playtesting guide](../../scripting/vns/guides/vns-debugging.md#test-story-routes)

## Move between scripts and Puppeteer

Right-click any script line to animate it, or press **Ctrl/Cmd+Shift+A**. **Apply & Return** writes the animation and takes you back to its line. Puppeteer points out when the scene in the script has changed. [Puppeteer and scripts](../../editor/puppeteer/puppeteer-editor-guide.md#apply-and-refresh)

## Retime keyframes

The **Timing** menu moves, spaces, reverses and staggers the selected keyframes, or stretches them to an exact length. Drag one selected key to move them all. [Keyframes](../../editor/puppeteer/puppeteer-editor-guide.md#multi-selection)

## Reopen exactly what you animated

Animations with groups, attached characters, mirroring or turns around a point now play in the game as Puppeteer shows them, and open again without changes. Apply or register an existing animation again to write it in the corrected form.

## Follow the preview

Turn off **Focus** on the [Story Map](../../editor/sidebars/left/sidebar-story-timeline.md#follow-a-preview). Amber marks the current arc and green shows the path the preview followed.
