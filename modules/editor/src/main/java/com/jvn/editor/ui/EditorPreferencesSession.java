package com.jvn.editor.ui;

import java.io.IOException;

/**
 * Decides which preferences an editor window uses and when they are written. In safe mode the window starts with the
 * defaults, so those must not replace what the user saved: only Save in Editor Settings writes the file.
 */
public final class EditorPreferencesSession {
  private final EditorPreferencesStore store;
  private final boolean safeMode;

  /**
   * Creates the session of one editor window.
   *
   * @param store where the user's preferences are kept
   * @param safeMode whether the editor was started in safe mode
   */
  public EditorPreferencesSession(EditorPreferencesStore store, boolean safeMode) {
    this.store = store;
    this.safeMode = safeMode;
  }

  /** Returns the preferences to start with: the saved ones, or the defaults in safe mode. */
  public EditorPreferences initial() {
    return safeMode ? EditorPreferences.defaults() : store.load();
  }

  /**
   * Returns the preferences to show in Editor Settings, whose Save writes the whole form. In safe mode these are the
   * saved ones and not those in use, so that saving one change keeps the others.
   *
   * @param inUse the preferences that the window uses now
   */
  public EditorPreferences forSettingsForm(EditorPreferences inUse) {
    return safeMode ? store.load() : inUse;
  }

  /**
   * Writes preferences that changed without the user pressing Save, such as the layout when the editor closes. Does
   * nothing in safe mode.
   *
   * @throws IOException if they could not be saved
   */
  public void saveAutomatically(EditorPreferences inUse) throws IOException {
    if (!safeMode) store.save(inUse);
  }
}
