package com.jvn.editor;

/**
 * Rules for the work that the editor does on every JavaFX frame, separate from the window so that they can be
 * tested.
 */
final class EditorPulsePolicy {
  private EditorPulsePolicy() {}

  /**
   * Returns whether the preview in the active tab should be drawn. It is only drawn while the window is visible
   * and has the focus, to leave the processor to other programs otherwise.
   */
  static boolean shouldRenderActivePreview(
      boolean windowShowing,
      boolean windowIconified,
      boolean windowFocused) {
    return windowShowing && !windowIconified && windowFocused;
  }
}
