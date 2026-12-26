package com.jvn.scripting.jes;

/**
 * Parse/tokenization error that carries a line/column for diagnostics.
 */
public class JesParseException extends RuntimeException {
  private final int line;
  private final int col;

  /** Creates an error. The position is added to the message if both numbers are above 0. */
  public JesParseException(String message, int line, int col) {
    super(message + (line > 0 && col > 0 ? " at " + line + ":" + col : ""));
    this.line = line;
    this.col = col;
  }

  /** Returns the line of the error, starting at 1, or a number below 1 if it is unknown. */
  public int getLine() { return line; }
  /** Returns the column of the error, starting at 1, or a number below 1 if it is unknown. */
  public int getCol() { return col; }
}
