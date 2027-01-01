package com.jvn.core.vn;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import java.util.Locale;

import com.jvn.core.vn.script.MultipleParseErrorsException;
import com.jvn.core.vn.script.VnParseException;

/**
 * An error in a story, with everything that the full-screen error view shows to the author: what happened, in
 * which script and line, a guess at the cause, and technical details.
 *
 * <p>Use the static methods, which choose the type, title and hints for each kind of error. Instances don't
 * change.
 */
public class VnErrorOverlay {

  /** Where an error comes from. */
  public enum ErrorType {
    /** A syntax error in a VNS script. */
    PARSE_ERROR,
    /** A syntax error in another language of the engine, such as JES. */
    DSL_PARSE_ERROR,
    /** An error while a VNS script was loaded or running. */
    RUNTIME_ERROR,
    /** An error while a script in another language of the engine was running. */
    DSL_RUNTIME_ERROR,
    /** Java code that a script contains couldn't be compiled. */
    COMPILATION_ERROR,
    /** A command for a {@link VnInterop} failed. */
    INTEROP_ERROR
  }

  private final ErrorType type;
  private final String title;
  private final String message;
  private final String sourceName;
  private final int lineNumber;
  private final String likelyCause;
  private final String rawLine;
  private final String stackTrace;
  private final long timestamp;

  /**
   * Creates an error without a hint and without the text of the line. See
   * {@link #VnErrorOverlay(ErrorType, String, String, String, int, String, String, String)}.
   */
  public VnErrorOverlay(ErrorType type, String title, String message,
                        String sourceName, int lineNumber, String stackTrace) {
    this(type, title, message, sourceName, lineNumber, null, null, stackTrace);
  }

  /**
   * Creates an error with the current time.
   *
   * @param type kind of error
   * @param title heading
   * @param message what happened
   * @param sourceName script in which it happened, or {@code null}
   * @param lineNumber line number from 1, or -1 if unknown
   * @param likelyCause hint for the author, or {@code null}
   * @param rawLine text of the line, or {@code null}
   * @param stackTrace technical details, or {@code null}
   */
  public VnErrorOverlay(ErrorType type, String title, String message,
                        String sourceName, int lineNumber,
                        String likelyCause, String rawLine, String stackTrace) {
    this.type = type;
    this.title = title;
    this.message = message;
    this.sourceName = sourceName;
    this.lineNumber = lineNumber;
    this.likelyCause = likelyCause;
    this.rawLine = rawLine;
    this.stackTrace = stackTrace;
    this.timestamp = System.currentTimeMillis();
  }

  public ErrorType getType() { return type; }
  public String getTitle() { return title; }
  public String getMessage() { return message; }
  /** Returns the script in which the error happened, or {@code null} if it isn't known. */
  public String getSourceName() { return sourceName; }
  /** Returns the line number from 1. 0 or less means it isn't known. */
  public int getLineNumber() { return lineNumber; }
  /** Returns a hint for the author at what may be wrong, or {@code null}. */
  public String getLikelyCause() { return likelyCause; }
  /** Returns the text of the script line, or {@code null}. */
  public String getRawLine() { return rawLine; }
  /** Returns the technical details, or {@code null}. */
  public String getStackTrace() { return stackTrace; }
  /** Returns when the error happened, in milliseconds since 1970. */
  public long getTimestamp() { return timestamp; }

  // --- Factory methods ---

  /**
   * Returns a syntax error in a VNS script without further details.
   *
   * @param source name of the script
   * @param line line number from 1
   * @param message what is wrong
   */
  public static VnErrorOverlay parseError(String source, int line, String message) {
    return new VnErrorOverlay(
        ErrorType.PARSE_ERROR,
        "VNS Parse Error",
        message,
        source, line, null);
  }

