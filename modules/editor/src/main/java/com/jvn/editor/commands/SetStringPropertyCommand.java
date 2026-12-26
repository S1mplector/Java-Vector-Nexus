package com.jvn.editor.commands;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Changes a text property. Undo restores the text that the property had when the command was created. A {@code
 * null} text is set as an empty one.
 */
public class SetStringPropertyCommand implements Command {
  private final Supplier<String> getter;
  private final Consumer<String> setter;
  private final String newVal;
  private final String oldVal;
  private final String description;

  /** Creates a command that is described as "Edit Text". */
  public SetStringPropertyCommand(Supplier<String> getter, Consumer<String> setter, String newVal) {
    this(getter, setter, newVal, "Edit Text");
  }

  /** Creates a command and reads the current text for undo. */
  public SetStringPropertyCommand(Supplier<String> getter, Consumer<String> setter, String newVal, String description) {
    this.getter = getter;
    this.setter = setter;
    this.newVal = newVal == null ? "" : newVal;
    this.oldVal = safe(getter.get());
    this.description = description;
  }

  @Override public void execute() { setter.accept(newVal); }
  @Override public void undo() { setter.accept(oldVal); }
  @Override public String description() { return description; }

  private static String safe(String s) { return s == null ? "" : s; }
}
