package com.jvn.core.diagnostics;

import java.time.Instant;
import java.util.List;

/**
 * What is known about a crash of the editor or a game: the exception, the last log lines, and the state of the
 * system and the story. This class only holds the data and turns it into JSON. The crash handlers of the editor
 * and the runtime collect it and write the file.
 */
public final class CrashReport {

  public final String timestamp;
  public final String jvmVersion;
  public final String osName;
  public final long heapUsedMb;
  public final String thread;
  public final String exceptionType;
  public final String exceptionMessage;
  public final String stackTrace;
  public final List<String> recentLogLines;
  public final String vnState;

  /** Copies the values of a builder. */
  private CrashReport(Builder b) {
    this.timestamp = b.timestamp;
    this.jvmVersion = b.jvmVersion;
    this.osName = b.osName;
    this.heapUsedMb = b.heapUsedMb;
    this.thread = b.thread;
    this.exceptionType = b.exceptionType;
    this.exceptionMessage = b.exceptionMessage;
    this.stackTrace = b.stackTrace;
    this.recentLogLines = b.recentLogLines;
    this.vnState = b.vnState;
  }

  /** Returns a builder with the current time, Java version and operating system. */
  public static Builder builder() { return new Builder(); }

  /** Collects the details of a crash. The time, Java version and operating system are filled in already. */
  public static final class Builder {
    private String timestamp = Instant.now().toString();
    private String jvmVersion = System.getProperty("java.version", "unknown");
    private String osName = System.getProperty("os.name", "unknown");
    private long heapUsedMb;
    private String thread = "unknown";
    private String exceptionType;
    private String exceptionMessage;
    private String stackTrace;
    private List<String> recentLogLines = List.of();
    private String vnState;

    /** Sets the used heap memory in mebibytes. */
    public Builder heapUsedMb(long v) { heapUsedMb = v; return this; }
    /** Sets the name of the thread that failed. */
    public Builder thread(String v) { thread = v; return this; }
    /** Sets the class name of the exception. */
    public Builder exceptionType(String v) { exceptionType = v; return this; }
    /** Sets the message of the exception. */
    public Builder exceptionMessage(String v) { exceptionMessage = v; return this; }
    /** Sets the stack trace as text. */
    public Builder stackTrace(String v) { stackTrace = v; return this; }
    /** Sets the last lines of the log, which are copied. {@code null} means none. */
    public Builder recentLogLines(List<String> v) { recentLogLines = v != null ? List.copyOf(v) : List.of(); return this; }
    /** Sets a description of the story's state. */
    public Builder vnState(String v) { vnState = v; return this; }
    /** Creates the report. */
    public CrashReport build() { return new CrashReport(this); }
  }

  /**
   * Returns the report as a JSON object. Texts that weren't set are written as {@code null}. Of the control
   * characters, only line breaks and tabs are escaped, so other ones in a message or log line give JSON that
   * strict parsers refuse.
   */
  public String toJson() {
    StringBuilder sb = new StringBuilder("{\n");
    appendField(sb, "timestamp", timestamp);
    appendField(sb, "jvmVersion", jvmVersion);
    appendField(sb, "osName", osName);
    sb.append("  \"heapUsedMb\": ").append(heapUsedMb).append(",\n");
    appendField(sb, "thread", thread);
    appendField(sb, "exceptionType", exceptionType);
    appendField(sb, "exceptionMessage", exceptionMessage);
    appendField(sb, "stackTrace", stackTrace);
    appendField(sb, "vnState", vnState);
    sb.append("  \"recentLogLines\": [");
    if (recentLogLines != null && !recentLogLines.isEmpty()) {
      for (int i = 0; i < recentLogLines.size(); i++) {
        sb.append("\n    ").append(jsonString(recentLogLines.get(i)));
        if (i < recentLogLines.size() - 1) sb.append(",");
      }
      sb.append("\n  ");
    }
    sb.append("]\n}");
    return sb.toString();
  }

  /**
   * Adds a line with a name and a text value, always followed by a comma. It therefore can't be used for the
   * last field.
   */
  private static void appendField(StringBuilder sb, String key, String value) {
    sb.append("  ").append(jsonString(key)).append(": ").append(jsonString(value)).append(",\n");
  }

  /**
   * Returns a text as a quoted JSON string, or {@code null} without quotes for {@code null}. Escapes quotes,
   * backslashes, line breaks and tabs.
   */
  private static String jsonString(String s) {
    if (s == null) return "null";
    return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"")
        .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\"";
  }
}