  /**
   * Returns a syntax error in a VNS script with technical details.
   *
   * @param stackTrace technical details, or {@code null}
   */
  public static VnErrorOverlay parseError(String source, int line, String message, String stackTrace) {
    return new VnErrorOverlay(
        ErrorType.PARSE_ERROR,
        "VNS Parse Error",
        message,
        source, line, stackTrace);
  }

  /**
   * Returns a syntax error in a VNS script with a hint and the text of the line.
   *
   * @param likelyCause hint for the author, or {@code null}
   * @param rawLine text of the line, or {@code null}
   * @param stackTrace technical details, or {@code null}
   */
  public static VnErrorOverlay parseError(String source, int line, String message,
                                          String likelyCause, String rawLine, String stackTrace) {
    return new VnErrorOverlay(
        ErrorType.PARSE_ERROR,
        "VNS Parse Error",
        message,
        source, line, likelyCause, rawLine, stackTrace);
  }

  /**
   * Returns a syntax error in one of the engine's other languages, with a hint at its cause.
   *
   * @param dslName name of the language, as shown to the author; blank gives a general name
   * @param source name of the script
   * @param line line number from 1, or -1 if unknown
   * @param column column from 1, which is added to the message unless it already contains it; 0 or less if
   *     unknown
   * @param message what is wrong, or {@code null}
   * @param rawLine text of the line, or {@code null}
   * @param cause the exception, for its stack trace; may be {@code null}
   */
  public static VnErrorOverlay dslParseError(String dslName, String source, int line, int column,
                                             String message, String rawLine, Throwable cause) {
    String name = normalizeDslName(dslName);
    String locationMessage = message == null ? "Unknown parse error" : message;
    if (column > 0 && !locationMessage.contains(":" + column)) {
      locationMessage += " (column " + column + ")";
    }
    return new VnErrorOverlay(
        ErrorType.DSL_PARSE_ERROR,
        name + " Parse Error",
        locationMessage,
        source,
        line,
        likelyDslCause(name, locationMessage, rawLine),
        rawLine,
        formatStackTrace(cause));
  }

  /**
   * Returns an error that happened while a script in one of the engine's other languages was running.
   *
   * @param dslName name of the language, as shown to the author
   * @param source name of the script
   * @param line line number from 1, or -1 if unknown
   * @param message what happened; blank gives a general text
   * @param cause the exception, for its stack trace; may be {@code null}
   */
  public static VnErrorOverlay dslRuntimeError(String dslName, String source, int line,
                                               String message, Throwable cause) {
    String name = normalizeDslName(dslName);
    return new VnErrorOverlay(
        ErrorType.DSL_RUNTIME_ERROR,
        name + " Runtime Error",
        message == null || message.isBlank() ? "Unknown runtime error" : message,
        source,
        line,
        null,
        null,
        formatStackTrace(cause));
  }

  /**
   * Returns a JES syntax error. Its position is taken from the exception's {@code getLine} and {@code getCol}
   * methods if it has them. The line or column is unknown without them. They are called by reflection, because
   * {@code core} doesn't know the JES parser.
   *
   * @param sourceName name of the script
   * @param source text of the script, to quote the line; may be {@code null}
   * @param cause the exception
   */
  public static VnErrorOverlay jesParseError(String sourceName, String source, Throwable cause) {
    int line = readIntMethod(cause, "getLine", -1);
    int column = readIntMethod(cause, "getCol", -1);
    return dslParseError(
        "JES",
        sourceName,
        line,
        column,
        safeMessage(cause),
        lineFromSource(source, line),
        cause);
  }

  /** Like {@link #jesParseError}, for a timeline exported from Puppeteer. */
  public static VnErrorOverlay puppeteerJesParseError(String sourceName, String source, Throwable cause) {
    int line = readIntMethod(cause, "getLine", -1);
    int column = readIntMethod(cause, "getCol", -1);
    return dslParseError(
        "Puppeteer JES",
        sourceName,
        line,
        column,
        safeMessage(cause),
        lineFromSource(source, line),
        cause);
  }

