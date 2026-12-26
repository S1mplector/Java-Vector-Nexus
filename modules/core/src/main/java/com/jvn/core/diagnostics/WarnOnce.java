package com.jvn.core.diagnostics;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tells authors about mistakes in their scripts and settings. The same warning is logged only once, because
 * the engine reads many values again on every frame.
 */
public final class WarnOnce {
  /** Stops a value that is wrong in a new way each frame from filling the log. */
  private static final int MAX_WARNINGS = 500;
  private static final int MAX_VALUE_LENGTH = 80;
  private static final Logger log = LoggerFactory.getLogger(WarnOnce.class);
  private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();

  private WarnOnce() {}

  /**
   * Logs a message unless the same text was logged before. After a fixed number of different messages, new
   * ones are dropped.
   */
  public static void warn(String message) {
    if (REPORTED.size() < MAX_WARNINGS && REPORTED.add(message)) log.warn(message);
  }

  /** Warns that {@code value} cannot be used for {@code what}, and says what is used instead. */
  public static void invalid(String what, Object value, Object used) {
    String text = String.valueOf(value);
    if (text.length() > MAX_VALUE_LENGTH) text = text.substring(0, MAX_VALUE_LENGTH) + "...";
    warn(what + " cannot be '" + text + "'; using " + used + " instead");
  }

  /** Reads a number. Missing text gives the fallback, and so does invalid text, after a warning. */
  public static double number(String text, double fallback, String what) {
    if (text == null || text.isBlank()) return fallback;
    try {
      return Double.parseDouble(text.trim());
    } catch (NumberFormatException e) {
      invalid(what, text, fallback);
      return fallback;
    }
  }

  /** Like {@link #number}, for whole numbers. */
  public static long wholeNumber(String text, long fallback, String what) {
    if (text == null || text.isBlank()) return fallback;
    try {
      return Long.parseLong(text.trim());
    } catch (NumberFormatException e) {
      invalid(what, text, fallback);
      return fallback;
    }
  }

  /** Forgets which warnings were logged. Intended for tests. */
  public static void reset() {
    REPORTED.clear();
  }
}
