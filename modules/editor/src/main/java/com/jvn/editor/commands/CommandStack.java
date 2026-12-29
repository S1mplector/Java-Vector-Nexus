package com.jvn.editor.commands;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Undo and redo history of the editor. The scene view and the inspector put their changes on the same stack, so
 * they are undone in the order in which they were made. Puppeteer has its own,
 * {@link com.jvn.editor.ui.actioneditor.PuppeteerCommand.Stack}, and text editors undo typing themselves.
 *
 * <p>The number of commands isn't limited. The stack isn't safe for use by several threads.
 */
public class CommandStack {
  private final Deque<Command> undo = new ArrayDeque<>();
  private final Deque<Command> redo = new ArrayDeque<>();
  private Runnable onChange = () -> {};

  /**
   * Runs a command and adds it to the history. Commands that could be redone are dropped, because they belong
   * to a state that no longer exists. If the command throws an exception, the history stays as it was.
   * {@code null} is ignored.
   */
  public void pushAndExecute(Command c) {
    if (c == null) return;
    c.execute();
    undo.push(c);
    redo.clear();
    notifyChanged();
  }

  /** Undoes the last command, if there is one. */
  public void undo() {
    if (undo.isEmpty()) return;
    Command c = undo.pop();
    c.undo();
    redo.push(c);
    notifyChanged();
  }

  /** Repeats the last undone command, if there is one. */
  public void redo() {
    if (redo.isEmpty()) return;
    Command c = redo.pop();
    c.redo();
    undo.push(c);
    notifyChanged();
  }

  /** Forgets the whole history without undoing anything. */
  public void clear() {
    undo.clear();
    redo.clear();
    notifyChanged();
  }

  /** Returns whether there is a command to undo. */
  public boolean canUndo() {
    return !undo.isEmpty();
  }

  /** Returns whether there is a command to redo. */
  public boolean canRedo() {
    return !redo.isEmpty();
  }

  /** Returns the name of the command that would be undone, or an empty string if there is none. */
  public String undoDescription() {
    return describe(canUndo() ? undo.peek() : null);
  }

  /** Returns the name of the command that would be redone, or an empty string if there is none. */
  public String redoDescription() {
    return describe(canRedo() ? redo.peek() : null);
  }

  /** Sets what runs after each change of the history, replacing an earlier listener. */
  public void setOnChange(Runnable onChange) {
    this.onChange = onChange == null ? () -> {} : onChange;
  }

  /** Returns the trimmed name of a command, {@code Change} if it has none, or an empty text for {@code null}. */
  private String describe(Command command) {
    if (command == null) return "";
    String description = command.description();
    if (description == null) return "Change";
    String trimmed = description.trim();
    return trimmed.isEmpty() ? "Change" : trimmed;
  }

  /** Tells the listener that the history has changed. */
  private void notifyChanged() {
    onChange.run();
  }
}
