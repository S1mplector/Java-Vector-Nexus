# Display & Resolution Settings Guide

How big a game's window is, in which size the game is drawn, and what players can change.

## Overview

Two sizes matter:

| Size | Meaning | Where you set it |
| --- | --- | --- |
| **Window** | Size of the window when the game starts | `width` and `height` in `jvn.project`, or `--width` and `--height` |
| **Canvas** | Size in which the game is laid out and drawn | `renderWidth` and `renderHeight` in `jvn.project`. Without them, it is the same as the window. |

The canvas is scaled to fit the window and keeps its proportions. Black bars fill the rest. All positions and sizes in layouts
and scenes refer to the canvas, so your design looks the same in every window.

Players can resize the window like any other. On Linux, it opens maximized.

## Set The Size Of Your Game

For a game designed for 1920 × 1080 that opens in a smaller window:

```properties
width=1280
height=720
renderWidth=1920
renderHeight=1080
```

Both `renderWidth` and `renderHeight` must be there, or neither is used. `display.renderWidth`, `logicalWidth` and
`display.logicalWidth` mean the same as `renderWidth`, and the height has the same variants.

If you leave them out, `width` and `height` set both sizes. Choose your canvas before you position menus, text and
characters. If you change it later, sizes given in pixels no longer fit.

To test another window size without changing the project:

```bash
./jvnw runtime --assets /path/to/game --width 1024 --height 768
```

On Windows, see [Basic Launch](../core/runtime.md#basic-launch) for how to write the options.

> [!NOTE]
> `renderWidth` and `renderHeight` are used by the JavaFX renderer, which is the default. The Swing renderer ignores them.

## The Display Settings Of Players

`VnSettings` also has a width, a height and an auto-fit switch for each player, with the keys `display_width`, `display_height` and
`auto_fit_resolution`.

> [!IMPORTANT]
> The engine saves and loads these three values, but doesn't apply them. Neither the window nor the canvas changes with them.

For this reason, the built-in settings menu doesn't show them. If you add them to your `settings.menu`, players can move
the sliders without any visible result. They are useful only in a program of your own that reads them:

```java
import com.jvn.core.vn.VnSettings;
import com.jvn.core.vn.VnSettingsStore;
import javafx.stage.Stage;

class WindowSize {
  static void apply(Stage stage) {
    VnSettings settings = new VnSettingsStore().load();
    if (settings.isAutoFitResolution()) {
      stage.setMaximized(true);
    } else {
      stage.setWidth(settings.getDisplayWidth());
      stage.setHeight(settings.getDisplayHeight());
    }
  }
}
```

Widths are limited to 320–7680 and heights to 180–4320. The defaults are 1920 and 1080, whatever your `jvn.project` says.

## Scaling In Your Own Renderer

`ViewportScaler2D` calculates the same scaling that the JavaFX runtime uses:

```java
import com.jvn.core.graphics.ViewportScaler2D;

class Fit {
  static ViewportScaler2D.Transform canvasToWindow(double windowWidth, double windowHeight) {
    return ViewportScaler2D.fit(1920, 1080, windowWidth, windowHeight);
  }
}
```

The result has `scale()`, `offsetX()` and `offsetY()` for drawing. `screenToLogicalX` and `screenToLogicalY` convert mouse positions back to
canvas positions.

## Reference

- [VN Settings Reference](vn-settings.md) - all player settings
- [Project Structure Conventions](../../project-setup/onboarding/project-structure.md#project-manifest-jvnproject) - other keys of `jvn.project`
- [2D Engine](../../architecture/core/2d-engine.md) - camera and rendering