  /**
   * Returns an error about a timeline that moves something that isn't on stage.
   *
   * @param sourceName name of the script
   * @param line line number from 1, or -1 if unknown
   * @param message what is wrong; blank gives a general text
   * @param likelyCause hint for the author, or {@code null}
   * @param rawTimeline code of the timeline, or {@code null}
   */
  public static VnErrorOverlay puppeteerTimelineTargetError(String sourceName, int line,
                                                            String message, String likelyCause,
                                                            String rawTimeline) {
    return new VnErrorOverlay(
        ErrorType.DSL_RUNTIME_ERROR,
        "Puppeteer Timeline Target Error",
        message == null || message.isBlank() ? "Timeline target is not visible" : message,
        sourceName,
        line,
        likelyCause,
        rawTimeline,
        null);
  }

  /**
   * Returns an error about a timeline that wasn't played because of its problems, see
   * {@link VnTimelineDiagnostics}.
   *
   * @param sourceName name of the script
   * @param line line number from 1, or -1 if unknown
   * @param message what is wrong; blank gives a general text
   * @param likelyCause hint for the author, or {@code null}
   * @param rawTimeline code of the timeline, or {@code null}
   */
  public static VnErrorOverlay puppeteerTimelineDiagnosticsError(String sourceName, int line,
                                                                 String message, String likelyCause,
                                                                 String rawTimeline) {
    return new VnErrorOverlay(
        ErrorType.DSL_RUNTIME_ERROR,
        "Puppeteer Timeline Diagnostics",
        message == null || message.isBlank() ? "Timeline validation blocked unsafe playback" : message,
        sourceName,
        line,
        likelyCause,
        rawTimeline,
        null);
  }

  /**
   * Returns the error to show when a script can't be loaded. Syntax errors keep their positions; if there are
   * several, the first one is shown. Everything else becomes a runtime error.
   *
   * @param fallbackSource script name to use if the exception doesn't tell it
   * @param cause the exception; may be {@code null}
   */
  public static VnErrorOverlay fromScriptLoadFailure(String fallbackSource, Exception cause) {
    if (cause instanceof MultipleParseErrorsException multi) {
      return fromMultipleParseErrors(fallbackSource, multi);
    }
    if (cause instanceof VnParseException parse) {
      return fromParseException(fallbackSource, parse, cause);
    }
    return runtimeError(
        fallbackSource,
        -1,
        cause == null ? "Unknown script loading failure" : safeMessage(cause),
        cause);
  }

  /** Returns the first of several syntax errors. The stack trace contains the message about all of them. */
  private static VnErrorOverlay fromMultipleParseErrors(String fallbackSource, MultipleParseErrorsException multi) {
    List<VnParseException> errors = multi.getErrors();
    VnParseException primary = errors == null || errors.isEmpty() ? null : errors.get(0);
    String source = primary != null ? firstNonBlank(primary.getSourceName(), fallbackSource) : fallbackSource;
    int line = primary != null ? primary.getLineNumber() : -1;
    String message = primary != null ? firstNonBlank(primary.getDetailMessage(), primary.getMessage()) : safeMessage(multi);
    String rawLine = primary != null ? primary.getRawLine() : null;
    return parseError(source, line, message, likelyCause(message, rawLine), rawLine, formatStackTrace(multi));
  }

  /** Returns a single syntax error with the position from the exception. */
  private static VnErrorOverlay fromParseException(String fallbackSource, VnParseException parse, Exception cause) {
    String source = firstNonBlank(parse.getSourceName(), fallbackSource);
    String message = firstNonBlank(parse.getDetailMessage(), parse.getMessage());
    return parseError(source, parse.getLineNumber(), message,
        likelyCause(message, parse.getRawLine()), parse.getRawLine(), formatStackTrace(cause));
  }

