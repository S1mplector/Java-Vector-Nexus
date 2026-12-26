package com.jvn.scripting.jes;

/**
 * One token of a JES script. For a string, {@code lexeme} is the text without quotes and with its escapes
 * resolved. {@code line} and {@code col} start at 1 and point to the token's first character.
 */
public class JesToken {
  public final JesTokenType type;
  public final String lexeme;
  public final int line;
  public final int col;

  /** Creates a token with its text and the position of its first character. */
  public JesToken(JesTokenType type, String lexeme, int line, int col) {
    this.type = type;
    this.lexeme = lexeme;
    this.line = line;
    this.col = col;
  }

  @Override public String toString() { return type + "('" + lexeme + "')@" + line + ":" + col; }
}
