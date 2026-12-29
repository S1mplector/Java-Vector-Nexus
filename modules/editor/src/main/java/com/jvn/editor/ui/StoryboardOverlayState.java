package com.jvn.editor.ui;

import javafx.scene.image.Image;

/**
 * A storyboard image and how it is drawn over the preview. The storyboard panel creates a new state for each
 * change and hands it to the previews.
 *
 * <p>Values out of range are corrected instead of reported, because they come from text fields and saved
 * settings. Sizes of 0 mean that they are unknown.
 *
 * @param enabled whether the storyboard is shown
 * @param image the image, or {@code null}
 * @param opacity opacity, 0 through 1
 * @param sourcePath path of the image, or {@code null}
 * @param hideUi whether the preview hides the game's own interface, so that only the picture is compared
 * @param fitMode how the image is fitted to the game's size
 * @param runtimeWidth width of the game in its own pixels
 * @param runtimeHeight height of the game in its own pixels
 * @param storyboardWidth width to assume for the image in place of its real one
 * @param storyboardHeight height to assume for the image in place of its real one
 * @param scale additional factor, 0.05 through 8
 * @param offsetX shift to the right in pixels of the game
 * @param offsetY shift downwards in pixels of the game
 * @param cropEnabled whether only a part of the image is shown. It is switched off if the part has no size.
 * @param cropX left edge of the part in pixels of the image
 * @param cropY top edge of the part in pixels of the image
 * @param cropWidth width of the part in pixels of the image
 * @param cropHeight height of the part in pixels of the image
 */
public record StoryboardOverlayState(
    boolean enabled,
    Image image,
    double opacity,
    String sourcePath,
    boolean hideUi,
    FitMode fitMode,
    double runtimeWidth,
    double runtimeHeight,
    double storyboardWidth,
    double storyboardHeight,
    double scale,
    double offsetX,
    double offsetY,
    boolean cropEnabled,
    double cropX,
    double cropY,
    double cropWidth,
    double cropHeight) {

  private static final StoryboardOverlayState NONE =
      new StoryboardOverlayState(false, null, 0.35, null, false, FitMode.FIT, 0, 0, 0, 0, 1.0, 0, 0, false, 0, 0, 0, 0);

  /** Creates a state that fits the whole image into the game's picture, without knowing any sizes. */
  public StoryboardOverlayState(
      boolean enabled,
      Image image,
      double opacity,
      String sourcePath,
      boolean hideUi) {
    this(enabled, image, opacity, sourcePath, hideUi, FitMode.FIT, 0, 0, 0, 0, 1.0, 0, 0, false, 0, 0, 0, 0);
  }

  /** Creates a state that shows the whole image, without a crop. */
  public StoryboardOverlayState(
      boolean enabled,
      Image image,
      double opacity,
      String sourcePath,
      boolean hideUi,
      FitMode fitMode,
      double runtimeWidth,
      double runtimeHeight,
      double storyboardWidth,
      double storyboardHeight,
      double scale,
      double offsetX,
      double offsetY) {
    this(enabled, image, opacity, sourcePath, hideUi, fitMode, runtimeWidth, runtimeHeight, storyboardWidth, storyboardHeight, scale, offsetX, offsetY, false, 0, 0, 0, 0);
  }

  /**
   * Corrects the values: numbers are limited to their ranges, those that aren't finite get their defaults, and
   * a missing fit mode becomes {@link FitMode#FIT}.
   */
  public StoryboardOverlayState {
    opacity = Double.isFinite(opacity) ? Math.max(0.0, Math.min(1.0, opacity)) : 0.35;
    fitMode = fitMode == null ? FitMode.FIT : fitMode;
    runtimeWidth = positiveOrZero(runtimeWidth);
    runtimeHeight = positiveOrZero(runtimeHeight);
    storyboardWidth = positiveOrZero(storyboardWidth);
    storyboardHeight = positiveOrZero(storyboardHeight);
    scale = Double.isFinite(scale) ? Math.max(0.05, Math.min(8.0, scale)) : 1.0;
    offsetX = Double.isFinite(offsetX) ? offsetX : 0.0;
    offsetY = Double.isFinite(offsetY) ? offsetY : 0.0;
    cropX = positiveOrZero(cropX);
    cropY = positiveOrZero(cropY);
    cropWidth = positiveOrZero(cropWidth);
    cropHeight = positiveOrZero(cropHeight);
    cropEnabled = cropEnabled && cropWidth > 0.0 && cropHeight > 0.0;
  }

  /** Returns an enabled copy moved to the given offset, used while the user drags the storyboard in the preview. */
  public StoryboardOverlayState withOffset(double offsetX, double offsetY) {
    return new StoryboardOverlayState(
        true,
        image,
        opacity,
        sourcePath,
        hideUi,
        fitMode,
        runtimeWidth,
        runtimeHeight,
        storyboardWidth,
        storyboardHeight,
        scale,
        offsetX,
        offsetY,
        cropEnabled,
        cropX,
        cropY,
        cropWidth,
        cropHeight);
  }

  /** Returns the disabled state without an image. It is always the same object. */
  public static StoryboardOverlayState none() {
    return NONE;
  }

  /** Returns whether there is an image that loaded without an error. */
  public boolean hasImage() {
    return image != null && !image.isError();
  }

  /** Returns the value if it is a positive finite number, otherwise 0. */
  private static double positiveOrZero(double value) {
    return Double.isFinite(value) && value > 0.0 ? value : 0.0;
  }

  /**
   * How the storyboard is scaled to the game's size, before the user's own scale is applied. {@code FIT} shows
   * all of it, {@code FILL} covers the whole picture and may cut off edges, {@code STRETCH} ignores its
   * proportions, and {@code ORIGINAL} shows one pixel of it per pixel of the game.
   */
  public enum FitMode {
    FIT("Fit"),
    FILL("Fill"),
    STRETCH("Stretch"),
    ORIGINAL("Original");

    private final String label;

    FitMode(String label) {
      this.label = label;
    }

    /** Returns the name shown to the user. */
    public String label() {
      return label;
    }

    @Override
    public String toString() {
      return label;
    }

    /** Returns the mode with a name or label, ignoring case. Unknown names mean {@link #FIT}. */
    public static FitMode parse(String raw) {
      if (raw == null || raw.isBlank()) return FIT;
      for (FitMode mode : values()) {
        if (mode.name().equalsIgnoreCase(raw.trim()) || mode.label.equalsIgnoreCase(raw.trim())) {
          return mode;
        }
      }
      return FIT;
    }
  }
}
