package com.jvn.editor.ui;

/**
 * A message about a place in a script, in the same form for all languages of the editor. Lines, columns and
 * positions are counted from 0, as the editor's controls do. Use {@link #oneBasedLine()} and
 * {@link #oneBasedColumn()} for texts that the user reads.
 *
 * <p>Missing texts are replaced when it is created, and negative numbers become 0.
 *
 * @param language short name of the language, such as {@code jes}
 * @param sourceName name of the file, or an empty text
 * @param severity how serious it is; {@code null} means an error
 * @param code fixed name for this kind of message, such as {@code jes_parse_error}
 * @param message text for the user
 * @param startOffset position of the first character
 * @param endOffset position after the last character
 * @param line line of the first character
 * @param column column of the first character
 */
public record LanguageDiagnostic(
    String language,
    String sourceName,
    Severity severity,
    String code,
    String message,
    int startOffset,
    int endOffset,
    int line,
    int column) {

  /** How serious a message is. */
  public enum Severity {
    ERROR,
    WARNING,
    INFO
  }

  public LanguageDiagnostic {
    language = clean(language, "unknown");
    sourceName = clean(sourceName, "");
    severity = severity == null ? Severity.ERROR : severity;
    code = clean(code, "unknown");
    message = message == null ? "" : message;
    startOffset = Math.max(0, startOffset);
    endOffset = Math.max(startOffset, endOffset);
    line = Math.max(0, line);
    column = Math.max(0, column);
  }

  /** Creates an error. See the class for the parameters. */
  public static LanguageDiagnostic error(String language,
                                         String sourceName,
                                         String code,
                                         String message,
                                         int startOffset,
                                         int endOffset,
                                         int line,
                                         int column) {
    return new LanguageDiagnostic(
        language,
        sourceName,
        Severity.ERROR,
        code,
        message,
        startOffset,
        endOffset,
        line,
        column);
  }

  /** Creates a warning. See the class for the parameters. */
  public static LanguageDiagnostic warning(String language,
                                           String sourceName,
                                           String code,
                                           String message,
                                           int startOffset,
                                           int endOffset,
                                           int line,
                                           int column) {
    return new LanguageDiagnostic(
        language,
        sourceName,
        Severity.WARNING,
        code,
        message,
        startOffset,
        endOffset,
        line,
        column);
  }

  /** Creates a hint that isn't about a mistake. See the class for the parameters. */
  public static LanguageDiagnostic info(String language,
                                        String sourceName,
                                        String code,
                                        String message,
                                        int startOffset,
                                        int endOffset,
                                        int line,
                                        int column) {
    return new LanguageDiagnostic(
        language,
        sourceName,
        Severity.INFO,
        code,
        message,
        startOffset,
        endOffset,
        line,
        column);
  }

  public boolean isError() {
    return severity == Severity.ERROR;
  }

  public boolean isWarning() {
    return severity == Severity.WARNING;
  }

  /** Returns the line counted from 1, as the user sees it. */
  public int oneBasedLine() {
    return line + 1;
  }

  /** Returns the column counted from 1, as the user sees it. */
  public int oneBasedColumn() {
    return column + 1;
  }

  /** Returns the trimmed text, or the fallback if it is blank or {@code null}. */
  private static String clean(String value, String fallback) {
    if (value == null || value.isBlank()) return fallback;
    return value.trim();
  }
}
