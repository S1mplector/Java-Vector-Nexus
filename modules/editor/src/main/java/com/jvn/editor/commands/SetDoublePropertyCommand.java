package com.jvn.editor.commands;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

/** Changes a number property. Undo restores the value that the property had when the command was created. */
public class SetDoublePropertyCommand implements Command {
  private final DoubleSupplier getter;
  private final DoubleConsumer setter;
  private final double newVal;
  private final double oldVal;
  private final String description;

  /** Creates a command that is described as "Adjust Value". */
  public SetDoublePropertyCommand(DoubleSupplier getter, DoubleConsumer setter, double newVal) {
    this(getter, setter, newVal, "Adjust Value");
  }

  /** Creates a command and reads the current value for undo. */
  public SetDoublePropertyCommand(DoubleSupplier getter, DoubleConsumer setter, double newVal, String description) {
    this.getter = getter;
    this.setter = setter;
    this.newVal = newVal;
    this.oldVal = getter.getAsDouble();
    this.description = description;
  }

  @Override public void execute() { setter.accept(newVal); }
  @Override public void undo() { setter.accept(oldVal); }
  @Override public String description() { return description; }
}
