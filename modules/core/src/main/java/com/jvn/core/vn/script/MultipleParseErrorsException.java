package com.jvn.core.vn.script;

import java.io.IOException;
import java.util.List;

/** Reports all errors found in a script at once. The message lists the details of each one on its own line. */
public class MultipleParseErrorsException extends IOException {
  private final List<VnParseException> errors;

  /**
   * Creates the exception.
   *
   * @param errors the errors in the order they were found; kept without copying
   */
  public MultipleParseErrorsException(List<VnParseException> errors) {
    super(buildMessage(errors));
    this.errors = errors;
  }

  /** Returns the errors in the order they were found. This is the list passed to the constructor, not a copy. */
  public List<VnParseException> getErrors() {
    return errors;
  }

  /**
   * Builds the message with one line for each error. Uses the detail of an error, or its message if it has
   * none.
   */
  private static String buildMessage(List<VnParseException> errors) {
    if (errors == null || errors.isEmpty()) {
      return "0 parse errors occurred";
    }
    StringBuilder message = new StringBuilder(errors.size())
        .append(" parse errors occurred");
    for (VnParseException error : errors) {
      if (error == null) continue;
      String detail = error.getDetailMessage();
      if (detail == null || detail.isBlank()) {
        detail = error.getMessage();
      }
      if (detail == null || detail.isBlank()) continue;
      message.append(System.lineSeparator()).append("- ").append(detail);
    }
    return message.toString();
  }
}
