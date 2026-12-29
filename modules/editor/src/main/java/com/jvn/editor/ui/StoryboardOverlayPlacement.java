package com.jvn.editor.ui;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;

/**
 * Works out where a storyboard image is drawn over the preview, and draws it there. The preview of stories and
 * that of scenes use it, so a storyboard has the same place in both.
 */
final class StoryboardOverlayPlacement {
  private StoryboardOverlayPlacement() {
  }

  /**
   * Returns the area of the image in the same coordinates as the viewport.
   *
   * <p>The place is worked out in pixels of the game first: the image, or its crop, is fitted to the game's
   * size, scaled by the user's factor, centered and moved by the offset. The result is then scaled to the
   * viewport. This way, it doesn't depend on how large the preview is shown.
   *
   * @param state the storyboard; {@code null} or one without an image gives an area without size
   * @param viewportX left edge of the game's picture in the preview
   * @param viewportY top edge of the game's picture in the preview
   * @param viewportWidth width of the game's picture in the preview
   * @param viewportHeight height of the game's picture in the preview
   * @return the area, which may be larger than the viewport. Its size is 0 if there is nothing to draw.
   */
  static Rect compute(StoryboardOverlayState state, double viewportX, double viewportY, double viewportWidth, double viewportHeight) {
    if (state == null || !state.hasImage() || viewportWidth <= 0.0 || viewportHeight <= 0.0) {
      return new Rect(viewportX, viewportY, 0.0, 0.0);
    }

    double runtimeWidth = state.runtimeWidth() > 0.0 ? state.runtimeWidth() : viewportWidth;
    double runtimeHeight = state.runtimeHeight() > 0.0 ? state.runtimeHeight() : viewportHeight;
    double boardWidth = state.cropEnabled() && state.cropWidth() > 0.0
        ? effectiveCropWidth(state)
        : state.storyboardWidth() > 0.0 ? state.storyboardWidth() : state.image().getWidth();
    double boardHeight = state.cropEnabled() && state.cropHeight() > 0.0
        ? effectiveCropHeight(state)
        : state.storyboardHeight() > 0.0 ? state.storyboardHeight() : state.image().getHeight();
    runtimeWidth = runtimeWidth > 0.0 ? runtimeWidth : viewportWidth;
    runtimeHeight = runtimeHeight > 0.0 ? runtimeHeight : viewportHeight;
    boardWidth = boardWidth > 0.0 ? boardWidth : runtimeWidth;
    boardHeight = boardHeight > 0.0 ? boardHeight : runtimeHeight;

    double width;
    double height;
    switch (state.fitMode()) {
      case STRETCH -> {
        width = runtimeWidth;
        height = runtimeHeight;
      }
      case FILL -> {
        double scale = Math.max(runtimeWidth / boardWidth, runtimeHeight / boardHeight);
        width = boardWidth * scale;
        height = boardHeight * scale;
      }
      case ORIGINAL -> {
        width = boardWidth;
        height = boardHeight;
      }
      case FIT -> {
        double scale = Math.min(runtimeWidth / boardWidth, runtimeHeight / boardHeight);
        width = boardWidth * scale;
        height = boardHeight * scale;
      }
      default -> {
        width = runtimeWidth;
        height = runtimeHeight;
      }
    }

    double userScale = state.scale();
    width *= userScale;
    height *= userScale;
    double x = (runtimeWidth - width) / 2.0 + state.offsetX();
    double y = (runtimeHeight - height) / 2.0 + state.offsetY();

    double viewportScaleX = viewportWidth / runtimeWidth;
    double viewportScaleY = viewportHeight / runtimeHeight;
    return new Rect(
        viewportX + x * viewportScaleX,
        viewportY + y * viewportScaleY,
        width * viewportScaleX,
        height * viewportScaleY);
  }

  /** Draws the image, or only its crop, in an area from {@link #compute}. Does nothing if the area has no size. */
  static void draw(GraphicsContext gc, StoryboardOverlayState state, Rect placement) {
    if (placement == null || placement.width() <= 0.0 || placement.height() <= 0.0) return;
    Image image = state.image();
    if (state.cropEnabled()) {
      double sx = Math.max(0.0, Math.min(image.getWidth(), state.cropX()));
      double sy = Math.max(0.0, Math.min(image.getHeight(), state.cropY()));
      double sw = Math.max(1.0, Math.min(image.getWidth() - sx, state.cropWidth()));
      double sh = Math.max(1.0, Math.min(image.getHeight() - sy, state.cropHeight()));
      gc.drawImage(image, sx, sy, sw, sh, placement.x(), placement.y(), placement.width(), placement.height());
      return;
    }
    gc.drawImage(image, placement.x(), placement.y(), placement.width(), placement.height());
  }

  /** Returns the width of the crop that is inside the image, in pixels of the image. */
  private static double effectiveCropWidth(StoryboardOverlayState state) {
    double imageWidth = state.image().getWidth();
    double sourceX = Math.max(0.0, Math.min(imageWidth, state.cropX()));
    return Math.max(0.0, Math.min(imageWidth - sourceX, state.cropWidth()));
  }

  /** Returns the height of the crop that is inside the image, in pixels of the image. */
  private static double effectiveCropHeight(StoryboardOverlayState state) {
    double imageHeight = state.image().getHeight();
    double sourceY = Math.max(0.0, Math.min(imageHeight, state.cropY()));
    return Math.max(0.0, Math.min(imageHeight - sourceY, state.cropHeight()));
  }

  /** An area given by its top left corner and size. */
  record Rect(double x, double y, double width, double height) {
  }
}
