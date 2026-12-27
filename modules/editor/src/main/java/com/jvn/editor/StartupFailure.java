package com.jvn.editor;

/** A startup check that stops the editor from opening, with a summary and detail for the splash screen. */
final class StartupFailure extends RuntimeException {
  private final String summary;
  private final String detail;

  /** Creates a failure without a cause. A null summary or detail gets a default. */
  StartupFailure(String summary, String detail) {
    super((summary == null ? "Startup failure" : summary) + ": " + (detail == null ? "" : detail));
    this.summary = summary == null ? "Startup failure" : summary;
    this.detail = detail == null ? "" : detail;
  }

  /** Creates a failure that keeps the error behind it. */
  StartupFailure(String summary, String detail, Throwable cause) {
    super((summary == null ? "Startup failure" : summary) + ": " + (detail == null ? "" : detail), cause);
    this.summary = summary == null ? "Startup failure" : summary;
    this.detail = detail == null ? "" : detail;
  }

  /** Returns the headline of the splash screen's error. */
  String summary() {
    return summary;
  }

  /** Returns the explanation below the headline, possibly empty. */
  String detail() {
    return detail;
  }
}