  /**
   * Returns an error that happened while a VNS script was running, at an unknown place.
   *
   * @param message what happened
   * @param cause the exception, for its stack trace; may be {@code null}
   */
  public static VnErrorOverlay runtimeError(String message, Exception cause) {
    return new VnErrorOverlay(
        ErrorType.RUNTIME_ERROR,
        "VNS Runtime Error",
        message,
        null, -1, formatStackTrace(cause));
  }

  /**
   * Returns an error that happened while a VNS script was loaded or running.
   *
   * @param source name of the script, or {@code null}
   * @param line line number from 1, or -1 if unknown
   * @param message what happened
   * @param cause the exception, for its stack trace; may be {@code null}
   */
  public static VnErrorOverlay runtimeError(String source, int line, String message, Exception cause) {
    return new VnErrorOverlay(
        ErrorType.RUNTIME_ERROR,
        "VNS Runtime Error",
        message,
        source, line, formatStackTrace(cause));
  }

  /**
   * Returns an error in Java code that a script contains.
   *
   * @param source name of the script
   * @param line line number from 1, or -1 if unknown
   * @param message messages of the compiler
   */
  public static VnErrorOverlay compilationError(String source, int line, String message) {
    return new VnErrorOverlay(
        ErrorType.COMPILATION_ERROR,
        "Java Compilation Error",
        message,
        source, line, null);
  }

  /**
   * Returns an error of an external command.
   *
   * @param provider who handled the command, see {@link VnExternalCommand}
   * @param message what happened
   * @param cause the exception, for its stack trace; may be {@code null}
   */
  public static VnErrorOverlay interopError(String provider, String message, Exception cause) {
    return interopError(provider, message, cause, null, -1);
  }

  /** Retain the failing command location even if the story continues. */
  public static VnErrorOverlay interopError(String provider, String message, Exception cause, String source, int line) {
    return new VnErrorOverlay(
        ErrorType.INTEROP_ERROR,
        "VNS Interop Error (" + provider + ")",
        message,
        source, line, formatStackTrace(cause));
  }

  /** Returns the stack trace of an exception as text, or {@code null} without one. */
  private static String formatStackTrace(Throwable e) {
    if (e == null) return null;
    StringWriter out = new StringWriter();
    e.printStackTrace(new PrintWriter(out));
    return out.toString();
  }

  /**
   * Guesses the cause of a VNS syntax error from words in the English message of the parser. Always returns a
   * text, a general one if no words match. If the wording there changes, the hints here need the same change.
   *
   * @param rawLine text of the line, or {@code null}
   */
  private static String likelyCause(String message, String rawLine) {
    String msg = message == null ? "" : message.toLowerCase(Locale.ROOT);
    String line = rawLine == null ? "" : rawLine.trim();
    if (msg.contains("unrecognized syntax")) {
      if (!line.isEmpty() && !line.startsWith("[") && !line.startsWith("@") && !line.startsWith(">") && !line.contains(":")) {
        return "This line is bare text. VNS dialogue needs a speaker prefix such as 'narrator:' or a bracketed command such as [show ...].";
      }
      return "The parser could not match this line to a VNS command, label, choice, or dialogue statement.";
    }
    if (msg.contains("unknown command")) {
      return "The bracketed command name is not registered. Check the command spelling and arguments.";
    }
    if (msg.contains("unknown character position")) {
      return "A [show] or [move] command used a position name that is not built in or declared with @position.";
    }
    if (msg.contains("duplicate label")) {
      return "Two labels use the same name. Label names must be unique within the loaded script set.";
    }
    if (msg.contains("label") && msg.contains("not found")) {
      return "A jump, goto, choice, or call points to a label that was not declared.";
    }
    return "The script could not be parsed before the game scene was created.";
  }

