# Swing Desktop Runtime

**Module:** `modules/swing/`  
**Status:** Secondary desktop renderer for 2D scenes; can't show menus or stories

Swing is an alternate AWT/Swing window and `Blitter2D` path for JVN's Java 21
desktop runtime. It draws JES scenes and other `Scene2D` content.

> [!WARNING]
> Swing can't draw the main menu, stories, overlays or the phone. A game that starts normally only shows "JVN Swing - No
> compatible scene loaded". Use JavaFX, the default, for visual novels.

Open a JES scene with Swing:

```bash
./jvnw runtime --assets /path/to/game --jes scripts/arcade.jes --ui swing
```

## Implemented Surface

- `SwingLauncher` creates the window, timer-driven update loop, and keyboard /
  mouse input bridge.
- `SwingBlitter2D` maps JVN drawing operations to `Graphics2D`.
- `SwingRenderTarget2D` supports backend-local offscreen targets.
- `SwingSceneRendererRegistry` currently registers the `Scene2D` rendering
  path.

## Constraints

- Swing uses the repository's Java 21 toolchain; it is not a Java 8 build.
- Scenes of a JES game that start a story with `startVns` can't show it.
- `renderWidth` and `renderHeight` of the project aren't used. The canvas has the window's `width` and `height`.
- Desktop packaging is shared with the normal runtime. There is no separate
  `swing-runtime` module or Swing-specific distribution task.
- Test actual game flows before choosing Swing for a release.

Compile and test the backend with:

```bash
./gradlew :swing:test
```
