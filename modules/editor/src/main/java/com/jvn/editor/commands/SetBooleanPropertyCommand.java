package com.jvn.editor.commands;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Changes a boolean property. Undo restores the value that the property had when the command was created. */
public class SetBooleanPropertyCommand implements Command {
  private final BooleanSupplier getter;
  private final Consumer<Boolean> setter;
  private final boolean newVal;
  private final boolean oldVal;
  private final String description;

  /** Creates a command that is described as "Toggle Setting". */
  public SetBooleanPropertyCommand(BooleanSupplier getter, Consumer<Boolean> setter, boolean newVal) {
    this(getter, setter, newVal, "Toggle Setting");
  }

  /** Creates a command and reads the current value for undo. */
  public SetBooleanPropertyCommand(BooleanSupplier getter, Consumer<Boolean> setter, boolean newVal, String description) {
    this.getter = getter;
    this.setter = setter;
    this.newVal = newVal;
    this.oldVal = getter.getAsBoolean();
    this.description = description;
  }

  @Override public void execute() { setter.accept(newVal); }
  @Override public void undo() { setter.accept(oldVal); }
  @Override public String description() { return description; }
}
