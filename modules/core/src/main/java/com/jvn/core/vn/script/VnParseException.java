package com.jvn.core.vn.script;

import java.io.IOException;

/** An error in a script, with the place where it was found. */
public class VnParseException extends IOException {
  private final String sourceName;
  private final int lineNumber;
  private final String detailMessage;
  private final String rawLine;

  /**
   * Creates the error.
   *
   * @param message complete message with the place and the line
   * @param sourceName name of the script
   * @param lineNumber line in the script, counted from 1
   * @param detailMessage what is wrong, without the place
   * @param rawLine the line as written
   */
  public VnParseException(String message, String sourceName, int lineNumber, String detailMessage, String rawLine) {
    super(message);
    this.sourceName = sourceName;
    this.lineNumber = lineNumber;
    this.detailMessage = detailMessage;
    this.rawLine = rawLine;
  }

  /** The name of the script. */
  public String getSourceName() { return sourceName; }
  /** The line in the script, counted from 1. */
  public int getLineNumber() { return lineNumber; }
  /** What is wrong, without the place. */
  public String getDetailMessage() { return detailMessage; }
  /** The line as written. */
  public String getRawLine() { return rawLine; }
}
