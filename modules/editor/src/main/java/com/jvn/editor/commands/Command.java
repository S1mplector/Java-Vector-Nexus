package com.jvn.editor.commands;

/**
 * A change in the editor that can be undone. A {@link CommandStack} runs it and calls the methods alternately:
 * first {@link #execute}, then {@link #undo} and {@link #redo} in turn. A command must therefore keep
 * everything it needs to restore the old state.
 */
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
