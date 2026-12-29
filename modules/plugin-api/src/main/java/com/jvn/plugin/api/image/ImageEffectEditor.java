package com.jvn.plugin.api.image;

/**
 * Opens the editor's own window for trying out an image effect and changing its settings.
 *
 * <p>A tool of a plugin gets it with {@link com.jvn.plugin.api.editor.EditorToolContext#service}, so a plugin
 * doesn't need to build a window of its own. A host without such a window doesn't offer the service.
 */
@FunctionalInterface
public interface ImageEffectEditor {
  /**
   * Opens the host's native preview and parameter editor on the UI thread.
   * @param effectId qualified identifier of a registered effect
   */
  void open(String effectId);
}
