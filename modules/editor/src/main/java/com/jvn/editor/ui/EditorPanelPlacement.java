package com.jvn.editor.ui;

/** Where a side panel of the editor is docked, if it is shown at all. */
public enum EditorPanelPlacement {
  HIDDEN("Hidden"),
  LEFT("Left Sidebar"),
  RIGHT("Right Sidebar");

  private final String displayName;

  EditorPanelPlacement(String displayName) {
    this.displayName = displayName;
  }

  /** Returns the name shown to the user. */
  public String displayName() {
    return displayName;
  }

  @Override
  public String toString() {
    return displayName;
  }
}