  /**
   * Guesses the cause of a syntax error in another language from words in the English message of its parser,
   * and then from the text of the line. Always returns a text, a general one if nothing matches.
   *
   * @param dslName name of the language for the hint
   * @param rawLine text of the line, or {@code null}
   */
  private static String likelyDslCause(String dslName, String message, String rawLine) {
    String name = dslName == null ? "DSL" : dslName;
    String msg = message == null ? "" : message.toLowerCase(Locale.ROOT);
    String line = rawLine == null ? "" : rawLine.trim();
    if (msg.contains("expected")) {
      return name + " syntax did not match the parser's expected token here. Check braces, quotes, colons, and block nesting around this line.";
    }
    if (msg.contains("unterminated string")) {
      return "A quoted string was opened but not closed before the end of the line or file.";
    }
    if (msg.contains("unexpected character")) {
      return "This character is not valid in this " + name + " context. Check for stray punctuation or pasted formatting.";
    }
    if (msg.contains("unknown timeline action")) {
      return "The timeline action name is not registered. Check the action spelling or use an event/call action for custom behavior.";
    }
    if (!line.isEmpty() && line.endsWith("{")) {
      return "This block opened successfully, so the issue is likely inside the block or at its closing brace.";
    }
    return name + " could not be parsed before the preview/runtime scene was created.";
  }

  /** Returns the first text unless it is blank, and otherwise the second one, or an empty text for {@code null}. */
  private static String firstNonBlank(String first, String second) {
    if (first != null && !first.isBlank()) return first;
    return second == null ? "" : second;
  }

  /** Returns the message of an exception, or its class name if it has none. */
  private static String safeMessage(Throwable cause) {
    if (cause == null) return "Unknown error";
    String message = cause.getMessage();
    return message == null || message.isBlank() ? cause.toString() : message;
  }

  /** Returns the trimmed name of a language, or {@code DSL} if it is blank. */
  private static String normalizeDslName(String dslName) {
    return dslName == null || dslName.isBlank() ? "DSL" : dslName.trim();
  }

  /**
   * Returns a line of a script.
   *
   * @param lineNumber number from 1
   * @return the line, or {@code null} if there is no script or no such line
   */
  private static String lineFromSource(String source, int lineNumber) {
    if (source == null || lineNumber <= 0) return null;
    String[] lines = source.split("\\R", -1);
    if (lineNumber > lines.length) return null;
    return lines[lineNumber - 1];
  }

  /**
   * Calls a method without parameters by its name and returns its result as a whole number.
   *
   * @return the number, or the fallback if there is no such method or it doesn't return one
   */
  private static int readIntMethod(Throwable cause, String methodName, int fallback) {
    if (cause == null || methodName == null || methodName.isBlank()) return fallback;
    try {
      Object value = cause.getClass().getMethod(methodName).invoke(cause);
      if (value instanceof Number n) return n.intValue();
    } catch (Exception ignored) {
      // reason: most errors do not have this method; the fallback is shown for them
    }
    return fallback;
  }

  /**
   * Returns the whole error as text, for the error view and for copying: title, script, line, message, hint and
   * stack trace. Parts that aren't known are left out.
   */
  public String toDisplaySummary() {
    StringBuilder sb = new StringBuilder();
    sb.append(title).append("\n\n");
    if (sourceName != null && !sourceName.isEmpty()) {
      sb.append("File: ").append(sourceName).append("\n");
    }
    if (lineNumber > 0) {
      sb.append("Line: ").append(lineNumber).append("\n");
    }
    if (rawLine != null && !rawLine.isBlank()) {
      sb.append("Script line: ").append(rawLine).append("\n");
    }
    sb.append("\nCause: ").append(message != null ? message : "(unknown)");
    if (likelyCause != null && !likelyCause.isBlank()) {
      sb.append("\n\nLikely cause: ").append(likelyCause);
    }
    if (stackTrace != null && !stackTrace.isEmpty()) {
      sb.append("\n\n--- Stack Trace ---\n").append(stackTrace);
    }
    return sb.toString();
  }
}
