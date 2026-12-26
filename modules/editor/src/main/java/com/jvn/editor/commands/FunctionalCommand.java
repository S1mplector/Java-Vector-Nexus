package com.jvn.editor.commands;

/** A command made from two functions, for changes that don't need a class of their own. */
public class FunctionalCommand implements Command {
  private final Runnable apply;
  private final Runnable undo;
  private final String description;

  /** Creates a command that is described as "Change". */
  public FunctionalCommand(Runnable apply, Runnable undo) {
    this("Change", apply, undo);
  }

  /** Creates a command. Either function may be {@code null} to do nothing. */
  public FunctionalCommand(String description, Runnable apply, Runnable undo) {
    this.description = description;
    this.apply = apply;
    this.undo = undo;
  }

  @Override public void execute() { if (apply != null) apply.run(); }
  @Override public void undo() { if (undo != null) undo.run(); }
  @Override public String description() { return description; }
}
