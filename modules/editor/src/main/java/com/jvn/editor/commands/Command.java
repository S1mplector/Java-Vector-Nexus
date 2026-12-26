package com.jvn.editor.commands;

/** A change in the editor that can be undone. A {@link CommandStack} runs it. */
public interface Command {
  /** Makes the change. */
  void execute();
  /** Restores the state from before the change. */
  void undo();
  /** Makes the change again after it was undone. */
  default void redo() { execute(); }
  /** Returns a short name of the change for undo and redo menus. */
  default String description() { return "Change"; }
}
